# Findings — pass 24j, step 2: class design of `Actions`

Paths are under `src/main/java/songscribe/ui/` unless they start with `src/` or `guides/`. This document covers
step 2 only: item 1 of *Confirmations* dissolves the type `Actions.ResetHandler`, so step 3 reads the tree that
this step leaves.

## Decisions

### 1. How `Actions` stops being readable before it is filled

**Decision:** Structure O, with three corrections that replace what O states otherwise.

1. `CycleModeAction` never reads `getMainFrame().getActions()`. `createAction(mainFrame, selectModeAction,
   editModeAction)` takes the two `ModeAction`s, which `Actions` builds just before it. `CycleModeAction` holds the
   one lookup from `Mode` to `ModeAction` as a public method. `getCurrentAction()` and `performAction` use it, and
   `ModeCycleButton` calls it on `actions.cycleModeAction`. `Actions.modeAction` is deleted.
2. `component/score/LineComponent.java:668` calls `getScoreView().getController().setMode(Mode.SELECT)`, not the
   action: `UIAction.perform` runs also while disabled, and `ModeAction.performAction` is that one call. The readers
   of `MainFrame.getInstance().getActions()` in production are then `LineComponent.java:566` and
   `TitleComponent.java:57`, both for `songSettingsAction.openAt`. The paragraph at
   `component/score/TitleComponent.java:52-54` is deleted.
3. A reader whose every read of `Actions` is one field takes that value, not the `Actions`: for example
   `new DurationToolbar(actions.durationActionGroup)`, and likewise `DurationMenu`, `DotMenu`, `AccidentalMenu`,
   `TupletMenuItems`, `BarlineToolbar` and `BarlinePopupButton` where that holds. A reader of several fields, or of a
   lookup method, takes the `Actions`.

The reflector part of O stands. The reflector must exist before `Actions`, because `edit/EditModeManager.java:58`
hands it to `GraceEntry` inside the `ScoreView` constructor (`component/ScoreView.java:215`). So it starts with an
empty list, and the constructor of `Actions` hands it the list as its last statement.

The defect: about 70 `public static` non-final fields (`action/Actions.java:67-164`) are null until
`Actions.initialize(MainFrame)` (`:175`) runs, under four suppressions (`:59-64`). `MainFrame` calls it at
`component/MainFrame.java:236`, after it builds the `ScoreView` at `:232`, because an action reads the score view in
its constructor (`action/ModeAction.java:64`, `getScoreView().getMode()`; `action/ZoomAction.java:85`,
`getScoreView().zoomPercent()`). `component/toolbar/DurationToolbar.java:31-33` reads
`Actions.DURATION_ACTION_GROUP` in a static initializer, under
`@SuppressWarnings("NonFinalStaticVariableUsedInClassInitialization")`, so that toolbar is correct only when its
class loads after `initialize`.

Both structures assume item 1 of *Confirmations*, which takes the handler of the document load out of `Actions`.

**Structure O — `Actions` is an object that `MainFrame` builds and hands on.**

- `Actions` has a public constructor `Actions(MainFrame)`. Every field is `public final`, is assigned in the
  constructor, and takes a lower camel case name (`undoAction`, `durationActionGroup`). `initialize`, the four
  suppressions and the comment at `:55-58` are deleted. `modeAction`, `zoomStopAction`, `tupletAction` and
  `getAppMenuActions` become instance methods.
- `MainFrame` holds `private final Actions actions`, assigned at `:236` in place of `Actions.initialize(this)`, and
  has `public Actions getActions()`. Its own reads (`:565`, `:569`, `:662`, `:709`, `:790`) use the field.
- Each reader that `MainFrame` builds after `:236` takes the `Actions` as a constructor parameter, and passes it to
  the readers that it builds: `MainToolbarPanel` (`component/MainFrame.java:620`) and through it `DurationToolbar`,
  `DotRestToolbar`, `AccidentalToolbar`, `ArticulationToolbar`, `ModifyNoteToolbar`, `BarlineToolbar`,
  `ModeCycleButton`, `StaffAnnotationPopupButton`, `BarlinePopupButton` and `TupletPopupButton`; `StatusBar` (`:663`)
  and through it `ZoomStatusBarPanel`; `MenuController`, which reads `mainFrame.getActions()` in its constructor, and
  through it `NotationMenu`, `DurationMenu`, `DotMenu`, `AccidentalMenu`, `ArticulationMenu`, `BarlineMenu`,
  `RepeatsMenu`, `TupletMenuItems` and `MacNativeMenuController`. `DurationToolbar.ACTIONS` and its suppression are
  deleted.
- `CycleModeAction` (`action/CycleModeAction.java:47`, `:52`) reads `getMainFrame().getActions().modeAction(...)`. It
  reads it only when it is performed or asked for its current action, which is after the constructor of `Actions`
  returns.
