# Design Pass 24a — Step 2: Class Design

Paths with no directory are under `src/main/java/songscribe/ui/action/`. Line numbers are 1-based.

## Decisions

### D1. A supertype for the notifications that make an action update its enabled state

**Decision:** Structure A, with all eleven types and no filter for the dialog notification.

- One abstract sealed class in `message/notification` between `Message` and the eleven types, named for the
  domain fact (state that the availability of commands depends on changed), not for `UIAction`. All eleven
  extend it, `DialogVisibilityDidChangeNotification` and the abstract sealed `LintInputsDidChangeNotification`
  included.
- `UIAction` has one handler of the supertype, at `HandlerPriority.MEDIUM`, whose body is
  `updateEnabledState()`. The eleven handlers and the `OPENS_DIALOG` test of `dialogVisibilityDidChange` go,
  with no `instanceof` test in their place. `enableFromDialogVisibility` stays.
- `PlayStopAction`, `CycleModeAction` and `TrillAction` each keep a handler of their own notification type that
  holds only their own reaction (the label; `currentAction`; `refreshSelectedState`), with no enabled-state
  update, no call to `super` and no priority.
- `ScoreFocusedEditAction.musicSelectionDidChange` is deleted. Its `clipboardDidChange` stays.
- `TupletAction.musicSelectionDidChange` stays as it is, at `HIGH`, with its own `updateEnabledState()` and
  `refreshSelectedState()`.

`UIAction` has eleven handlers, one for each notification type, and each body is `updateEnabledState()`:
`modeDidChange` (`UIAction.java:568`), `musicSelectionDidChange` (`:580`), `restModeDidChange` (`:626`),
`playbackStateDidChange` (`:643`), `dialogVisibilityDidChange` (`:667`), `graceEntryDidChange` (`:678`),
`insertionPointModeDidChange` (`:687`), `textEditingDidChange` (`:696`), `barWasSelected` (`:707`),
`durationWasSelected` (`:757`) and `lintInputsDidChange` (`:781`). Each of the eleven notification types
extends `Message` directly (`jet_brains_type_hierarchy`, `super`, on `GraceEntryDidChangeNotification` and
`MusicSelectionDidChangeNotification`: `Message`, then `Object`). `guides/conventions/messages.md:32` states:
"Give messages that share a reaction an abstract supertype, and handle the supertype once." Pass 22 left
the question to this pass.

Facts that every structure must account for:

- `dialogVisibilityDidChange` updates only an action that has `Flag.OPENS_DIALOG` (`:668`). For every
  other action `enableFromDialogVisibility` (`:673`) answers true, so an update there changes nothing.
