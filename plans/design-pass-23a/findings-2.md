# Design Pass 23a — Findings of Step 2: Class Design

This document covers step 2 only. D1, D2 and C1 each offer a structure that creates a type, so
step 3 runs on its own, on the tree that this step leaves.

Paths with no directory are in `src/main/java/songscribe/ui/dialog/`. Line numbers are those of
the tree at commit `b711e0568`.

## Decisions

### D1. The tabbed content of a dialog

**Decision:** Structure A, with `TabbedContent` built complete with its tabs:

- `TabbedContent` (package-private final, `ui/dialog/TabbedContent.java`) takes its tabs in its
  constructor, as a non-empty ordered list, and has no add operation. It owns `tabs`, `tabListModel`,
  `tabList`, `tabCards`, `tabContentArea`, the composite component, `SidebarPanel`, the selection
  listener and the other operations that A lists. It reads `tabCards.isShowing()`.
- `BaseDialog.createTabbedContent(...)` takes the tabs (the first and the rest, or a list, as the
  builder chooses), assigns `private @Nullable TabbedContent tabbedContent`, and returns the
  component. The field replaces `hasSidebar`.
- `BaseDialog.addTab`, `BaseDialog.tabs` and `BaseDialog.registerTab` are deleted.
- The call sites are `createTabbedContent(new GeneralTab(), new PlayTab(), new InstrumentsTab())`
  and `createTabbedContent(titleTab, attributionTab, fontTab)`.
- `showTab(Tab, JComponent)` keeps its signature. `TAB_LIST` stays on `BaseDialog`. `Tab` stays
  (see C10).

`BaseDialog` holds the window and, beside it, a sidebar of tabs: the fields `tabs`, `tabListModel`,
`tabList`, `tabCards`, `tabContentArea`, `tabbedContent` and `hasSidebar` (`BaseDialog.java:136`,
`:155-163`), and the methods `buildTabList`, `buildTabbedContent`, `createTabbedContent`, `addTab`,
`selectInitialTab`, `selectTab`, `shownTabInitialFocus` and the class `SidebarPanel`. Two of the
eight concrete dialog classes are tabbed: `PreferencesDialog.java:122` and
`SongSettingsDialog.java:93` are the only callers of `createTabbedContent()`
(`ide_find_references` on `BaseDialog#createTabbedContent`: 2 usages). One extends `BaseDialog`
and the other `StandardDialog`, so a subclass cannot carry the tabs.

```
A:  BaseDialog ──(0..1)── TabbedContent ──(1..n)── BaseDialog.Tab
B:  BaseDialog ──(0..n)── BaseDialog.Tab        hasSidebar: boolean
```

**Structure A — a type `TabbedContent`.** A package-private final class
`ui/dialog/TabbedContent.java` owns the six fields above except `hasSidebar`, the class
`SidebarPanel`, the list selection listener, and these operations: add a tab, select a tab by
index (the body of `selectTab` and `selectInitialTab`), the initial focus of the tab at an index,
the index of a tab, `tabWillHide` on every tab, `windowDidLoseFocus` on every tab, its component,
and the container for a button row (`tabContentArea`). It reads whether the window is up from
`tabCards.isShowing()`, so it holds no reference to the dialog. `BaseDialog` keeps one field,
`private @Nullable TabbedContent tabbedContent`, which `createTabbedContent()` assigns, and which
replaces `hasSidebar`. `createTabbedContent()` still returns the component, and `addTab(Tab)` and
`showTab(Tab, JComponent)` keep their signatures, so no dialog subclass changes. `addTab` before
`createTabbedContent()` throws. `BaseDialog.TAB_LIST` stays on `BaseDialog`, because
`src/test/java/songscribe/e2e/DialogDriver.java:218` and `SongSettingsDialogTest.java:147`, `:629`
name it, and `guides/conventions/dialogs.md:15` puts the name of a control on its dialog class.
`BaseDialog.Tab` stays where it is (see C10).