- The three readers inside the score view run on a gesture of the user, and read
  `MainFrame.getInstance().getActions()`: `component/score/LineComponent.java:566` and `:668`, and
  `component/score/TitleComponent.java:57`. `LineComponent.java:568` already calls `MainFrame.getInstance()` in the
  same `switch`.
- `ActionReflector` loses its `Supplier` parameter (`action/ActionReflector.java:61`, built at
  `component/ScoreView.java:180`). It holds a list that starts empty, and has one method that takes the list of
  actions. The constructor of `Actions` calls that method on `mainFrame.getScoreView().getActionReflector()` as its
  last statement, with the list that `allActions()` answers today. `Actions.allActions()` is deleted, because
  `ide_find_references` on `Actions` in production files answers `ScoreView.java:180` as its one reader.
- The e2e drivers and tests read `MainFrame.getInstance().getActions()` where they read `Actions.X` today.
  `ide_find_references` on `Actions` in test files answers 260 uses, all under `src/test/java/songscribe/e2e/`.

*Pro.* No instance exists before every field is assigned, so no reader can compile against an unfilled field. The
four suppressions and the suppression in `DurationToolbar` go. `Actions` has a constructor, which is what the entry
of pass 28e in `plans/design-pass-register/carry-forward.md` needs from this row.

*Con.* The three readers inside the score view cannot take the object through a constructor, because `ScoreView` is
built before the `Actions` exists (`component/MainFrame.java:232-236`). They go through `MainFrame.getInstance()`,
which answers null while the constructor of `MainFrame` runs: `InstanceHolder.instance`
(`component/MainFrame.java:464-471`) is assigned when `new MainFrame()` returns. A read of
`MainFrame.getInstance().getActions()` at that time fails with a `NullPointerException`. For the same reason the
reflector cannot get its list through that route: `scoreView.announceDocument()` runs inside the constructor of
`MainFrame` (`:657`) and leads to `ActionReflector.triggerReflection`. That is why this structure hands the list to
the reflector instead.

**Structure S — `Actions` stays a static facade over a private instance**, in the form that
`guides/conventions/singletons.md` gives and `edit/EditModeManager.java:36-50` has.

- `private static @Nullable Actions INSTANCE = null`. `initialize(MainFrame)` assigns `new Actions(mainFrame)`. A
  private `instance()` throws `RuntimeError.exit` when it is null.
- Each field is a `private final` instance field, with a public static accessor (`Actions.undoAction()`). The four
  suppressions go.
- Every reader keeps its static route, and changes from a field read to a method call. `ActionReflector` keeps its
  `Supplier`, and `allActions()` answers an empty list while `INSTANCE` is null.

*Pro.* No reader needs a new parameter, and no reader goes through `MainFrame.getInstance()`. A read before
`initialize` stops the app with a message, where it gives null today.

*Con.* A read before `initialize` still compiles, and fails only when it runs. `~/.claude/guides/design.md` names
this under *Constructible before usable*: a `requireXxx()` accessor does not fix the defect.
`DurationToolbar.java:31-33` shows the case: its static initializer keeps its suppression, and stops the app when
the class loads before `initialize`. `allActions()` needs a branch for a null `INSTANCE`, because
`component/ScoreView.java:180` hands it to the reflector before `initialize` runs.

I lean to O, because the con of S is the defect that the pass claimed, and the con of O is a route through a holder
that row 25z judges.

### 2. Which single commands `Actions` builds

**Decision:** `Actions` builds every command that the main window has on every platform. New, Open, Close
(`QuitAction.createCloseWindowAction`), Save, Save As and Revert To Saved become fields of `Actions`, registered and
evaluated with the rest. The Quit command stays a local of `MenuController.initFileMenu`, because only the non-macOS
layout of that menu has it. `MenuController.evaluated` is deleted, and the Quit line calls `updateEnabledState()`
itself.

`menu/MenuController.java:119-150` (`initFileMenu`) builds seven actions itself and evaluates each with its private
helper `evaluated` (`:114-117`): `NewAction`, `OpenAction`, the Close command, `SaveAction`, `SaveAsAction`,
`RevertToSavedAction`, and outside macOS the Quit command. The advisor of pass 24f decided that the File menu builds
the Quit command, because the menu is its only reader. `Actions` builds every other single action, also where the
one production reader is a menu: `ide_find_references` on `Actions` in production files answers
`MenuController.java:141` as the one reader of `PRINT_ACTION`, and `:288-297` as the one reader of `UNDO_ACTION`,
`REDO_ACTION`, `CUT_ACTION`, `COPY_ACTION`, `PASTE_ACTION`, `DELETE_ACTION`, `SELECT_ALL_ELEMENTS_ACTION` and
`DESELECT_ACTION`.

**Structure A — as today.** `MenuController` builds the seven. `Actions` builds the rest.

