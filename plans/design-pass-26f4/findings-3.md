# Design Pass 26f4 — Step 3: Unrepresentable states and placement

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`. `UIUtils` lines are those
of `util/UIUtils.java` in the tree that step 2 left.

**Yield.** Guards retired: 9 (items 4, 5, 6, 10, 11, 12, 13), and `@Nullable` retired: 8 (items 4, 5, 10, 11,
12, 13). Types introduced to carry an invariant that the code does not carry now: 2 (items 6, 7).

With every item built, `UIUtils` keeps `MENU_SHORTCUT_MASK`, `pressDefaultButton`, `plainTextHtml`, `beep`,
`isLeftClick`, `isLeftDoubleClick`, `spacingBorder`, `setFlexibleWidth` and `hexRgb`. That is the list that the
**Decision:** of step 2, item 1, names, less the label font, which item 2 places in `font/InstalledFonts`.

## Decisions

### 1. Which type owns where a dialog opens and the keys that close it

**Decision:** Structure A. A new final class `songscribe.ui.DialogWindows` has the static `position(JDialog,
@Nullable Component parent)` and `addCloseKeys(JDialog)`, and holds `SCREEN_MARGIN_VIEW_PX`,
`DIALOG_CENTER_HEIGHT_FRACTION` and a private `getParentWindow`.

`positionDialog` (`:381`, with `SCREEN_MARGIN_VIEW_PX`, `DIALOG_CENTER_HEIGHT_FRACTION` and `getParentWindow`,
`:396`) has the callers `ui/dialog/BaseDialog.java:218`, `ui/dialog/AboutDialog.java:154` and
`ui/OptionDialogs.java:185`. `addStandardDialogKeyBindings` (`:404`, Escape and the menu shortcut with W) has
the callers `ui/dialog/BaseDialog.java:182` and `ui/OptionDialogs.java:184`. Both state what every dialog of
the app gets, and the second takes a repository type, `KeyBinding`, so neither stays in `UIUtils`. No type owns
the concept. After the other items, `getParentWindow` has no caller but `positionDialog`, so it goes with it as
a private method, whichever structure is taken.

**Structure A — a new final class `songscribe.ui.DialogWindows`** with the static `position(JDialog,
@Nullable Component parent)` and `addCloseKeys(JDialog)`.

- Pro: one name for both, usable by `BaseDialog`, `OptionDialogs` and `AboutDialog`, which share no supertype
  but `JDialog`.
- Con: No real downside.

**Structure B — both become members of `ui/OptionDialogs`.**

- Pro: no new type, and `OptionDialogs` is already a caller of both.
- Con: `OptionDialogs` shows alerts and confirms. `AboutDialog` and `BaseDialog` show none, and would reach
  into the alert class to be placed.

**Structure C — `position` becomes a static member of `ui/dialog/DialogGeometry`, and `addCloseKeys` a static
member of `KeyBinding`.**

- Pro: each sits beside a related type.
- Con: `DialogGeometry` is a stored location and size, which `position` neither reads nor makes, and
  `ui/OptionDialogs` would depend on `ui/dialog` for it. A dialog's close keys on `KeyBinding` make the general
  binding record know one window event.

### 2. The package of the `UIUtils` that is left

**Decision:** Structure A, with the label font placed in `font`. `UIUtils` moves to `songscribe.ui.UIUtils`, and
`src/test/java/songscribe/util/UIUtilsTest.java` in the record's *Target* becomes `ui/UIUtilsTest.java`. The label
font does not go with it: it becomes `public static Font labelFont()` on `font/InstalledFonts`, which returns
`UIManager.getFont("Label.font")` with no fallback. `InstalledFonts.createFont` calls it locally, and
`ui/KeyDisplay.java:65` calls `InstalledFonts.labelFont()`. `createFont`'s contract already names the
look-and-feel's label font, so no package edge from `font` to `ui` is made. The class Javadoc of `InstalledFonts`
speaks of installed faces only, so step 4 extends it to cover the label font.

After the other items, `UIUtils` imports one repository type, `ui/FlatLafKey`. Its callers outside `ui` are
`font/InstalledFonts.java:106` (`labelFont`).

**Structure A — it moves to `songscribe.ui.UIUtils`**, and `src/test/java/songscribe/util/UIUtilsTest.java` in the
record's *Target* becomes `ui/UIUtilsTest.java`.

- Pro: every member is a Swing or AWT operation, or the text of one, and `util` no longer imports `ui` for it.
- Con: `font/InstalledFonts` imports from `ui`, and `ui` imports `font`, so the two packages depend on each
  other through that one call.

**Structure B — it stays in `songscribe.util`.**

- Pro: `font` depends on no UI package for this.
- Con: `util.UIUtils` imports `ui.FlatLafKey` for `spacingBorder`, so `util` depends on `ui`.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 3. Button configuration from an action moves onto `UIAction`

`configureButtonFromAction` (`:194`), `handleActionPropertyChange` (`:209`) and `setIcon` (`:217`) become
public instance methods of `ui/action/UIAction`: `configureButton(AbstractButton)` and
`buttonDidFollow(AbstractButton, String propertyName)`, with the icon part private. `FONT_ICON_KEY` and
`FONT_KEY` (`ui/action/UIAction.java:296-297`) become private. `UIAction` owns them: it alone writes them, and
`ide_search_text` for `FONT_ICON_KEY|UIAction\.FONT` in `src/**` answered `UIAction` and `UIUtils` only. Callers:
`ToolbarButton`, `ToolbarToggleButton`, `ZoomStatusBarPanel.ZoomButton`, `StickyToggleButton`,
`ModeCycleButton` and `PopupMenuButton`, all in `ui/component`.

Ruled out: a helper class in `ui/component`. The two keys then stay public for a class that owns neither.

What stays: `if (selected != null)` (`:200`), because an action that is not selectable has no `SELECTED_KEY`;
`if (icon != null)` (`:234`), because `ActionPresentation.icon` is optional and `PopupMenuButton` configures
itself from any action.

### 4. The guards of the button configuration go

- `setIcon`'s `action == null` (`:218`) and its `@Nullable`: the one caller (`:195`) passes a non-null
  `UIAction`.
- `addAction` (`:241`) and its `instanceof UIAction`: the one caller, `ui/action/UIAction.java:327`, passes
  `this`. The method is deleted, and that line calls the method of item 9.

### 5. The tooltip of an action becomes `ToolTip.describe(JComponent, Action)`

`setToolTipText(JComponent, Action)` (`:116`) moves to `ui/ToolTip.java` as a public static method. `ToolTip`
owns how a heading, an accelerator and a description become a tooltip. It takes `Action`, not `UIAction`,
because `ui/dialog/PreferencesDialog.java:672` passes a plain `AbstractAction`.

- `action == null` (`:117`) and its `@Nullable` go: all three callers (`:196`, `:213`,
  `PreferencesDialog.java:672`) pass a non-null action.
- `!tip.isEmpty()` (`:124`) goes: no producer gives an empty string. `ide_search_text` for `SHORT_DESCRIPTION`
  in `src/main/**` answered these writers: `UIAction.java:316` (`ActionPresentation.tooltip`),
  `ToggleMessagesAction.java:68`, `HairpinAction.java:85`, `ui/playback/PlayStopAction.java:122` and
  `PreferencesDialog.java:669`, each with a string of the app's string table or `ScaleState.tooltip()`.
  `tip != null` stays, because `ActionPresentation.tooltip` is optional.
- `actionName == null ? "" : actionName` (`:126`) becomes `Objects.requireNonNull`: each action with a tooltip
  is built with `ActionPresentation.named` (the one `unnamed()` is `ui/action/CycleModeAction.java:44`, with no
  tooltip), and `ScaleAction` gets its name first (`PreferencesDialog.java:667`).

Ruled out: an empty heading for a missing name. It hides an action built wrong.

### 6. One value holds a font icon of an action

**Decision:** as below. `buttonDidFollow` (item 3) then compares with `FONT_ICON_KEY` only.

`UIAction.setIcon` (`ui/action/UIAction.java:396`) puts the text under `FONT_ICON_KEY` and the font under
`FONT_KEY`, and `UIUtils` (`:224-229`) reads the two and casts each, so "a text has a font" is a convention. A
private record `FontIcon(String text, Font font)` goes under the one key `FONT_ICON_KEY`, and `FONT_KEY` is
deleted. `setIcon` puts `null` under the key of the other kind, so an action has one kind after any call, and
becomes `protected`: its callers are the constructor (`:320`) and `ui/playback/PlayStopAction.java:101,107`
(`ide_find_references` on `UIAction#setIcon`).

Ruled out: the two keys stay. A change of the text then redraws with whatever font the other key holds at that
moment.

### 7. `KeyBinding.condition` becomes an enum

`ui/KeyBinding.java` takes a nested `enum Scope { FOCUSED, IN_FOCUSED_WINDOW }`, which holds the `WHEN_*` value.
`ide_search_text` for `new KeyBinding` answered `ui/component/LyricEditor.java:695` (`WHEN_FOCUSED`) and
`UIUtils` (`:412,414`, `WHEN_IN_FOCUSED_WINDOW`). No caller passes `WHEN_ANCESTOR_OF_FOCUSED_COMPONENT`.

Ruled out: the `int`. Any number compiles.

### 8. One record binds every keystroke to a component

**Decision:** the record is `(Scope scope, KeyStroke keyStroke, Object actionKey, Action action)`, with a static
factory for a `Runnable`. It has `bindTo(JComponent)` and also `unbindFrom(JComponent)`, which removes the
keystroke from the input map of the scope and the key from the action map. Five sites go through it:

- `ui/KeyBinding.java:38-39`;
- `UIUtils.registerActionKeystroke` (`:254-256`);
- `ScoreInputHandler.KeyBindings.register`, which keeps its `bindings` map and holds the component in place of
  the two maps;
- `ui/dialog/PreferencesDialog.java:515-516`;
- `ui/dialog/AnnotationDialog.java:209-213`, with `bindTo` and `unbindFrom` under `Scope.FOCUSED`.

`ui/component/ScoreView.java:372-377` writes the input map alone, and `ui/component/NumericSpinner.java:88-89`
only reads, so neither is a site.

`KeyBinding` becomes `(Scope scope, KeyStroke keyStroke, Object actionKey, Action action)`, with a static
factory for a `Runnable`, and `bindTo` is the one place that writes an input map and an action map together.
Four places do it now: `ui/KeyBinding.java:38-39`, `UIUtils.registerActionKeystroke` (`:248`),
`ui/component/ScoreInputHandler.java` (`KeyBindings.register`, which keeps its map of bindings and calls
`bindTo`), and `ui/dialog/PreferencesDialog.java:515-516`.

Ruled out: the record keeps `String actionKey` and `Runnable`. It cannot bind an `Action`, so the other three
places stay.

### 9. A keystroke of an action is bound by the action, under itself

`registerActionKeystroke` (`:248`) becomes `UIAction.bindKeystroke(KeyStroke)`, package-private, which binds on
`mainFrame.getRootPane()` through item 8 with the action itself as the key. Its callers are the constructor
(through item 4), `ui/action/DeleteAction.java:59` and `ui/action/Actions.java:331`, and each passes that root
pane now. The key is the action command now (`:253`), which `ActionPresentation` allows to be `null`: an action
with an accelerator and no command then gets no binding, with no error. With the action as key that state cannot
happen. `ide_search_text` for `getActionMap\(\)` in `src/**` answered no reader of the root pane's maps.

Ruled out: a constructor check that an accelerator has a command, which is a check where no check is needed.

### 10. The focused text field is a question for `MainFrame`

**Decision:** as below. `ScoreView` holds no `MainFrame`, so `ScoreView.isEditingText()` returns
`MainFrame.getInstance().isEditingText()`. `MainFrame.isEditingText()` is true when the focus owner is a showing
`JTextComponent` whose window ancestor is this frame, so a text field in a dialog answers false. The static form
with a `Window` parameter is ruled out because it keeps the `@Nullable` `getWindow()` and the `window == null`
branch for a window that is always the main frame when a key event arrives.

`isEditingTextIn(Window)` (`:490`) becomes `MainFrame.isEditingText()`: the focus owner is a showing
`JTextComponent` in this window. Its callers, `ui/action/UIAction.java:624` and
`ui/component/ScoreInputHandler.java:131`, both ask about the main window. `InputHandlerCallback.getWindow()`
(`ui/component/InputHandlerCallback.java:45`, `ScoreView.java:679`), whose one caller is that line, becomes
`isEditingText()`. `getFocusedFrame` (`:367`) is deleted. Retired: `window == null` in `ScoreInputHandler`, and
the `@Nullable` of `getWindow` and `getFocusedFrame`.

Ruled out: the method stays static with a `Window` parameter. No caller has a second window to ask about.

### 11. The component under the pointer is a question for `MainFrame`

`getComponentUnderMouse` (`:339`) becomes `MainFrame.componentUnderPointer()`, `null` when the frame has no focus
or the pointer is outside its root pane, and `getDeepestComponentAt` (`:326`) and `getApplicationFrame` (`:350`)
are deleted, with their two `@Nullable`s. The one caller is `ui/edit/InsertionPointMode.java:196`.
`ide_search_text` for `extends JFrame|new JFrame\(` in `src/main/**` answered `MainFrame` only, so the frame that
`getApplicationFrame` searches for is that one. `src/test/java/songscribe/e2e/AppDriver.java:453` calls
`SwingUtilities` itself.

Ruled out: a public `componentAt(Point)` on `MainFrame` for `AppDriver`, which is surface for a test.

### 12. The dialog pre-warm moves into `MainFrame`

`preWarmDialogPeer` (`:418`), `getJDialog` (`:437`) and the three `PREWARM_*`/`OFFSCREEN_*` constants become
private in `MainFrame`, whose `reveal` (`ui/component/MainFrame.java:339`) is the one caller and passes itself.
The return at `frame == null` (`:423`) goes, and `getParentFrame` (`:362`) with its `@Nullable` is deleted: with
items 10 and 11 it has no caller. The `catch` stays.

### 13. `plainTextHtml` and the label font take no absent value

**Decision:** `plainTextHtml(String)` loses its `@Nullable` and its `null` branch. `getUIFont(String)` becomes
`InstalledFonts.labelFont()` with no fallback, by item 2, and not `UIUtils.labelFont()`.

- `plainTextHtml(String)` loses its `@Nullable` and its `null` branch (`:152`): `ui/ToolTip.java:73,78,81` pass
  record components and a concatenation, and `ui/component/MainFrame.java:850` passes `getDisplayName()`, all
  non-null under `@NullMarked`.
- `getUIFont(String)` (`:480`) becomes `labelFont()`, which returns `UIManager.getFont("Label.font")` with no
  fallback. Both callers (`font/InstalledFonts.java:106`, `ui/KeyDisplay.java:65`) pass that key, and every look
  and feel declares it, so the `new JLabel()` branch (`:483`) never runs.

Ruled out: `getUIFont(key)` without the fallback, which answers `null` for a key that no caller passes.

### 14. `initToolbarButton` moves to `Toolbar`

It (`:308`) becomes a package-private static method of `ui/component/Toolbar`, which owns
`Toolbar.BUTTON_DIMENSION`. All its callers are buttons of `ui/component`.

### 15. `ZoomButton` extends `ToolbarButton`

`ui/component/ZoomStatusBarPanel.java:131-156` repeats the two overrides of `ToolbarButton`
(`ui/component/ToolbarButton.java:37-53`). `ToolbarButton` gets a `protected` constructor that takes the size,
and `ZoomButton` keeps only that call and its client property. `ide_search_text` for
`instanceof (ToolbarButton|…|ZoomButton)` in `src/**` answered nothing.

The `instanceof UIAction` test of `ToolbarButton` and `ToolbarToggleButton` stays: `ModeCycleButton` passes a
`null` action (`ui/component/ModeCycleButton.java`), and Swing gives it to `configurePropertiesFromAction`.

Ruled out: each of the three classes keeps its own two overrides, now of one line each. `ZoomButton` is then a
second copy of `ToolbarButton`.

### 16. `fitPopupToScreen` moves to `KeyCellRenderer`

It (`:288`) becomes private in `ui/KeyCellRenderer`, whose `createCombo` (`:93`) is the one caller and owns the
cell height. It reads the window with `SwingUtilities.getWindowAncestor`, because a combo is no window.
`Math.max(1, …)` stays, for a screen shorter than one cell. `src/test/manual/songscribe/ui/dialog/KeyChange.md:3`
names the new member.

### 17. The hidden cursor moves to `LineOverlayComponent`

`HIDDEN_CURSOR` (`:93`) becomes a private constant of `ui/component/score/LineOverlayComponent`, its one
production reader (`:169,302`). It stays `@Nullable`: a headless toolkit makes no cursor, and `null` is what
`setCursor` takes for none. `src/test/java/songscribe/e2e/PreviewTest.java:138` tests
`getCursor().getType() == Cursor.CUSTOM_CURSOR`: `ide_search_text` for `createCustomCursor` in `src/main/**`
answered this one place.

Ruled out: a public constant there, for the test alone.

### 18. The border color goes to its one reader

`getComponentBorderColor` (`:266`) and its key become a private constant and call in
`ui/dialog/FontSettingRow.java:129`.

### 19. The theme and the fonts of startup move to `SongScribe`

**Decision:** as below. The comment at `SongScribe.java:182`, which names `UIUtils.initMinimalTheme`, is corrected
with the move.

`initMinimalTheme` (`:452`) becomes `public static` in `SongScribe`, beside `buildMainWindow`, whose Javadoc
requires it (`SongScribe.java:201`). `installEagerFonts` (`:474`) becomes private there, its one caller being
`:206`. `ui/component/MainFrame.java:251` and `src/test/java/songscribe/e2e/AppDriver.java:287` call
`SongScribe.initMinimalTheme`.

Ruled out: `AppearanceManager`, which would then install the fonts and the debug inspectors, neither of which is
appearance.

### 20. `KeyBinding` is renamed `ComponentKeyBinding`

`JTextComponent.KeyBinding` hides the simple name in every text component, so
`ui/component/LyricEditor.java:695` writes the full name under a comment. The record of item 8 and the enum of
item 7 take the new name, the file becomes `ui/ComponentKeyBinding.java`, and `ui/KeyBindingTest.java` in the
record's *Target* becomes `ui/ComponentKeyBindingTest.java`.

Ruled out: the name stays. The full name and its comment stay, and the next text component needs both.

### 21. What stays

- `ToolTip.Section.accelerator` `@Nullable`: a lint section and an action with no accelerator have none.
- `ToolTip.ToolTipHold.restoredDismissDelay` `@Nullable`: it is "no delay is held", and no number can say so.
- `UsableArea.ofScreenOf`'s `@Nullable` parameter and its `configuration == null` branch: `OptionDialogs` can
  have no owner, and a window that is not displayable has no configuration.
- The `@Nullable` parent of the dialog position: `OptionDialogs.defaultParent` answers `null` when no frame shows.
- `pressDefaultButton`'s `defaultButton != null`: `JRootPane.getDefaultButton` is partial.
- `MENU_SHORTCUT_MASK`'s headless test: the toolkit throws there.
- `ToolTip` with no section, and the `Rectangle` of `UsableArea`, which is mutable: no type. The one list
  builder (`ui/component/score/LineComponent.java:812`) lists the findings of a mark that was hit, and no reader
  of `area()` writes to it (`:384-391` copies first).
- The `int`s `Icon.Glyph.fontSize` and `Icon.Svg.scaledSize`: each record has one, so no call can swap two, and
  each goes straight to the library that defines its unit (`ui/action/UIAction.java:400,403`).
- The direct `SwingUtilities.getWindowAncestor` calls (`ui/edit/GraceEntry.java:487,533`,
  `ui/component/score/LintCalloutController.java:110`): each asks about a component that is no window, which is
  that JDK method exactly.