- Pro: a dialog that has no tabs builds none of the sidebar.
- Pro: `addTab` with no tabbed content cannot leave tabs that no screen shows.
- Con: the four places that branch on `hasSidebar` (`BaseDialog.java:252`, `:354`, `:622`, `:636`)
  still branch, on `tabbedContent != null`. The check moves from a `boolean` to a `@Nullable`
  field that is assigned after construction, and is not retired.

**Structure B — the tabs stay in `BaseDialog`**, with `hasSidebar`.

- Pro: no nullable field.
- Con: every dialog with no tabs builds a `JList`, its model, a `SidebarPanel` with a
  `ThemeAwareMatteBorder`, two panels and a list selection listener that it never shows
  (`BaseDialog.java:155-162`, `:277-295`): `KeyChangeDialog`, `OtherValueDialog`, `FontDialog`,
  `TempoDialog`, `AnnotationDialog` and `BeatChangeDialog`, on each opening.
- Con: `addTab` (`:310`) with no call of `createTabbedContent()` (`:301`) compiles, and adds cards
  to a panel that is in no window.
- Con: `BaseDialog` stays two concepts, the window and the sidebar of tabs.

**Ruled out: each tabbed dialog holds its own `TabbedContent`, and `BaseDialog` has hooks.**
`PreferencesDialog` and `SongSettingsDialog` have no common superclass below `BaseDialog`, so each
would override the same four hooks with the same bodies.

### D2. The rows, gaps and titled sections of a form

**Decision:** none of A, B and C. Each layout piece is a component type or a value, and no method
takes a container:

1. `LabeledField`, a public final class `ui/dialog/LabeledField.java`, is a `JPanel` with a private
   constructor and static factories that return the built row: the bodies of the two
   `addLabeledField` overloads, `addFilledFieldRow`, `addScrolledFieldRow` and `filledRow`, without
   `container.add`. It is public because `FontChooser` uses it. `LabelPosition` moves into it
   unchanged. A caller writes `container.add(LabeledField.…(…))`.
2. `Gap`, a package-private enum `ui/dialog/Gap.java`, has `NORMAL` and `LARGE`, with the keys of
   `GapSize`, and `Component horizontal()` and `Component vertical()`. A caller writes
   `section.add(Gap.NORMAL.vertical())`; `FontSettingRow.java:113` writes `Gap.LARGE.horizontal()`.
   `addSeparator`, `addLargeSeparator`, `GapSize` and the `instanceof BoxLayout` test are deleted.
3. `BaseDialog.Tab.addSectionGap()`, a protected final instance method, replaces
   `addSectionSeparator`. All 9 callers pass `this` from a `Tab.initContents`
   (`ide_find_references` on `BaseDialog#addSectionSeparator`).
4. `TitledSection` and `StandardTitledBorder` become package-private top-level classes of
   `ui/dialog`, and `TitledSection` is always vertical (see C14).
5. `BaseDialog` keeps none of the layout vocabulary.

The screen does not change: `SongSettingsAttributionTab.java:277-278` writes `Gap.LARGE.vertical()`
twice, in its horizontal row. The gap that this gives before the "different date" checkbox is the
one that commit `662a4473f` made on purpose.

`BaseDialog` holds a layout vocabulary that reads no state of a dialog: the static methods
`addLabeledField` (two overloads, `BaseDialog.java:443`, `:474`), `addFilledFieldRow` (`:492`),
`addScrolledFieldRow` (`:502`), `filledRow`, `addSeparator` (`:535`), `addLargeSeparator` (`:539`),
`addSectionSeparator` (`:543`), the enums `LabelPosition` and `GapSize`, and the nested classes
`TitledSection` (`:975`) and `StandardTitledBorder` (`:994`). Callers that are not dialogs name
the window class to reach it: `fontchooser/FontChooser.java:165-185`,
`FontSettingRow.java:113`, `SongSettingsDateInputRow.java:199-212`, `SongSettingsLayout.java:38`,
and the three top-level tabs of Song Settings (for example `SongSettingsTitleTab.java:277-328`).

**Structure A — it stays on `BaseDialog`.**

