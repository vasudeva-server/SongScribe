# Design pass 25j — step 2, class design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`, `guides/` or `plans/`.
Several items dissolve a type, so this document covers step 2 only.

## Decisions

### D1. Which type owns "a checked button cannot be unchecked by a click"

**Decision:** A. `StickyToggleButton` dissolves; the three callers build `new ToolbarToggleButton(action)`, and `StickyUIAction.performAction` alone keeps the mark. The comment at `PopupToolbarButton.java:65-66` names the listener of `StickyToggleButton`, so it does not carry over.

`StickyToggleButton` (`ui/component/StickyToggleButton.java:55-63`) and `StickyUIAction.performAction`
(`ui/action/StickyUIAction.java`) both implement it. The button is not bound to its action
(`StickyToggleButton.java:41-47`): it listens to the action by hand, and on a click it sets its own state back, or
sets the action checked and calls `actionPerformed`. `StickyUIAction.performAction` does the same for a bound
control: for a source that is not the root pane, an unchecked action is a control that just flipped a checked
action, so it checks the action again and returns. Its comment names the check box menu item as that control.
Every action that reaches a `StickyToggleButton` is a `StickyUIAction`: `Actions.repeatActions` and
`Actions.barlineActions` are `List<BarTypeAction>`, `durationActionGroup` is `ActionGroup<ElementTypeAction>`
(`ElementTypeAction extends StickyUIAction`), and `FinalDoubleBarlineAction extends StickyUIAction`. Callers:
`toolbar/DurationToolbar.java:31`, `toolbar/BarlineToolbar.java:31`, `PopupToolbarButton.java:63`
(`ide_find_references` on `StickyToggleButton`, `src/**`: these three constructions).

- **A. `StickyToggleButton` dissolves into `ToolbarToggleButton`.** The three callers build
  `new ToolbarToggleButton(action)`, which binds the action. Swing flips the button and the action's
  `SELECTED_KEY`, the action performs, and `StickyUIAction` alone keeps the mark.
  - Pro: one owner of the rule, the one whose Javadoc already states it for a click and for a shortcut.
  - Pro: the button follows icon, enabled state, check mark and tooltip through `actionPropertyChanged` and
    `UIAction.showPropertyChange`, as every other toolbar button does, in place of a full `configureButton` on each
    property change (`StickyToggleButton.java:50-52`).
  - Con: a click on a checked button now sets the action unchecked and then checked, so each property listener of
    the action gets two `SELECTED_KEY` events where it gets none today. `ActionGroup.propertyChange`
    (`ui/action/ActionGroup.java`) ignores the first and finds nothing to uncheck at the second, and
    `BasePopupButton.java:60` recomputes. A check box menu item on the same actions already produces this
    sequence. Not every listener of `ElementTypeAction` and `BarTypeAction` was read.
- **B. `StickyToggleButton` stays, and its parameter narrows to `StickyUIAction`.**
  - Pro: no listener sees an unchecked state between two checked ones.
  - Con: the rule stays in two types, and a change to `StickyUIAction.performAction` for a click has no effect on
    a toolbar click, because `StickyToggleButton.java:58-59` returns before the action is called.

Leaning to A, because B keeps a second implementation only to avoid two events that a menu item already sends.

### D2. Whether the tuplet button follows the first grade that fits the selection

**Decision:** A. The face is set once: the constructor calls `showFaceOn(triplet)` and then `refreshFromActions()`, so that the enabled state comes from all six actions. The three handlers, `updateDefaultAction`, the field `operations`, the bus subscription, and the `MusicEditOperations` parameter of `TupletPopupButton`, `ModifyNoteToolbar`, `MainToolbarPanel` and `MainFrame.java:630` are deleted. `tupletActions` stays for `TupletMenuItems.rebuild`.