*Pro.* The decision of pass 24f on the Quit command stands as it is.

*Con.* No rule says where a single command is built. Print and Save are both in the File menu and both have the menu
as their one production reader, and one is a field of `Actions` and the other a local of `initFileMenu`.

**Structure B — `Actions` builds every command that is built once.** `New`, `Open`, `Save`, `SaveAs` and
`RevertToSaved` become fields of `Actions`, and so do the Close command and, outside macOS, the Quit command.
`MenuController.evaluated` is deleted.

*Pro.* One rule: a command that is built once is a field of `Actions`, and a menu only shows it.

*Con.* It reverses the decision of pass 24f on the Quit command. The Quit field is nullable or absent on macOS,
where `MenuController.java:143-146` builds none, so `Actions` gets a field that depends on the platform.

**Structure C — `Actions` builds only what has a reader other than one menu.** Print, the eight commands of the
Edit menu above, and each other field with one menu as its reader become locals of the menu that shows them.

*Pro.* One rule, and it is the rule of the decision of pass 24f.

*Con.* The e2e tests name these commands through `Actions`: `ide_find_references` on `Actions` in test files answers
9 uses of `COPY_ACTION`, 8 of `DELETE_ACTION`, 6 of `PASTE_ACTION`, 5 of `UNDO_ACTION` and 2 of `PRINT_ACTION`. A
local of a menu gives them no handle, and an accessor on the menu for them is surface that only tests read.

I lean to A, because B and C each break something that works, and the con of A breaks nothing.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. The score view resets its own mode and entry choices when it announces a document

**Structure.** `ScoreView.announceDocument` (`component/ScoreView.java:649-652`) does, between `selectionChanged()`
and the post of `DocumentDidLoadNotification`: when the mode is not `Mode.EDIT`, `controller.setMode(Mode.EDIT)`;
then `EditModeManager.getEntryState().reset()`. `Actions.ResetHandler` (`action/Actions.java:366-377`),
`Actions.resetToDefaults` (`:354-357`), the `new ResetHandler()` at `:178` and the comment at `:176-177` are
deleted. `Actions` then subscribes to nothing and reads nothing of `EditModeManager`.

**Evidence.**

- `Actions` is two concepts: the commands of the main window, and the rule that a loaded document starts in edit
  mode with the default entry choices. `ScoreView` owns the mode (`component/ScoreViewController.java`, `setMode`)
  and is the one sender of the notification: `ide_find_references` on `DocumentDidLoadNotification` in production
  files answers one `new`, at `component/ScoreView.java:651`.
- `resetToDefaults` reaches `setMode` through `MODE_ACTION_GROUP.checkAndPerformIfUnchecked(EDIT_MODE_ACTION,
  EDIT_MODE_ACTION)`, which performs the action only when it is not checked (`action/ActionGroup.java:35-42`). A
  `ModeAction` is checked exactly when the score view is in its mode (`action/ModeAction.java:64`, `:72-75`), and
  its `performAction` is `getScoreViewController().setMode(mode)` (`:67-70`).
- The same query answers five handlers of the notification beside `ResetHandler`:
  `action/UndoRedoAction.java:61`, `component/ReportPanel.java:191`, `component/MainFrame.java:910`,
  `component/TupletPopupButton.java:75` and `edit/LastInsertion.java:96`. None names a priority, and
  `ResetHandler` names `HandlerPriority.HIGH` (`action/Actions.java:373`), so the reset runs before each of them
  today, as it does in this structure.
- The route through the action adds two things that this structure drops, and neither has an effect here.
  `UIAction.actionPerformed` (`action/UIAction.java:488-500`) does nothing while the user
  drags notes, and it sets the name of the undo step for the time of the call. A change of mode records no edit.

**Ruled out: a handler of the notification in `EditModeManager`.** It keeps `HandlerPriority.HIGH`, which
`guides/conventions/messages.md` (*Priority*) allows only where the order between handlers matters, for a reaction
of the sender itself. `EditModeManager` (`edit/EditModeManager.java:52-61`) holds no score view and does not own
the mode.

**Ruled out: the handler stays in `Actions`.** `Actions` then keeps the process listener at
`action/Actions.java:370` and its read of `EditModeManager` at `:356` for a rule that is not about a command.

### 2. `ActionGroup.checkAndPerformIfUnchecked` is dead after item 1

**Structure.** The method (`action/ActionGroup.java:32-42`) is deleted, with
`ActionGroupTest.testCheckAndPerformIfUncheckedPerformsAMemberOnlyWhenItWasNotChecked`
(`src/test/java/songscribe/ui/action/ActionGroupTest.java:96`).

**Evidence.** `ide_find_references` on `ActionGroup#checkAndPerformIfUnchecked` answers two uses:
`action/Actions.java:355`, which item 1 deletes, and that test.