- Pro: a dialog subclass and a tab nested in one call `addSeparator(section)` with no qualifier
  (`PreferencesDialog.java:241`, `AnnotationDialog.java:126`).
- Con: `TitledSection` and `StandardTitledBorder` are `protected static`, and
  `SongSettingsLayout.java:38`, which is no subclass, reaches `TitledSection` only because it is in
  the same package. `FontChooser`, in `ui/dialog/fontchooser`, cannot build one.
- Con: `BaseDialog` stays two concepts, the window and the layout of a form.

**Structure B — a type `DialogLayout`.** A public final class `ui/dialog/DialogLayout.java` with a
private constructor takes the eight static methods, `LabelPosition` and `GapSize` unchanged.
`TitledSection` and `StandardTitledBorder` become public top-level classes of `ui/dialog`. Every
caller names `DialogLayout`.

- Pro: a caller that is no dialog names no window class.
- Con: `DialogLayout` is a class of static methods with no state, each of which takes the
  container as its first argument. `~/.claude/guides/design.md`, *Extraction*, forbids that form
  where an owner exists.

**Structure C — the container owns its rows.** A class `FormPanel extends JPanel`, with a
`BoxLayout` whose axis its constructor takes, has the instance methods `addLabeledField`,
`addFilledFieldRow`, `addScrolledFieldRow`, `addGap`, `addLargeGap`. `TitledSection extends
FormPanel`, and becomes a public top-level class with `StandardTitledBorder`. The `instanceof
BoxLayout` test of `addSeparator` (`BaseDialog.java:548-553`) goes, because the panel knows its
axis.

- Pro: the operation is on the type whose layout it depends on.
- Con: three kinds of container that are not a `FormPanel` take these operations today, so each
  needs the same methods again, or a static form stays beside the instance one: `contentPanel`, a
  `BorderLayout` panel of `BaseDialog` (`KeyChangeDialog.java:63`, `OtherValueDialog.java:58`);
  a `Tab`, which has a `GridBagLayout` (`PreferencesDialog.java:188`,
  `SongSettingsTitleTab.java:201`); and the plain panels of other types
  (`FontChooser.java:165-185`, `FontSettingRow.java:113`, `SongSettingsAttributionTab.java:248`).

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

### C1. The count of visible dialogs becomes an object, `VisibleDialogs`

`BaseDialog` holds the count in a static field (`BaseDialog.java:130`) with three static methods
(`:231-249`), which post `DialogVisibilityDidChangeNotification` at the first show and the last
close. This is the static sender that the record's *Findings claimed* names.

The structure: a public final class `ui/dialog/VisibleDialogs.java` holds the count. It has a
public constructor with no parameter, `public boolean any()`, and the package-private `shown()`
and `hidden()`, which post the notification as `incrementVisibleDialogCount` and
`decrementVisibleDialogCount` do now. `MainFrame` builds one in a final field and has the accessor
`visibleDialogs()`. `BaseDialog` calls `mainFrame.visibleDialogs().shown()` at `:654` and
`.hidden()` at `:666` and `:685`. `UIAction.enableFromDialogVisibility`
(`ui/action/UIAction.java:605`), the one reader (`ide_find_references` on
`BaseDialog#isAnyDialogVisible`: 1 usage), calls `getMainFrame().visibleDialogs().any()`. The
static field and the three static methods of `BaseDialog` go. `VisibleDialogs` still posts through
the static `MessageCenter.post`; pass 28e hands its constructor the `MessageCenter`.

Evidence that both sides reach the owner: `BaseDialog.mainFrame` (`:132`) and `UIAction.mainFrame`
(`ui/action/UIAction.java:299`) are final and not nullable.

Ruled out:

- **The count stays static on `BaseDialog`.** It stays process-global state although its one
  writer and its one reader both hold the `MainFrame` that can own it, and the sender still has no
  constructor to take the `MessageCenter` of pass 28e.
