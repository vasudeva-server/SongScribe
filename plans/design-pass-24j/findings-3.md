# Findings — pass 24j, step 3: unrepresentable states and placement of `Actions`

Paths are under `src/main/java/songscribe/ui/` unless they start with `src/`.

**Yield.** Guards retired, `@Nullable` among them: 2 (confirmations 3 and 4). Types introduced to carry an invariant: 1
(confirmation 5).

## Decisions

### 1. Where the final double barline sits among the barline commands

**Decision:** Structure B. `barlineActions` is a `List<BarTypeAction>` built with `List.of(double, single)`. `finalDoubleBarlineAction` stays its own field, registered as it is now. `BarlineMenu` adds each of `actions.barlineActions`, then `addSeparator()`, then `actions.finalDoubleBarlineAction`, with no identity test. `BarlinePopupButton` takes the `Actions` and builds the joined list (the barline actions, then the final action) before its `super(...)` call. `component/toolbar/BarlineToolbar.java` passes `actions`. The comment at `action/Actions.java:76-77` is deleted.

`menu/BarlineMenu.java:37-39` puts its separator before the entry that is `==` to `actions.finalDoubleBarlineAction`.
That is right only while this entry is last in `barlineActions`, an order that `action/Actions.java:204-208` chooses and
no type states. Under both structures the field is a `List` (confirmation 1).

**Structure A — one list.** `barlineActions` is a `List<StickyUIAction>` with the final double barline last.
`BarlineMenu` keeps its identity test.

*Pro.* The order of the barline entries is stated once, and `component/BarlinePopupButton.java` and `BarlineMenu` show
that one list.

*Con.* A change of the order in `Actions` that puts another entry after the final double barline puts that entry below
the separator of the menu, and it compiles.

**Structure B — the list holds only the drawable barlines.** `barlineActions` is a `List<BarTypeAction>` with the double
and the single barline. `BarlineMenu` adds them, then a separator, then `finalDoubleBarlineAction`. The identity test and
the comment at `action/Actions.java:76-77` are deleted. `BarlinePopupButton` takes the `Actions`, or the list and the
final action, and joins them.

*Pro.* The separator cannot move, and the list has the one element type that `repeatActions` has.

*Con.* The menu and the popup each state that the final double barline comes after the drawable ones, so a change of that
order is made in both.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. The two public arrays become unmodifiable lists

**Decision:** As written, with `barlineActions` a `List<BarTypeAction>`, and `PopupToolbarButton` taking a `List<? extends SelectableUIAction>`.

**Structure.** `repeatActions` is a `List<BarTypeAction>` and `barlineActions` a `List` (element type by decision 1),
each built with `List.of`. `RepeatsMenu` takes the list. `BarlinePopupButton` and `PopupToolbarButton` take a `List`
in place of an array and varargs, and `PopupToolbarButton` copies it with `List.copyOf`.

**Evidence.** `action/Actions.java:73-74` declares public arrays, which any reader can write into. `tupletActions` and
`staffAnnotationActions` are already unmodifiable. `BarlinePopupButton` is the one subclass or caller of
`PopupToolbarButton` (regex search of `src` for `PopupToolbarButton`).

### 2. The factory of Zoom In binds its second keystroke

**Structure.** `ZoomAction.createZoomInAction` calls `bindKeystroke` for Cmd+Shift+= on the action that it built, with
the comment of `action/Actions.java:291-292`. `Actions` loses that call and its `KeyStroke` imports.

**Evidence.** `action/Actions.java:293-294` sets a keystroke of one command, away from the first one
(`action/ZoomAction.java:61`). `action/DeleteAction.java:59` binds its own extra keystroke. A list of accelerators in
`ActionPresentation` is ruled out: an action has one `ACCELERATOR_KEY` (`action/UIAction.java:328`), so the type would
hold entries that are of two kinds, shown and only bound.

### 3. `tupletAction` is total without a guard

**Structure.** `tupletAction(grade)` returns `tupletActions.get(grade.ordinal())`.

**Evidence.** `action/Actions.java:219-221` builds the list from `TupletGrade.values()` in order, so `orElseThrow()` at
`:324` cannot be reached. An `EnumMap` field is ruled out: its `get` is `@Nullable`, so the guard stays as a
`requireNonNull`.

### 4. Every zoom stop has a command, and its menu item performs it

**Decision:** `ZoomStopAction.createAction(MainFrame, ZoomStop)` is the one factory, and `createActions` is deleted, with the `forEach(this::register)` at `action/Actions.java:284`. `Actions` builds `zoomStopActions = Arrays.stream(ZoomStop.values()).map(stop -> register(ZoomStopAction.createAction(mainFrame, stop))).toList()`, and `zoomStopAction(stop)` returns `zoomStopActions.get(stop.ordinal())`, not `@Nullable`; its Javadoc at `Actions.java:312` is deleted. `ZoomStopAction.getZoomStop()` is deleted: its one reader is the filter at `Actions.java:315`. The virtual keys are a private `Map<ZoomStop, Integer>` in `ZoomStopAction`, a stop that is not in it gets no accelerator, and `ZoomStopShortcut` is deleted. In `ZoomStatusBarPanel`, the listener calls `stopAction.perform(item)`, and `setAccelerator` has no null test.