### 3. `MODE_ACTION_GROUP` is deleted

**Structure.** The field (`action/Actions.java:70`) and the `new ActionGroup<>(SELECT_MODE_ACTION,
EDIT_MODE_ACTION)` at `:183` are deleted.

**Evidence.** `ide_find_references` on `Actions#MODE_ACTION_GROUP`, with `Actions.java` excluded, answers no use.
Its one use in the file is `:355`, which item 1 deletes.

**Ruled out: the group stays, to keep one mode action checked at a time.** Each `ModeAction` sets its own check mark
from `ModeDidChangeNotification` (`action/ModeAction.java:72-75`), and nothing else writes it. No button and no menu
item has a `ModeAction` as its action: `ide_find_references` on `Actions` in production files answers
`component/score/LineComponent.java:668` (`perform`), `component/ModeCycleButton.java:48-61` (which shows the action
on its face with `configureButton`, listens to its enabled state, and performs `CYCLE_MODE_ACTION`) and
`action/CycleModeAction.java:47` and `:52` as the readers of the two actions, and `ide_find_references` on
`Actions#EDIT_MODE_ACTION` in production files, with `Actions.java` excluded, answers none.

### 4. Ten fields that nothing reads become locals

**Structure.** These fields are deleted, and `initialize` holds each action in a local for the group that takes it:
`THIRTY_SECOND_NOTE_ACTION`, `SIXTEENTH_NOTE_ACTION` and `WHOLE_NOTE_ACTION` (`action/Actions.java:73`, `:74`,
`:78`), `DOUBLE_SHARP_ACTION` (`:92`), and `DYNAMIC_PP_ACTION`, `DYNAMIC_P_ACTION`, `DYNAMIC_MP_ACTION`,
`DYNAMIC_MF_ACTION`, `DYNAMIC_F_ACTION` and `DYNAMIC_FF_ACTION` (`:124-129`).

**Evidence.** For each of the ten, `ide_find_references` on the field in all project files, with `Actions.java`
excluded, answers no use. Each action stays reachable through `DURATION_ACTION_GROUP`, `ACCIDENTAL_ACTION_GROUP` or
`DYNAMIC_MARKING_ACTION_GROUP`, which `menu/DurationMenu.java:33`, `component/toolbar/DurationToolbar.java:33`,
`menu/AccidentalMenu.java:32` and `menu/NotationMenu.java` (static import at `:33`) read.

### 5. What stays: `Actions` is one flat type, with no type for a family of actions

**Decision:** as the structure below states, because nothing varies and each family already is one value. A holder
for each family adds a type with no invariant and no reader that takes it as a unit. Correction 3 of decision 1
gives each leaf reader its one value.

**Structure.** `Actions` keeps one field for each command and one for each group or list. No holder such as
`DurationActions` or `EditActions` is added, and `Actions` implements no interface.

**Evidence.** A reader that takes a family as a unit already has it as one value: `DURATION_ACTION_GROUP`,
`DOT_ACTION_GROUP`, `ACCIDENTAL_ACTION_GROUP`, `DYNAMIC_MARKING_ACTION_GROUP`, `REPEAT_ACTIONS`, `BARLINE_ACTIONS`,
`TUPLET_ACTIONS` and `STAFF_ANNOTATION_ACTIONS`. Nothing varies: there is one main window and one set of commands.

**Ruled out: a holder for each family.** It adds a type with no invariant and no reader that takes it as a unit.

## Questions for the user

### 1. Does the accidental toolbar get a double sharp button?

**Decision:** no, by the user. The toolbar keeps its four buttons. `AccidentalToolbar` keeps its four single
reads, and the double sharp action stays a local of `Actions` (item 4 of *Confirmations*).

**The circumstance.** The toolbar above the score has a group of accidental buttons. The Accidental menu has five
entries: double flat, flat, natural, sharp and double sharp.

**What the app does now.** The toolbar shows four buttons: double flat, flat, natural and sharp
(`component/toolbar/AccidentalToolbar.java:29-32`). It has no double sharp button, so the user reaches the double
sharp only through the menu or its shortcut. The toolbar never had one: before the commit `1723cc4b0` it showed
double flat, flat, natural-flat and natural. No line of `plans/design-pass-register/settled-promises.md`,
`plans/design-pass-register/carry-forward.md` or `guides/` mentions it.

**With "yes".** The toolbar shows five buttons, in the order of the menu, and the double sharp button lights up
with the other four. The structure: `AccidentalToolbar` adds a button for each action of the accidental group, as
`AccidentalMenu` does (`menu/AccidentalMenu.java:32`), and reads no single accidental field.

**With "no".** The toolbar stays as it is, with four buttons. The structure: `AccidentalToolbar` keeps its four
single reads, and the double sharp action stays a local of `Actions` (item 4 of *Confirmations*).