- **No count: the answer is read from the showing windows that the main frame owns.**
  `BaseDialog.setVisible` must post the notification before a modal `dialog.setVisible(true)`
  (`:654-660`), because that call blocks. `UIAction.dialogVisibilityDidChange`
  (`ui/action/UIAction.java:598-602`) reads the query from inside that post, when the window is
  not yet showing, so each `OPENS_DIALOG` action would stay enabled under the dialog.
- **Each dialog constructor takes the `VisibleDialogs`.** `guides/conventions/dialogs.md:7` gives a
  dialog constructor only `MainFrame`, a `DialogOps` and presentation constants, and each opener
  would take the object from the `MainFrame` that it already passes.

### C2. `ResolutionDialog.form` is deleted

`ui/dialog/ResolutionDialog.form` binds to `songscribe.ui.dialog.ResolutionDialog`.
`jet_brains_find_symbol` on `ResolutionDialog` answers `{}`, and `ide_search_text` for
`ResolutionDialog` under `src`, `guides`, `scripts` and the build files finds only line 2 of the
form itself.

### C3. `BaseDialog.getWindow()` is deleted

`ide_find_references` on `BaseDialog#getWindow`: 0 usages (`BaseDialog.java:751`).

### C4. `BaseDialog.isClosable()` and its guard are deleted

`jet_brains_find_implementations` on `BaseDialog/isClosable`: `[]`, so it answers `true` for every
dialog. Its one caller is the `windowClosing` listener (`BaseDialog.java:577`), which then calls
`setVisible(false)` with no condition.

### C5. `BaseDialog.registerTab` is deleted

**Decision:** `registerTab` is deleted with `addTab` (see D1), and nothing takes its body.

`ide_find_references` on `BaseDialog#registerTab`: 1 usage, `BaseDialog.java:313`.
`jet_brains_find_implementations`: `[]`. It is `protected`, and it adds a tab that has no card and
no entry in the list.

### C6. No dialog abandons a show: the `boolean` of `getData` goes

`BaseDialog.Tab.getData()` (`BaseDialog.java:949`) answers `true`, and
`jet_brains_find_implementations` on `BaseDialog/Tab/getData` answers `[]`. So the loop of
`BaseDialog.getData()` (`:801-809`) never answers `false`. Its one override
(`jet_brains_find_implementations` on `BaseDialog/getData`: `StandardDialog/getData`) is final, and
answers `false` only when `super.getData()` does (`StandardDialog.java:179-186`).

The structure: `Tab.getData()` is deleted. `BaseDialog.getData()` returns `void` and has an empty
body, and `StandardDialog.getData()` returns `void` and calls `populate(ops.read().get())`. The
branch `if (!getData())` of `setVisible` (`BaseDialog.java:614-620`) is deleted. The sentences that
describe an abandoned show go with it: `BaseDialog.java:98-99`, `:557-558`, `:797-800`, and the
comment at `ui/action/DialogOpenAction.java:80-82`, whose `if (!dialog.isShowing())` stays for the
modal show that has returned.

### C7. The branches for tabs with no sidebar are deleted

**Decision:** the two loops are deleted. The tabs exist only in `TabbedContent` (see D1), so the
tab loops of `BaseDialog` (`:589-591`, `:672-674`) become calls on `tabbedContent` where it is not
null.

The callers of `addTab` are `PreferencesDialog.java:123-125` and `SongSettingsDialog.java:94-96`
(`ide_find_references` on `BaseDialog#addTab`: 6 usages), each after `createTabbedContent()` in the
line above. So a tab exists only in a dialog with a sidebar. The loop that calls
`tabWillShow` on every tab when there is no sidebar (`BaseDialog.java:624-628`) and the loop of
`shownTabInitialFocus` for that case (`:358-366`) run over an empty list, and both are deleted,
with the sentences of `:349-350` and `:393` that describe them.

### C8. The constructor `BaseDialog(MainFrame, String)` is deleted

`jet_brains_type_hierarchy` on `BaseDialog` gives two direct subclasses. Both call the constructor
with a `Modality`: `StandardDialog.java:86` and `PreferencesDialog.java:120`. Nothing calls the
one that takes no `Modality` (`BaseDialog.java:221`).