- Five subclasses override one of the handlers: `PlayStopAction.playbackStateDidChange`
  (`ui/playback/PlayStopAction.java:76`, calls `super`, then sets its label), `CycleModeAction.modeDidChange`
  (`CycleModeAction.java:67`, calls `super`, then stores the mode action), `TrillAction.musicSelectionDidChange`
  (`TrillAction.java:73`, calls `super`, then refreshes its checked state),
  `ScoreFocusedEditAction.musicSelectionDidChange` (`ScoreFocusedEditAction.java:44`, only
  `updateEnabledState()`), and `TupletAction.musicSelectionDidChange` (`TupletAction.java:99`, at
  `HandlerPriority.HIGH`, "so that the action is updated before the enabled state of the container is
  checked").

**Structure A — an abstract class in `message/notification`.** An abstract class between `Message` and the
eleven types, named for what the eleven have in common in the domain (the state that the commands of the
app depend on changed), not for `UIAction`. `UIAction` has one handler of that type, at
`HandlerPriority.MEDIUM`, in place of the eleven. `PlayStopAction`, `CycleModeAction` and `TrillAction` keep
a handler of their own notification for their own reaction, with no call to `super`.
`ScoreFocusedEditAction.musicSelectionDidChange` is deleted. `TupletAction` keeps its handler at `HIGH`.

- Pro: it is the structure that `messages.md:32` states. A new input of the enabled state is one `extends`.
- Con: a `Message` has one superclass. A notification of the eleven that later shares a second reaction
  with a different set of types cannot take a second abstract supertype.
- Con: the one handler cannot keep the filter of `:668` by its parameter type. It either tests
  `message instanceof DialogVisibilityDidChangeNotification`, or every action computes its enabled state
  again at each change of a dialog's visibility, with the same result.

**Structure B — a marker interface in `message/notification`.** As A, but the eleven types implement an
interface. Whether MBassador delivers a message to a handler whose parameter is an interface that the
message implements was not checked in this step, and the structure is sound only if it does.

- Pro: a notification can share a second reaction with another set of types.
- Con: `messages.md:32` says "abstract supertype", and no notification in `message/notification` implements
  an interface for delivery today, so the guide needs the sentence changed.
- Con: the filter of `:668`, as in A.

**Structure C — the eleven handlers stay.** Nothing changes in `UIAction`.

- Pro: each input is one overridable handler, and the five overrides above keep their order against the
  update of the base through the call to `super`.
- Con: it departs from `messages.md:32`, so that sentence needs an exception that names this case.

No structure is leaned to.

### D2. Which type owns the rule that the Notation menu's actions are off for a selected line

**Decision:** Structure A. It is built in this pass, its changes outside the target included.

- `UIAction.flags` is final and is set from the constructor's parameter. The public `setFlags` goes, and its
  first `setEnabled(false)` logic is constructor code.
- `DialogOpenAction` passes `withFlags(flags, Flag.OPENS_DIALOG)` to `super`, and its `setFlags` call goes.
- `NotationMenu.disableWhenLineSelected` and its call are deleted.
- Each action that the walk reaches gets `DISABLE_WHEN_LINE_SELECTED` in the flags that its class passes to
  `super`: the `ElementTypeAction`s of `NOTE_DURATION_ACTIONS`, `REPEAT_ACTIONS`, `BARLINE_ACTIONS`
  (`FinalDoubleBarlineAction` included) and `BREATH_MARK_ACTION`; `RestModeAction`; `DotAction`;
  `AccidentalAction`; `ArticulationAction`; `HairpinAction`; `DynamicMarkingAction`; `TrillAction`;
  `FermataAction`; the four `ToggleNotationAction`s; the two `StemDirectionAction`s; `EditLyricAction`;
  `FirstSecondEndingAction`; and the four actions of `STAFF_ANNOTATION_ACTIONS`. The item that
  `TupletMenuItems.addNoneItem` adds has no action. If a class here has an instance that the menu does not hold,
  the creation site of each instance that the menu holds passes the flag, not the class.
- The flag of `TupletAction` (`TupletAction.java:73`) stays.

`UIAction.setFlags` (`UIAction.java:388`) is public, and two callers add a flag after the constructor of
`UIAction` returned (`ide_find_references` on `UIAction#setFlags`: `UIAction.java:344`,
`DialogOpenAction.java:44`, `ui/menu/NotationMenu.java:101`). `NotationMenu.disableWhenLineSelected`
(`NotationMenu.java:98`) walks the menu tree and adds `Flag.DISABLE_WHEN_LINE_SELECTED` to the action of
every item, under the Javadoc "Every action reachable from this menu operates on individual elements."
The actions are the shared instances of `Actions`, so the flag also holds for the toolbar button and the
shortcut of each.

The fault that both structures must remove: the flags of an action are read at construction and are not
final. `UIAction.java:347` adds the binding to `PLAY_WITH_REPEATS` only when
`DISABLE_WHEN_PLAYBACK_BLOCKED` is there at construction, and `setFlags` itself calls `setEnabled(false)`
under the comment "We assume setFlags is called in the constructor" (`:393`).

**Structure A — each action declares the flag.** `flags` is final and holds what the constructor got.
`setFlags` is not callable after construction. Each action that `NotationMenu` holds, in the menu itself
and in its submenus, has `DISABLE_WHEN_LINE_SELECTED` among the flags that its class passes to the
constructor. `NotationMenu.disableWhenLineSelected` is deleted. `DialogOpenAction` passes
`withFlags(flags, Flag.OPENS_DIALOG)` to `super`.

- Pro: the rule of an action is stated in one place, and does not depend on whether a menu was built.
- Con: an action that is later added to the Notation menu without the flag stays on for a selected line.
  Today the menu gives it the flag.

**Structure B — the menu keeps the rule.** `flags` is not final. `setFlags` stays callable for
`NotationMenu`, and what a flag needs at construction (`:347`, and the first `setEnabled(false)`) is done
again in it for a flag that comes later.

- Pro: the rule "every action of this menu" is written once, at the menu.
- Con: until `NotationMenu` is built, each of its actions is on for a selected line. An action that a
  toolbar or a test builds with no Notation menu never gets the flag.
- Con: every flag that needs work at construction needs the same work in `setFlags`, and `:347` shows the
  case that is missing today.

Leaning to A, because the con of B is a state of the app that depends on the order in which the window
builds its parts.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. `UIAction` is abstract, and `performAction` is abstract

`UIAction` (`UIAction.java:84`) is concrete, and `performAction` (`:538`) has an empty body, so
`new UIAction(mainFrame, presentation)` compiles and gives an action that does nothing. The class becomes
`abstract` and `performAction` becomes `abstract`.

Evidence: `ide_search_text` for `new UIAction\(` in code under `src/main/java/songscribe/ui/**` (without
`ui/selection` and `ui/dialog`), `Actions.java` and `src/test/java/**` answered nothing.
`jet_brains_find_implementations` on `UIAction/performAction` answered 39 methods, and every concrete
action is one of them or below one (`ToggleUIAction`, `StickyUIAction`, `ScoreFocusedEditAction`,
`DialogOpenAction`, `UndoAction`, `RedoAction` and the others).

The other structure, the concrete class with the empty body, is ruled out by the instance above.

### C2. A group holds actions that have a checked state: `ActionGroup<T extends SelectableUIAction>`

`ActionGroup<T extends UIAction>` (`ActionGroup.java:19`) keeps one action checked, but its bound admits an
action with no checked state. It therefore writes `Action.SELECTED_KEY` with `putValue` (`:72`, `:101`,
`:117`) and tests `a instanceof UIAction.Selectable` in `anySelected` (`:91`). The bound becomes
`T extends SelectableUIAction`. The group writes with `setSelected` and reads with `isSelected`, and the
`instanceof` and the cast of `:91` go.

Evidence: `ide_find_references` on `ActionGroup` answered six element types: `ModeAction`, `DotAction<?>`,
`AccidentalAction`, `DynamicMarkingAction` (`Actions.java:70`, `:85`, `:95`, `:132`) and `ElementTypeAction`
(`DurationActionGroup.java:32`, `NonDurationActionGroup.java:33`). `jet_brains_type_hierarchy` (`sub`) on
`UIAction/Selectable` shows each of them below `SelectableUIAction`.

The other structure, `T extends UIAction & UIAction.Selectable`, names the same set of production types,
because every production implementer of `Selectable` is a `SelectableUIAction` (same query). It is ruled
out because it leaves two names for one set, where the sealed class is the one that states what a click
and a shortcut do to the state.

### C3. `perform` returns nothing, and `SaveAction.perform` is deleted

`UIAction.perform` (`UIAction.java:505`) returns `boolean` and always answers true. `SaveAction.perform`
(`SaveAction.java:50`) overrides it only to answer the result of `MainFrame.save()`. No caller reads the
result: `ide_find_references` on `UIAction#perform` answered six production calls (`ActionGroup.java:129`,
`CycleModeAction.java:62`, `ui/component/MainFrame.java:594`, `ui/component/score/LineComponent.java:669`,
`ui/component/ModeCycleButton.java:51`, `ui/component/toolbar/DurationToolbar.java:52`) and two test calls
(`ActionReflectorTest.java:95`, `e2e/DialogDriver.java:303`), each a statement or the body of a lambda.
`perform` becomes `void`. `SaveAction.perform` is deleted, and a save through `perform` then runs
`SaveAction.performAction`, which makes the same call.

### C4. Dead members of `UIAction.Flag`

Each is deleted. Each entry is separate.

- **`Flag.NONE`** (`UIAction.java:87`). `ide_find_references` answered no reference. Its value is 0, so
  `hasFlag(NONE)` could only answer false.
- **`Flag.REQUIRES_OPTIONAL_MULTIPLE_SELECTION`** (`:93`). `ide_find_references` answered one reference,
  the read at `:619`. No action carries it, so the last `return` of `enableFromSelectionSize` (`:618`)
  becomes `return true`.
- **`Flag.ENABLE_WHEN_DURATION_SELECTED`** (`:98`). Its one read is `:767`, and an action that carries it
  without `DISABLE_WHEN_GRACE_DURATION_SELECTED` gets true on both paths of `enableFromDurationSelection`
  (`:762`). The two actions that carry `DISABLE_WHEN_GRACE_DURATION_SELECTED` both carry it
  (`RestModeAction.java:52`, `:54`; `DotAction.java:84`, `:86`). `hasFlag` has no caller outside
  `UIAction.java` (`ide_find_references` on `UIAction#hasFlag`, without that file: nothing). The flag is
  deleted from the enum and from `NoteOnlyAction.java:40`, `RestModeAction.java:52` and `DotAction.java:84`,
  and `:767` to `:769` go.

### C5. Dead members of `ActionGroup`

Each is deleted. Each entry is separate. Every query is `ide_find_references` over `src/**`.

- **`getPreviousSelected`** (`ActionGroup.java:46`), with the field `previousSelected` (`:23`) and the
  write at `:113`. No reference.
- **`insert`** (`:58`). No reference.
- **`contains`** (`:85`). No reference.
- **`isSelected(T)`** (`:133`). No reference.
- **The constructor with no parameter** (`:27`). No reference.
- **`setDefaultAction`** (`:66`), with the field `defaultAction` (`:24`). Its one caller sets the default
  of `DURATION_ACTION_GROUP` (`Actions.java:215`). `reset` (`:77`) is the one reader, and its two callers
  are groups with no default (`Actions.java:373`, `:374`), so `reset` only ever clears. The call at
  `Actions.java:215` is deleted, `reset` is deleted, and its two callers call `clearSelection`.

### C6. What stays: one sealed base for the checked state, with three bases under it

`SelectableUIAction` (`SelectableUIAction.java:33`) permits `ToggleUIAction`, `StickyUIAction` and
`MirroredUIAction`. What varies among them is what a keyboard shortcut does to the checked state, and each
base states one answer. Nothing changes.

### C7. What stays: the capabilities of an action are interfaces, and `UIAction` tests itself for them

`UIAction` asks `this instanceof Reflectable<?>` (`UIAction.java:533`, `:730`) and
`this instanceof SelectionApplicable<?>` (`:786`). The capability stays an interface. A base class for the
reflectable actions is ruled out: `jet_brains_type_hierarchy` (`sub`) on `UIAction/Selectable` shows
`DotAction` and `NoteOnlyAction` below `ToggleUIAction`, and `ElementTypeAction` below `StickyUIAction`, so
the capability crosses two of the sealed bases of C6, and a class can extend one.

### C8. What stays: the capability types are nested in `UIAction`

**Decision:** The capability types stay nested in `UIAction`.

`Selectable`, `Reflectable`, `SelectionApplicable`, `ElementModifiable`, `WidensColumn`,
`ElementReplaceable`, `Toggle` and `AppMenuAction` (`UIAction.java:135` to `:307`) stay nested. The nested
types have no fault that a move would correct, and `Selectable` as a top-level name would collide with
`HitTarget.Selectable` (`hit/HitTarget.java`), which is what the selection holds.

### C9. The flag checks that no subclass overrides are private

`UIAction` gives a subclass one place for its own rule, `enableFromOwnRule` (`UIAction.java:814`).
Thirteen flag checks are `protected` and have no override: `enableInSelectMode` (`:572`),
`enableFromSelectionSize` (`:590`), `enableInRestMode` (`:630`), `enableFromPlaybackState` (`:647`),
`enableFromPlaybackBlock` (`:655`), `enableFromMidiState` (`:662`), `enableFromGraceEntry` (`:682`),
`enableFromInsertionPointMode` (`:691`), `enableFromTextEditingState` (`:700`), `enableFromBarSelection`
(`:711`), `enableFromLineSelection` (`:749`), `enableFromDurationSelection` (`:762`) and
`enableFromSongState` (`:818`). Each becomes `private`.

Evidence: `ide_search_text` for `boolean enable(From|In)\w+\(` in code under `src/main/java/**` without
`UIAction.java` answered overrides of `enableFromOwnRule` and two of `enableFromSelection`
(`TrillAction.java:59`, `EditLyricAction.java:61`) and no other. The same search under `src/test/java/**`
answered nothing.

`enableFromSelection` (`:723`) stays `protected`, for those two overrides. They belong to row 24d + 24e,
and the record carries them.

### C10. `UIAction` owns how many selected elements an action needs

`REQUIRES_SELECTION`, `REQUIRES_EMPTY_SELECTION`, `REQUIRES_SINGLE_SELECTION`,
`REQUIRES_OPTIONAL_SINGLE_SELECTION` and `REQUIRES_MULTIPLE_SELECTION` are one fact of an action with five
values, and an action has at most one of them. No type carries that: an action can be given two, and
`enableFromSelectionSize` (`UIAction.java:598` to `:616`) then takes the first in its own order. The owner
of the invariant is `UIAction`, as a part of the rule that its constructor takes. Step 3 decides the form.
