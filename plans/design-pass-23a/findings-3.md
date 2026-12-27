# Design Pass 23a — Findings of Step 3: Unrepresentable States and Placement

**Yield.** 13 guards retired, 2 of them `@Nullable` fields: C1 (3, with the deferred-init field),
C2 (1), C3 (4, with the 2 `@Nullable`), C5 (1), C8 (2), C9 (1), C11 (1).
1 type introduced to carry an invariant that code checks at runtime: C9.

Paths with no directory are in `src/main/java/songscribe/ui/dialog/`. Line numbers are those of
the working tree that step 2 left.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

### C1. The window of a dialog is built in the constructor, and the field is `final`

**Decision:** the structure below. The ownership comment above the construction of the `JDialog`
(`BaseDialog.java:229-232`) moves with it to the constructor. The comment of `repackToContent`
(`BaseDialog.java:413-414`, "Null until the first show") states the reason of C17 instead: the
window is not up while the dialog is built and filled.

The structure: `BaseDialog`'s constructor does `dialog = new JDialog(mainFrame, title,
modality.isModal())`, and the field is `private final JDialog dialog`. The fields `dialogTitle`
and `modality` and the `@SuppressWarnings("NullAway.Init")` are deleted. `isShowing()` is
`return dialog.isShowing();`. `toFront()` calls `dialog.toFront()` and `dialog.requestFocus()` with
no check. The setup of the window (name, resizable, listeners, content pane, default button) stays
in the show, because it calls methods that a subclass overrides.

Evidence: the field is assigned only at `BaseDialog.java:233`, and is read behind a null check at
`:121`. The one caller of `toFront` (`ide_find_references` on `BaseDialog#toFront`) is
`ui/action/DialogOpenAction.java:73`, behind `current.isShowing()` at `:72`, so the check at
`BaseDialog.java:125` is dead. No test constructs a dialog class (`ide_search_text` for
`new \w+Dialog\(` under `src/test/java` finds only a plain `JDialog` in `e2e/ResultTracker.java`).

Ruled out: a per-opening object that holds the window, in a `@Nullable` field of `BaseDialog`. An
instance serves one opening (`BaseDialog.java:61-63`), so the field keeps the absent state that
`isShowing`, `toFront` and `repackToContent` must then check.

### C2. `setVisible(boolean)` becomes `show()` and `close()`

**Decision:** `BaseDialog` has `public final void show()`, `protected final void close()` and a hook
`protected void willShow() {}`. `willShow()` is called at the head of the shared `open(...)` of C3,
not in `show()` itself, so `showTab` gets the button row too. `StandardDialog` overrides it as
`protected final void willShow()`, because its subclasses vary the row through `modifyButtonPanel()`
and an override without `super` would drop the row. `buttonPanelAttached` is deleted.
`DialogOpenAction.open()` calls `open(BaseDialog::show)` or `dialog -> dialog.show()`. The rest is
as the structure below states.

The structure: `BaseDialog` has `public final void show()` and `protected final void close()`, with
the two bodies of `setVisible`, and a hook `protected void willShow() {}` that the show calls
first. `StandardDialog` overrides `willShow()` to add its button row, and its field
`buttonPanelAttached` is deleted. `windowClosing` and the three calls at `StandardDialog.java:95`,
`:106`, `:121` call `close()`. The callers that pass `true` call `show()`. `SongSettingsDialog.show(Section)`
stays as an overload.

Evidence: the two bodies of `BaseDialog.java:225-341` share nothing. Every caller passes a literal
(`ide_find_references` on `BaseDialog#setVisible` and on `StandardDialog#setVisible`).
`buttonPanelAttached` (`StandardDialog.java:166-169`) guards a second show, and an instance is
shown once.

Ruled out:

- **`StandardDialog` overrides `show()`.** `showTab` opens the window too, so a tabbed
  `StandardDialog` would open with no button row unless `showTab` went through `show()`, which
  takes no request (see C3).
- **Keep `setVisible(boolean)`.** The parameter selects a mode, which `.claude/rules/java.md`,
  *Boolean "type" parameters*, forbids.

### C3. The request of `showTab` is a parameter, not two fields

The structure: `show()` calls `private void open(@Nullable ShowRequest request)` with `null`, and
`showTab(tab, focus)` calls it with `new ShowRequest(tab, focus)`, where the record is
`ShowRequest(Tab tab, @Nullable JComponent focus)`. The fields `requestedTab` and `requestedFocus`,
and `consumeShowRequest`, are deleted. `TabbedContent` gets `select(Tab)` in place of
`select(int)` and `indexOf`; with no request the dialog selects the first tab. If C2 is refused,
the same `open` is what `setVisible(true)` calls.