**Structure.** `ZoomStopAction.createActions` builds one action for each `ZoomStop`, in the order of
`ZoomStop.values()`. The virtual keys are a `Map<ZoomStop, Integer>`, and a stop that is not in it gets no accelerator.
The record `ZoomStopShortcut` is deleted. `Actions.zoomStopAction(stop)` returns `zoomStopActions.get(stop.ordinal())`,
not `@Nullable`. In `component/ZoomStatusBarPanel.java:98-106`, the listener of the item calls
`stopAction.perform(item)` in place of `scoreView.zoomTo`, and the accelerator is set with no test for null.

**Evidence.** `ZoomStatusBarPanel.java:98` and `action/ZoomStopAction.java:72` are the same
`zoomTo(stop.getPercent())`. `UIAction.perform` runs also while the action is disabled (`action/UIAction.java:460-468`),
so a menu item does what it does today. It adds only the test for a drag of notes (`:491`), and no menu item is chosen
during a drag. The new actions have no `Reflectable` or `AppMenuAction` type, so the reflector and the native menu do
not see them. Keeping the partial lookup is ruled out: the menu then keeps its own copy of what the command does.

### 5. A type builds and holds the two mode commands

**Decision:** As written, with this stipulation: the private constructor of `ModeActions` takes the `MainFrame` and assigns each field from its own factory (`ModeAction.createSelectModeAction`, `createEditModeAction`), never from two `ModeAction` parameters. `CycleModeAction` holds one `ModeActions` field, its `modeAction(Mode)` is deleted, and `performAction` and `getCurrentAction()` call `modeActions.of(...)`. The reads to change in `component/ModeCycleButton.java` are at `:40` and `:63`.

**Structure.** A new final class `ModeActions` in `action/`, with a private constructor, a static
`create(MainFrame)` that builds both `ModeAction`s, and `ModeAction of(Mode)`, which is the switch of
`action/CycleModeAction.java:56-61`. `Actions` has `public final ModeActions modeActions` in place of
`selectModeAction` and `editModeAction`, and registers `of(SELECT)` and `of(EDIT)`.
`CycleModeAction.createAction(mainFrame, modeActions)` takes it. `component/ModeCycleButton.java:40` and `:63` call
`actions.modeActions.of(...)`, and `CycleModeAction.getCurrentAction()` stays.

**Evidence.** `action/CycleModeAction.java:36-40` takes two adjacent `ModeAction`s. Swapped at
`action/Actions.java:159` they compile, and the M key then performs the mode that the score view is already in. A record
that the caller builds from two `ModeAction`s is ruled out, because its constructor takes the same transposable pair.

### 6. `register` evaluates each action

**Structure.** `register` calls `action.updateEnabledState()`. The loop and its comment at
`action/Actions.java:301-302` are deleted.

**Evidence.** The comment says that an action evaluated in `register` could read one that does not exist yet. No class
in `action/` calls `MainFrame.getActions()` (regex search of `src/main/java` for `getActions()`), and
`CycleModeAction`, which holds two other actions, has no rule of its own that reads them. The loop is ruled out: its one
reason is that claim.

### 7. What stays: the builder of an action evaluates it

**Structure.** `menu/MenuController.java:136` and `:159` and `playback/PlaybackController.java:141-144` keep their
calls of `updateEnabledState`, and the precondition stays in the Javadoc of the `UIAction` constructor.

**Evidence.** Those commands are not in `Actions`. The constructor cannot evaluate, because the rule of a subclass then
runs before its fields are set (`action/UIAction.java:309-313`). A call in each factory method is ruled out: the
precondition is then copied into every factory, and a factory without it still compiles.

### 8. What stays: the filter of the application menu commands

**Structure.** `appMenuActions` stays filtered from the registered actions by `instanceof`
(`action/Actions.java:296-299`).

**Evidence.** A `List.of(preferencesAction, aboutAction)` is ruled out: a new `AppMenuAction` that is not added to it
compiles, and its native menu item stays on while a dialog is open
(`platform/mac/MacNativeMenuController.java:56-75`).

### 9. What stays: the list of the reflector is empty until `Actions` hands it over

**Structure.** `ActionReflector.actions` starts as `List.of()`, and `setActions` stays.

**Evidence.** The reflector is built in the constructor of `ScoreView` (`component/ScoreView.java:178`), before
`Actions` exists. Decision 1 of step 2 settled this.

### 10. What stays: the guards and the `@Nullable` of `ActionReflector` and `ActionGroup`

**Structure.** No change.

**Evidence.**

- `ActionReflector.lastReflectedElementRange` is `@Nullable` (`action/ActionReflector.java:53-54`): no run of elements
  was described last. It is honestly partial.
- `songDidChange` tests `elementRange != null` (`:90`): the query answers null when no run is selected.
- `case null` (`:121`): the selection can be nothing.
- `!run.equals(lastReflectedElementRange)` (`:109`) is not a refusal of a value. It skips work.
- The two tests in `ActionGroup.propertyChange` (`action/ActionGroup.java:35`, `:40`) filter the events that the class
  listens to.
- `ActionGroup` keeps the precondition that at most one action is checked when it is built. Its one production caller is
  `Actions`, which builds the actions that it groups just before (`action/Actions.java:169-239`). A type cannot state it,
  and a constructor that clears the check marks would change a state that the caller set.