`TupletPopupButton` shows an action on its face with `showOnFace` → `UIAction.showFaceOn`
(`ui/action/UIAction.java:406`), which sets the icon, the enabled state, the action command and the component
name. Three bus handlers (`TupletPopupButton.java:65-83`) call `updateDefaultAction` (`:88-97`), which asks
`MusicEditOperations.tupletMenuState()` and shows the first action whose grade is valid. A click on the button
never performs that action: `BasePopupButton.actionPerformed` (`BasePopupButton.java:105`) only opens the menu.
Every `TupletAction` has the same icon, `withGlyphIcon("\uF376", 18)` (`ui/action/TupletAction.java`, the
constructor), and the same rules, so the icon and the enabled state do not depend on which grade is shown.
`BasePopupButton.setEnabledFromActions` (`:92`) sets the enabled state from all the actions again at each
property change. What the shown grade changes is the component name and the action command of the button.
Readers of those: no production code reads either (`BasePopupButton.actionPerformed` ignores the event). No test
looks the button up by a grade: `ide_search_text` for `tupletAction|TupletPopupButton` in `src/test/**` finds
`findByType(TupletPopupButton.class)` at `src/test/java/songscribe/e2e/MenuButtonTest.java:137` and no
`requireButtonOf` of a tuplet action.

- **A. The face is set once.** The constructor shows the triplet action, as now. The three handlers,
  `updateDefaultAction`, the fields `operations` and `tupletActions` as far as only they read them, the bus
  subscription (`:56`), and the `MusicEditOperations` parameter of `TupletPopupButton`, `ModifyNoteToolbar`
  (`toolbar/ModifyNoteToolbar.java:30`) and `MainToolbarPanel` (`toolbar/MainToolbarPanel.java:47`) are deleted.
  `MainFrame.java:630` passes two arguments.
  - Pro: no process listener, and no question to `tupletMenuState()` whose answer nobody can see.
  - Con: the component name of the button stays `triplet` when another grade fits. A test that later wants "the
    button of the first valid grade" by name finds none; no test does now.
- **B. The face keeps following the selection**, as now.
  - Pro: `MenuButtonTest.testAMenuButtonKeepsItsOwnToolTipWhenItShowsAnotherItem` keeps a case to drive.
  - Con: three handlers and a constructor parameter through three classes compute a name that nothing reads,
    and the handler of the button can run before the handlers of the actions on the same notification, so
    `showFaceOn` sets the enabled state from an action that is not yet updated (`UIAction.showFaceOn`,
    `button.setEnabled(isEnabled())`), until the next property change corrects it.