Evidence: the fields (`BaseDialog.java:101-103`) live only from `showTab` (`:190-194`) to
`consumeShowRequest` (`:196-209`). The only callers of `showTab` are `SongSettingsDialog.java:100-106`,
each with a tab that the dialog passed to `createTabbedContent` (`:93`), so the branches for a
foreign tab and for no tabbed content (`BaseDialog.java:206-208`) are dead.

### C4. The teardown of a failed show and of a close is one method

The structure: `private void tearDown()` does `dialog.dispose()`, `mainFrame.visibleDialogs().hidden()`
and `dispose()`, in that order. The `catch` of the show and the `finally` of the close call it.

Evidence: the same three calls stand at `BaseDialog.java:315-317` and `:333-338`.

### C5. The field `disposed` is deleted

The structure: `dispose()` cancels the bindings and removes the AWT listener with no flag.

Evidence: both calls are already safe to repeat: `Bindings.dispose` cancels and clears its list
(`binding/Bindings.java`, `dispose`), and `Toolkit.removeAWTEventListener` ignores a listener that
is not registered. `ide_find_references` on `BaseDialog#dispose` finds two callers, both in
`setVisible` (`:317`, `:338`), so `Disposable`'s "idempotent" holds without the flag.

### C6. `TabbedContent` builds its tabs, and no tab calls `build()`

The structure: the constructor of `TabbedContent` calls `build()` on each tab before it adds the
tab. `Tab.build()` is `private`, which the top-level class cannot reach from `TabbedContent`, so it
is package-private `final`. The six `build()` calls, the sentence at `BaseDialog.java:489-490` and
the rule "End a `Tab` subclass constructor with `build()`" in `guides/conventions/dialogs.md` are
deleted.

Evidence: no type holds the obligation; a tab that omits the call comes up empty. In all six tabs
`build()` is the last statement of the constructor (`PreferencesDialog.java:168`, `:322`, `:426`,
`SongSettingsFontTab.java:95`, `SongSettingsTitleTab.java:195`,
`SongSettingsAttributionTab.java:231`), and both dialogs hand their tabs to `createTabbedContent`
in their own constructors.

Ruled out: each tab keeps the call. A new tab that omits it compiles and shows nothing.

### C7. `BaseDialog.tabbedContent` stays `@Nullable`, assigned by `createTabbedContent`

It is honestly partial: six of the eight dialogs have no tabs. The two callers
(`PreferencesDialog.java:122`, `SongSettingsDialog.java:93`) each call once, in the constructor, so
no check against a second call is added.

Ruled out:

- **A constructor parameter of `BaseDialog`.** `Tab` is an inner class of the dialog, so no tab
  exists before `super(...)` returns.
- **A subclass `TabbedDialog`.** One tabbed dialog extends `BaseDialog` and the other
  `StandardDialog`.

### C8. Two branches of `TabbedContent` that nothing reaches are deleted

The structure: `select` is `tabList.setSelectedIndex(tabs.indexOf(tab))`, with no branch for an
index that is already selected, and `initialFocus` takes the tab and reads
`tab.getInitialFocus()` with no range check. The listener passes the selected tab to the same
method.

Evidence: `select` (`TabbedContent.java:96-103`) is called only from the show
(`BaseDialog.java:285`), once per instance, and nothing else sets the selection before it, so the
selection is -1 there. `initialFocus` (`:106-109`) gets an index from a selection or from
`indexOf` of one of the tabs.

### C9. Defect: a Command-click on the selected tab clears the highlight of the sidebar

The sidebar list is in `SINGLE_SELECTION`, and Swing's `BasicListUI.Handler.adjustSelection`
answers a menu-shortcut click on a selected row with `removeSelectionInterval`. The tab stays on
screen and no row is highlighted. Command-Space on the list does the same.

The structure: a private nested class of `TabbedContent`, `KeptSelectionModel extends
DefaultListSelectionModel`, sets `SINGLE_SELECTION` and overrides `removeSelectionInterval` to do
nothing. The list uses it, so a selected tab stays selected. The check `index < 0` of
`showSelected` (`TabbedContent.java:144-146`) is deleted.

Ruled out: the listener selects the shown tab again when the index is -1. It needs a field for the
shown tab beside the selection that states the same fact, and the check stays.

### C10. `LabeledField` has a factory for each arrangement, and no `LabelPosition`

The structure: `LabeledField.stacked(String, JComponent)` puts the label above the field, and
`LabeledField.beside(String, JComponent)` and `beside(JLabel, JComponent)` put it on the left. The
enum `LabelPosition` and both `of` methods are deleted.

Evidence: `LabeledField.java:47-49` only forwards `LEFT` to the other overload, and the rest of the
method is the `TOP` body. Every caller passes a constant (`ide_find_references` on
`LabeledField#of`): `LEFT` at `SongSettingsDateInputRow.java:201` and `:207`, `TOP` at the others.