### C9. `dialogTitle` and `modality` become private

`ide_find_references` on `BaseDialog#dialogTitle` and on `BaseDialog#modality`: 2 usages each, the
assignment in the constructor and `BaseDialog.java:570`. Both fields are `protected`
(`:133-134`), and no subclass reads them.

### C10. `BaseDialog.Tab` stays an inner class of `BaseDialog`

`Tab` reaches its dialog for five things: `bindings()`, `requireValid`, `getMainFrame()`,
`repackToContent()` (`BaseDialog.java:920-934`) and the padding key of its constructor (`:899`).
Each is a final method of `Tab`, which is what `guides/conventions/dialogs.md:36` allows a tab.

Ruled out: a static `Tab` whose constructor takes its host. A parameter of type `BaseDialog` hands
the tab its whole dialog, which `dialogs.md:36` forbids. A new interface for the host states the
same four methods a second time, with `BaseDialog` as its one implementation.

### C11. `DialogGeometryStore` stays

It is the one place that states how a dialog class names its entry in
`PrefsKey.DIALOG_GEOMETRY`. Its one caller is `BaseDialog.setVisible` (`BaseDialog.java:643`,
`:678`).

Ruled out:

- **`load` and `save` as methods of `DialogGeometry`.** `prefs/PrefsKey.java:42` imports
  `DialogGeometry`, and `DialogGeometry` would then import `songscribe.prefs.Prefs`: the value of
  a preference and the preferences would depend on each other.
- **Two private methods of `BaseDialog`.** The window class would state the name of a preference
  entry, which is a third concept in the class that D1 and D2 take two out of.

### C12. `DialogGeometry` stays a public record of `ui/dialog`

`PrefsKey` imports the value type of each preference from the package that owns the concept:
`songscribe.ui.Appearance`, `songscribe.ui.playback.PlaybackVolume`, `songscribe.midi.MidiProgram`
and `songscribe.ui.dialog.DialogGeometry` (`prefs/PrefsKey.java:37-44`).

Ruled out: the record in `songscribe.prefs`. `BaseDialog.applyGeometry` (`BaseDialog.java:694`) and
the save at `:678` are its only readers and writers outside the conversion in `PrefsKey`, so the
concept is the window's.

### C13. What else stays, with no other form

- **`Modality`** is the type of the one thing that varies between a dialog that blocks and one that
  does not. `MODELESS` has one user, `PreferencesDialog.java:120`.
- **`DialogVisibilityDidChangeNotification`** stays one message type. Its three handlers are
  `ui/action/UIAction.java:598`, `ui/component/score/PreviewElementManager.java:241` and
  `ui/platform/mac/MacNativeMenuController.java:65`.
- **`RepackHold`** stays a private inner class of `BaseDialog` (`BaseDialog.java:837`). Its one
  collaborator is `BaseDialog.repackToContent`.
- **The hierarchy `BaseDialog` ← `StandardDialog` is not reshaped here.** What varies between the
  two is the button row and the OK lifecycle, which row 23b owns.
- **The hooks `isResizable`, `getExtraWidth`, `getExtraHeight`, `getPaddedComponent`,
  `hasButtons`, `getDefaultButton` and `getButtonPanelContainer` stay**, as what a subclass varies.
  Each of the first six has an override (`FontDialog`, `PreferencesDialog`, `StandardDialog`), and
  `StandardDialog.java:167` calls the last.
- **The hooks `tabWillShow`, `tabWillHide`, `windowDidLoseFocus` and `getInitialFocus` of `Tab`
  stay.** `PreferencesDialog.InstrumentsTab` overrides each.

### C14. The constructor `TitledSection(String, int)` is deleted

**Decision:** the constructor is deleted, and `TitledSection(String)` lays its section out on
`BoxLayout.Y_AXIS`.

`ide_find_references` on the constructor `TitledSection(String, int)`: 1 usage,
`BaseDialog.java:978`, which is `TitledSection(String)` passing `Y_AXIS`.