Leaning to A. The doubt: commit `4b5b96af7` (pass 24d) kept this mechanism on purpose ("Keep the tuplet button
pressed when its shown command changes"), and the comment of the test says the button "shows the first grade that
fits". If a different look for each grade was meant and never built, that is a question for the user, and this
item does not settle it.

### D3. What `PopupMenuButton` is

**Decision:** A. `PopupMenuButton` dissolves. `StaffAnnotationPopupButton extends BasePopupButton`, final, adds one `JMenuItem` for each of its actions in its constructor. `TupletPopupButton extends BasePopupButton`, final, fills its menu only through `TupletMenuItems.rebuild`, and calls `showFaceOn` itself, as in D2.

After C2, C3 and C4, `PopupMenuButton` holds two things, each with one user: the loop that adds one `JMenuItem`
for each action (`PopupMenuButton.java:63-65`), which only `StaffAnnotationPopupButton` needs, because
`TupletPopupButton` replaces its items at each opening (C3); and `showOnFace` (`:92`), which only
`TupletPopupButton` calls, with a `@Nullable defaultAction` (`:47`) that is `null` for the other
(`StaffAnnotationPopupButton.java:35`). Subclasses: these two (`jet_brains_type_hierarchy`, sub, on
`ToolbarToggleButton`).

- **A. `PopupMenuButton` dissolves.** `StaffAnnotationPopupButton extends BasePopupButton` and adds its four
  items in its constructor. `TupletPopupButton extends BasePopupButton`, fills its menu only through
  `TupletMenuItems.rebuild`, and calls `showFaceOn` itself.
  - Pro: no nullable parameter that selects between two kinds of button, and no type whose two halves have no
    common user.
  - Con: none found in the code. A third button with a fixed menu of actions would write the loop again.
- **B. `PopupMenuButton` stays as the button with a fixed menu of actions**, with one constructor
  `(actions, toolTip)`; `TupletPopupButton` leaves it for `BasePopupButton`.
  - Pro: the loop has a name.
  - Con: `PopupMenuButton` then has one subclass, which only passes a tooltip and sets an icon
    (`StaffAnnotationPopupButton.java:32-40`): two types for one button, the same form that D4 asks about.

Leaning to A. The answer should agree with D4.

### D4. Whether `PopupToolbarButton` and `BarlinePopupButton` are one type

**Decision:** A. One type, `BarlinePopupButton extends BasePopupButton`, final, holds what `PopupToolbarButton` holds; `PopupToolbarButton` is deleted.

`PopupToolbarButton` has one subclass and no other construction (`ide_find_references` on `PopupToolbarButton`,
`src/**`: only `BarlinePopupButton.java:35`). `BarlinePopupButton` passes a tooltip and a list and sets an icon
(`BarlinePopupButton.java:40-54`). `PopupToolbarButton` is not general: `popupAnchor` (`PopupToolbarButton.java:116`)
looks for `MainToolbarPanel`.

- **A. One type, `BarlinePopupButton extends BasePopupButton`**, final, holding what `PopupToolbarButton` holds.
  - Pro: one type for one button. The tests already find it as `BarlinePopupButton`
    (`src/test/java/songscribe/e2e/AppDriver.java:658`, `MenuButtonTest.java:229`, `PreviewTest.java:736`).
  - Con: none found in the code.
- **B. Both stay.**
  - Pro: the popup of buttons and the list of barlines are stated apart.
  - Con: `PopupToolbarButton` is a public, non-final class that only one subclass can use correctly, since it
    assumes the main toolbar above it.

Leaning to A.

### D5. One form for a group of the main toolbar

**Decision:** A. No subclass: `MainToolbarPanel` builds each of the nine groups in a private method that returns a `Toolbar`, the seven classes are deleted, `Toolbar` is final, and the line `guides/subsystems/accidentals.md:14` is deleted.

Seven groups are subclasses of `Toolbar` whose whole body is a constructor that adds buttons
(`toolbar/AccidentalToolbar.java:28`, `ArticulationToolbar.java:28`, `BarlineToolbar.java:29`,
`DotRestToolbar.java:28`, `DurationToolbar.java:29`, `ModifyNoteToolbar.java:30`, `PlaybackToolbar.java:29`). Two
groups are a `new Toolbar()` filled in a method of `MainToolbarPanel` (`toolbar/MainToolbarPanel.java:93-97`,
`:99-104`). Nothing outside `toolbar/` names a subclass: `ide_search_text` for
`\b(Accidental|Articulation|Barline|DotRest|Duration|ModifyNote|Playback)Toolbar\b` in `src/**` without
`toolbar/**` finds nothing. `guides/subsystems/accidentals.md:14` lists `AccidentalToolbar` as a member.

- **A. No subclass.** `MainToolbarPanel` builds each group in a private method that returns a `Toolbar`, as it
  does for the mode group and the staff annotation group. The seven classes are deleted, `Toolbar` becomes
  final, and the guide line goes.
  - Pro: one form, and no type that carries neither state nor behavior.
  - Con: the accidentals subsystem loses the type by which its guide names its toolbar group; the group is then
    a method of `MainToolbarPanel`.
- **B. Every group is a subclass.** `ModeToolbar` and `StaffAnnotationToolbar` are added.
  - Pro: each group has a name that a guide or a test can point to.
  - Con: nine public types whose only member is a constructor, and `Toolbar` must stay open for extension only
    to be filled.

Leaning to A.

### D6. What `ModeCycleButton` extends

**Decision:** A. `ModeCycleButton extends JButton`, final, and calls `Toolbar.initButton(this, Toolbar.BUTTON_DIMENSION)` in its constructor, with no model swap and no `setSelected(false)`. It shows the current `ModeAction` with `showFaceOn` and `ToolTip.describe`, never `configureButton`, which sets the checked state of the action on the button model (`UIAction.java:392-396`). The listener on `selectModeAction` and the process listener stay. The hover shade of this button becomes that of the other push buttons of the toolbar (`Button.toolbar`), as on `ModifyNoteToolbar.java:31-37` and `PlaybackToolbar.java:30-31`; the build records this change.

`ModeCycleButton extends ToolbarToggleButton` (`ModeCycleButton.java:36`) and then removes the toggle: it replaces
the model with a `DefaultButtonModel` (`:52`), and clears the selected state after each `configureButton`
(`:72`), because the `ModeAction` of the current mode is checked. `FlatLaf.properties:51-52` sets
`ToggleButton.toolbar.hoverBackground`, and sets no `Button.toolbar.hoverBackground`.

- **A. It extends `JButton`**, with `Toolbar.initButton` in its constructor, and no model swap.
  - Pro: the type says what the button is.
  - Con: its hover background becomes the one of `Button.toolbar`, which differs from the one of the toggle
    buttons beside it (`FlatLaf.properties:51-52`). The user sees a different hover color on this one button.
- **B. It extends `JToggleButton` directly**, keeps the model swap, and shows the action with `showFaceOn` and
  `ToolTip.describe` in place of `configureButton`, so that it never receives the check mark and `:72` goes.
  - Pro: the look does not change.
  - Con: a `JToggleButton` whose model cannot toggle (`:47-52`) stays.

Leaning to B, because A changes the look for no gain that the user sees. Both remove the no-argument constructor
of `ToolbarToggleButton` from this class (C7).

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. `MenuWillOpenNotification` is dead — delete it

`ide_find_references` on `songscribe.message.notification.MenuWillOpenNotification`: one construction,
`BasePopupButton.java:116`, its import, and prose. No handler takes it. No catch-all handler exists:
`ide_search_text`, regex `\((final )?(Message|Object|Notification) \w+\) \{`, code only, `src/main/java/**`, finds
no `@Handler` method. Delete the class, the post, and the name in `guides/conventions/messages.md:7`.

### C2. `PopupMenuButton.addSeparator` and `addItem` are dead — delete them

`ide_find_references` on each: no usage (`PopupMenuButton.java:84`, `:88`).

### C3. The items that `PopupMenuButton` builds for the tuplet button are never shown — delete `ItemStyle`

`TupletPopupButton.popupMenuWillBecomeVisible` (`TupletPopupButton.java:60-61`) calls `TupletMenuItems.rebuild`,
which starts with `popup.removeAll()` (`ui/menu/TupletMenuItems.java`), before every opening. `ItemStyle.RADIO` has
one user, `TupletPopupButton.java:50`, and `ItemStyle.AUTO` only the delegating constructor
(`ide_find_references` on `PopupMenuButton.ItemStyle`). Delete `ItemStyle`, the four-parameter constructor and the
`RADIO` branch of `makeItem`. The tuplet button passes no actions to be made into items.

### C4. The check box branch of `PopupMenuButton.makeItem` is unreachable — delete it

`PopupMenuButton.java:77-79` makes a `JCheckBoxMenuItem` for a `UIAction.Selectable`. After C3 the only list
is `Actions.staffAnnotationActions` (`ui/action/Actions.java:215-220`): `TempoChangeAction`, `BeatChangeAction`
and `AnnotationAction` extend `MarkDialogOpenAction`, and `KeyChangeAction` extends `UIAction`. None is a
`SelectableUIAction`. The builder confirms with `jet_brains_type_hierarchy` on `UIAction.Selectable` that
`MarkDialogOpenAction` is not among its implementers, and otherwise leaves the branch and says so.

### C5. `ModeCycleButton` sets a name that is replaced at once — delete it and the constant

`ModeCycleButton.java:45` sets `ComponentNames.MODE_CYCLE_BUTTON`. Line 54 calls `updateButton` →
`configureButton` → `showFaceOn`, which sets the name to the action command (`ui/action/UIAction.java:406`).
`src/test/java/songscribe/e2e/ScoreDriver.java:296-299` finds the button by that command. `ide_find_references` on
`ComponentNames.MODE_CYCLE_BUTTON`, `src/**`: only line 45.

### C6. `ZoomStatusBarPanel.ZoomButton` is no type — delete it

`ZoomStatusBarPanel.java:128-133` subclasses `ToolbarButton` only to call its protected two-parameter
constructor (`ToolbarButton.java:36`), which the same package can call. `ZoomStatusBarPanel.java:74` and `:83`
call `new ToolbarButton(action, BUTTON_DIMENSION)`, the constructor becomes package-private, and `ToolbarButton`
becomes final.

### C7. `ToolbarToggleButton` is two concepts — every one has a `UIAction`

It is a toggle button bound to a `UIAction` (`ToolbarToggleButton.java:31`), and a base with no action
(`:36`) for `BasePopupButton` and `ModeCycleButton`, the only callers of that constructor
(`jet_brains_type_hierarchy`, sub). The two overrides (`:40-49`) mean nothing for the second. Structure:
`BasePopupButton extends JToggleButton` and calls `Toolbar.initButton` itself; `ModeCycleButton` by D6; the
no-argument constructor is deleted, and `ToolbarToggleButton` is final. Ruled out: keeping the base
constructor — a subclass then inherits `configurePropertiesFromAction` and `actionPropertyChanged`, which cast to
`UIAction`, for a button that is documented to have no action.

### C8. The buttons do not implement their own listener interfaces

**Decision:** private listeners in `BasePopupButton`, and one protected hook that runs before the menu opens, empty in the base, which `TupletPopupButton` overrides. `StickyToggleButton` has no part in this, because D1 dissolves it.

`BasePopupButton implements ActionListener, PopupMenuListener` (`BasePopupButton.java:40-42`), and
`StickyToggleButton implements ActionListener` where D1 keeps it (`StickyToggleButton.java:34-36`). That makes
`actionPerformed`, `popupMenuWillBecomeVisible`, `popupMenuCanceled` and `popupMenuWillBecomeInvisible` public
members of the button, which any holder can call. Structure: private listeners. `BasePopupButton` gets one
protected hook that runs before the menu opens, empty in the base after C1, and `TupletPopupButton` overrides
that in place of `popupMenuWillBecomeVisible` (`TupletPopupButton.java:59-63`). Ruled out: the interfaces stay —
`TupletPopupButton` then overrides a Swing listener method of its superclass and must remember to call `super`.

### C9. Defect: the barline button shows unpressed while its panel is open over a chosen barline

**Decision:** as written. The closing passes *open* false explicitly, because `popupMenuWillBecomeInvisible` runs while `isVisible()` is still true. The base constructor does not call the overridable query of the resting state.

`PopupToolbarButton` gives the selected state a second meaning, "one of the actions is checked"
(`PopupToolbarButton.java:96-105`). When it is selected for that reason, a click flips the `JToggleButton` to
unselected and opens the panel (`BasePopupButton.java:105-111`: `popupDidClose` runs only when the popup is not
visible), so the button is unpressed while open, against the Javadoc of `BasePopupButton` (`:36-39`). Fix: one
derivation of the selected state in `BasePopupButton`, *open, or the resting state*, where the resting state is
false in the base and "an action is checked" in the barline button. It runs after each click, at each closing
with *open* false, and at each property change of an action. It replaces the hook `popupDidClose` and the
override at `PopupToolbarButton.java:102-105`.

### C10. One type for the background of the toolbar surfaces

`toolbar/MainToolbarPanel.java:71-75`, `StatusBar.java:92-99` and the title panel at `MainFrame.java:1149-1153`
each override `updateUI` to set `FlatLafKey.TOOLBAR_BACKGROUND` (`ide_search_text` for `TOOLBAR_BACKGROUND`:
these three). `FlatLaf.properties:66-67` states the rule as one. Structure: a `JPanel` subclass in `ui/component`
that holds the override, and the three extend it. Ruled out: three overrides — a fourth surface, or a change of
the rule, has three places to keep in step.

### C11. What stays

**Decision:** as written, except that the process listener of `TupletPopupButton` goes with D2: two process listeners stay, in `StatusBar` and `ModeCycleButton`.

- **`ToolbarButton` and `ToolbarToggleButton` stay two classes with the same two overrides**
  (`ToolbarButton.java:41-50`, `ToolbarToggleButton.java:40-49`). `JButton` and `JToggleButton` share no base
  that can hold them, and each body is one call into `UIAction`, which owns the logic
  (`ui/action/UIAction.java:390`, `:418`).
- **No common type for a button with an `AttachedPopup`.** `BasePopupButton` (`:44`), the percent button of
  `ZoomStatusBarPanel` (`:51-52`) and `ChevronMenuButton` are a toggle button, a text button and an icon
  button. What they share is `AttachedPopup`, which each holds.
- **`StatusBar` and `ZoomStatusBarPanel` stay two types**: the first names the preview element, the second
  holds the zoom controls, and neither reads the other's state (`StatusBar.java:87`).
- **The three process listeners stay** (`StatusBar.java:89`, `ModeCycleButton.java:62`, and
  `TupletPopupButton.java:56` where D2 keeps it). Each is a component that `MainFrame` builds once
  (`MainFrame.java:630`) and holds for the process, so each listener has an owner.
- **`TupletMenuItems` stays a class of static methods**, by the claimed finding of the record.
- **`ToolbarButton` gets no hierarchy for "playback" or "zoom" buttons**: what varies between them is the
  action and the size, which are constructor arguments.