Ruled out: keep the enum. The parameter selects between two bodies that share nothing.

### C11. `TitledSection` takes the insets of its border in its constructor

The structure: `TitledSection(String title)` and `TitledSection(String title, Insets insets)`.
`StandardTitledBorder` takes the insets in its constructor, its field is `final`, and `setInsets`
is deleted. `PreferencesDialog.createPlaybackSection` passes the insets and has no cast.

Evidence: `ide_find_references` on `StandardTitledBorder#setInsets` finds one call,
`PreferencesDialog.java:386`, on `(StandardTitledBorder) section.getBorder()`.

Ruled out: `TitledSection.setInsets`, which delegates to the border. It keeps a section whose
border changes after it is built, although its one caller knows the insets when it builds it.

### C12. `DialogGeometry.size` stays `@Nullable`, and the check of resizability stays

It is honestly partial: the entry of a dialog that is not resizable has no size. The value is read
from the preferences file (`prefs/PrefsKey.java`, `DialogGeometriesKind.decodeGeometry`), so a
resizable dialog can find an entry with no size, and a fixed one an entry with a size.

Ruled out:

- **A size in every entry.** A stored entry with no size is then dropped, so each fixed dialog
  loses its saved position, or gets a filler size.
- **A sealed type, placed or sized.** It renames the `null`, and the window must still ask whether
  it is resizable before it takes a stored size.

### C13. `DialogGeometry` reads itself from a window, and applies itself to one

The structure: `static DialogGeometry of(JDialog window)` and `void applyTo(JDialog window)` on
`DialogGeometry`, both package-private, with `window.isResizable()` as the test. `applyTo` is the
body of `BaseDialog.applyGeometry`, and `of` is the two statements of the close. The record owns
the meaning of `size`, and so the rule that only a resizable window has one.

Evidence: `BaseDialog.java:326-328` and `:343-356` are the only places that write or read the two
components outside `PrefsKey`.

Ruled out: the two stay in `BaseDialog`. The rule of `size` is then stated in the window class,
away from the type whose value it is.

### C14. `DialogGeometryStore` takes `Class<? extends BaseDialog>`

Both methods take `Class<?>` (`DialogGeometryStore.java:41`, `:45`), and the one caller passes the
class of a dialog (`BaseDialog.java:295`, `:328`). The key stays the simple name, which is the
stored form.

### C15. The payload of `DialogVisibilityDidChangeNotification` is an enum

The structure: a nested `public enum Dialogs { ON_SCREEN, NONE_ON_SCREEN }`, taken by the
constructor and read by `dialogs()` in place of `isVisible()`. It is still one message type.

Evidence: the constructor takes a state as a `boolean`
(`message/notification/DialogVisibilityDidChangeNotification.java:29`), which
`.claude/rules/java.md`, *Boolean "type" parameters*, forbids. The two readers are
`ui/component/score/PreviewElementManager.java:242` and
`ui/platform/mac/MacNativeMenuController.java:66`.

Ruled out:

- **Keep the `boolean`.** It breaks the rule above.
- **No payload, and each handler asks `VisibleDialogs.any()`.** Each handler then needs a route to
  the main frame for a fact that the sender has in its hand.

### C16. `VisibleDialogs` keeps its count, with `shown()` and `hidden()`

That `hidden()` follows each `shown()` once is held by C4: both teardown paths are one method.

Ruled out: `shown()` returns a handle that the dialog closes. The close would read the handle from
a field that is `null` until the show, which is the state that C1 removes.

### C17. What else stays

- **`repackToContent`'s `!isShowing()`** (`BaseDialog.java:415`): tabs and bindings call the re-pack
  while the dialog is being built and filled, before the window is up
  (`PreferencesDialog.java:547`, `SongSettingsAttributionTab.java:207`).
- **`savedFocusOwner`** and its check (`:107`, `:257`): a window can lose focus with no focus owner.
- **`getDefaultButton`** as `@Nullable` (`:361`, `:271`): `PreferencesDialog` has no default button.
- **`Tab.getInitialFocus`, `ShowRequest.focus`, `requestFocusLater`'s parameter** as `@Nullable`:
  "no control named" is an answer.
- **`DialogGeometryStore.load`** as `@Nullable`: a lookup that misses.
- **`event.getValueIsAdjusting()` and `tabCards.isShowing()`** (`TabbedContent.java:71`, `:173`):
  a drag over the sidebar fires adjusting events, and the first selection happens before the window
  is up.
- **The `instanceof MouseEvent`** of `RepackHold` (`BaseDialog.java:466`): it is how the listener
  gets the type.
