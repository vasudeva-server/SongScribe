# Design Pass 24a — Step 3: Unrepresentable States and Placement

Paths with no directory are under `src/main/java/songscribe/ui/action/`. Line numbers are 1-based.

- **Guards retired: 12**, `@Nullable` among them 2 (the parameter of `perform`, the field
  `ActionGroup.selected`). From C6 (2), C7 (1), C8 (1), C9 (1), C10 (1), C11 (4), C12 (2). D1 adds none: the two
  `@Nullable`s of the base go, and `ElementTypeAction` and `ToggleNotationAction` each take a `@Nullable` field.
- **Types introduced to carry an invariant: 3** (`AvailabilityRules`, `SelectionRequirement`, `LineRule`).
  From C1 and C2.

## Decisions

### D1. Where the undo step's name of an action is held

**Decision:** Structure A. `UIAction.getUndoOpName` answers null, and `UIAction` holds no field and no setter. The
Javadoc sentence about what null means (`UIAction.java:496` to `:497`) moves to `getUndoOpName`. Each action that
names its undo step overrides it:

- `CutAction`, `PasteAction`, `InsertLineAction`, `TrillAction`, `FermataAction` and `FirstSecondEndingAction`,
  whose name is a constant, override with a non-null return type, as `TupletAction` does.
- `DotAction`, `AccidentalAction`, `ArticulationAction`, `DynamicMarkingAction` and `StemDirectionAction` hold the
  name in a `private final OpName` field and answer it.
- `ToggleNotationAction` holds `behavior.undoOpName()` in a `private final @Nullable OpName` field and answers it,
  because it keeps no `Behavior`, and the glissando and fall behaviors give null.
- `ElementTypeAction` holds `entry.undoOpName()` in a `private final @Nullable OpName` field, and the three
  `super.getUndoOpName()` calls of its override (`ElementTypeAction.java:292`, `:298`, `:311`) answer that field.

`UIAction.undoOpName` (`UIAction.java:307`) is a mutable field with a protected setter (`:499`). The name is
fixed at construction: `ide_search_text` for `setUndoOpName` over `src/**` answered 13 calls, each in a
constructor (`CutAction`, `PasteAction`, `InsertLineAction`, `TrillAction`, `FermataAction`, `DotAction`,
`AccidentalAction`, `ArticulationAction`, `DynamicMarkingAction`, `StemDirectionAction`,
`ToggleNotationAction`, `FirstSecondEndingAction`, `ElementTypeAction`). `ElementTypeAction` (`:290`) and
`TupletAction` (`:122`) already override `getUndoOpName`.

**Structure A — an override only.** `getUndoOpName` answers null in `UIAction`, which holds no field and no
setter. Each class that has a name overrides it.

- Pro: the base has no state, and every action states its name in one way.
- Con: `DotAction`, `AccidentalAction`, `ArticulationAction`, `DynamicMarkingAction`, `StemDirectionAction`
  and `ElementTypeAction` take a name for each instance, so each declares the same field, assignment and
  override.

**Structure B — the setter stays.** Nothing changes.

- Pro: one field and one getter serve all classes.
- Con: the field is not final, so a subclass can rename the step after construction, which no type prevents.
  No caller does it today.

**Structure C — a final field set through `AvailabilityRules` of C1**, as a further component
(`.named(opName)`), with the setter deleted.

- Pro: final, one field, and no new constructor parameter anywhere in the hierarchy.
- Con: the record then holds two things, when the action is enabled and what its undo step is called, and
  its name has to cover both.

No structure is leaned to.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### C1. The number of selected elements an action needs is one enum, in a record of its rules

**Decision:** As written, and `AvailabilityRules` also owns `acceptsSelection(boolean lineSelected, int rangeSize)`:
for a selected line, a switch over `LineRule` (`DISABLES` answers false, `SATISFIES` answers true, `JUDGED_BY_COUNT`
answers `selection.accepts(0)`), and otherwise `selection.accepts(rangeSize)`. One private check of `UIAction` calls
it, in place of `enableFromSelectionSize` and `enableFromLineSelection`. The constructor starts the action disabled
on `!rules.acceptsSelection(false, 0)` or `DISABLE_WHEN_SONG_EMPTY`.

The constructor's `Flag...` (`UIAction.java:313`) becomes one parameter, an immutable record
`AvailabilityRules(SelectionRequirement selection, LineRule line, Set<Flag> flags)`, with a default value and
methods that answer a changed copy (`requiring`, `onSelectedLine`, `and`). `and` replaces `withFlags`
(`:360`). The `Flag[]` constants (`NoteOnlyAction.FLAGS`, `EditLyricAction.FLAGS`, `ACCIDENTAL_FLAGS`, and
`DURATION_FLAGS`, `PLAIN_DURATION_FLAGS`, `NON_DURATION_FLAGS` of `ElementTypeAction`) become record
constants, so the two public mutable arrays go. `SelectionRequirement` has `ANY_NUMBER`, `EMPTY`,
`AT_LEAST_ONE`, `SINGLE`, `AT_MOST_ONE` and `MULTIPLE`, and owns `accepts(int rangeSize)`. The five
`REQUIRES_*SELECTION` flags go. `enableFromSelectionSize` (`:561`) asks `accepts`, and the constructor's list
of flags that start the action disabled (`:334`) becomes `!accepts(0)`, with `DISABLE_WHEN_SONG_EMPTY`.
`accepts(0)` is false for exactly `AT_LEAST_ONE`, `SINGLE` and `MULTIPLE`, the three the list names.

Evidence: five flags state one fact, and `:569` to `:587` picks the first in its own order when an action has
two. `ide_search_text` for `Flag\.` over `src/**` shows no action with two.

Ruled out: a second constructor parameter beside `Flag...`, because every base between `UIAction` and a
class with a requirement (`SelectableUIAction`, `ToggleUIAction`, `PreviewElementAction`, `NoteOnlyAction`
and the others) then needs two constructors or a required argument beside a varargs. A check in the
constructor that throws on two flags, because it finds at run time what the enum makes unwritable.

### C2. What a selected line does to an action is one enum

**Decision:** As written. The precedence of `LineRule` over `SelectionRequirement` is stated in one place,
`AvailabilityRules.acceptsSelection` of C1.

`LineRule` has `JUDGED_BY_COUNT` (the default: a selected line has a range size of 0), `DISABLES` and
`SATISFIES`. `DISABLE_WHEN_LINE_SELECTED` and `ENABLE_WHEN_LINE_SELECTED` go.

Evidence: both flags can be given to one action, and `enableFromLineSelection` (`:679`) then wins over
`:562` with nothing saying so. `ENABLE_WHEN_LINE_SELECTED` is carried by `DeselectAction` and
`SelectAllElementsAction`.

Ruled out: a value `AT_LEAST_ONE_OR_LINE` of `SelectionRequirement` beside the disabling flag, because the
two can still be given together.

### C3. The other flags are an `EnumSet`

The `int` of bits (`:302`, `:331`), the hand-numbered shifts and `Flag.getValue` (`:117`) go. `hasFlag`
(`:386`) is deleted, or private: `ide_search_text` for `hasFlag` over `src/**` answers no caller of this
method outside `UIAction.java`. The set is immutable, and a flag added twice counts once.

### C4. The rule of `REQUIRES_ANNOTATABLE_ELEMENT` moves to `AnnotationAction`

The flag is deleted. `AnnotationAction.enableFromOwnRule` answers
`getSelectionCoordinator().selectionCanCarryAnnotation()`. The action requires a single element and is
disabled by a selected line, so the rule runs only with a selection, as today.

Evidence: `AnnotationAction.java:41` is the one carrier. The check at `UIAction.java:671` is skipped without
a word for a `Reflectable` action (`:660`) and for one with `DISABLE_WHEN_BAR_SELECTED` (`:666`).

Ruled out: the flag, because it can be given to an action for which it is never read.

### C5. The playback block moves to `PlayStopAction`

**Decision:** As written, except that `PlayStopAction` holds the expression in one private predicate (for example
`playbackIsAllowed`). `enableFromOwnRule` answers it and `applyTooltip` asks it. `applyTooltip` does not call
`enableFromOwnRule`, whose override may assume that the flag checks passed (`UIAction.java:722`), which the tooltip
path does not guarantee.

`Flag.DISABLE_WHEN_PLAYBACK_BLOCKED`, `enableFromPlaybackBlock` (`:612`), `preferenceBindings` (`:311`,
`:345`, `:357`) go from `UIAction`. `PlayStopAction` overrides `enableFromOwnRule` with the same expression,
holds its own `Bindings` on `PLAY_WITH_REPEATS` that calls `updateEnabledState`, as `ZoomAction.java:89` does
for the zoom, and `applyTooltip` asks `enableFromOwnRule`.

Evidence: `PlayStopAction` is the one carrier of the flag and the one other caller of the method
(`ui/playback/PlayStopAction.java:63`, `:112`). `UIAction.endSubscription` has one caller, `OpenRecentAction`,
which holds no preference binding.

Ruled out: the flag, because the base then keeps a binding, a constructor branch and a `protected` method for
one subclass.

### C6. `enableFromSelection` takes the selected range, and is called only when there is one

`updateEnabledState` (`:519`) reads `getSelectedElementRange()` once into a `@Nullable` local, hands the
other checks `elementRange != null`, and calls `elementRange == null || enableFromSelection(elementRange,
scoreView)`. The signature is `enableFromSelection(ElementRangeInLine, ScoreView)`. The `elementRange != null`
of `:663` goes, and so does the `!activeSelection` branch of `TrillAction.java:65`.

Evidence: `hasSelectedElements()` is `getSelectedElementRange() != null`, so the guard of `:663` is dead.
`TrillAction` has `REQUIRES_SELECTION` and is disabled by a selected line, so the check ahead of it
(`:534`) refuses before it is reached with no selection. `EditLyricAction`, the other override, requires a
single element, so it is not reached without one either.

Ruled out: a `@Nullable` range parameter, which keeps in `enableFromSelection` and in each override a case
that the caller can decide.

### C7. Every caller of `applyToSelectionIfActive` is statically a `SelectionApplicable`

`PreviewElementAction<E extends StaffElement>` becomes abstract, with a protected constructor, and implements
`SelectionApplicable<E>`. `NoteOnlyAction` extends `PreviewElementAction<NoteElement>` and `DotAction<E>`
extends `PreviewElementAction<E>`. `applyToSelectionIfActive` (`:696`) moves to `SelectionActionApplier` as
`applyToSelection(ScoreView, SelectionApplicable<?>)`, which answers `NO_ELEMENTS_SELECTED` when no range is
selected, and `apply` becomes private. The `instanceof` test of `:697` goes.

Evidence: `ide_find_references` on the constructor of `PreviewElementAction` answered two calls, both `super`
calls (`DotAction.java:79`, `NoteOnlyAction.java:44`). The four callers are `FermataAction`,
`AccidentalAction`, `ElementTypeAction` and `PreviewElementAction`. `ide_find_references` on
`SelectionActionApplier#apply` answered one call, `UIAction.java:708`. The applier owns the operation
"apply an action to elements".

Ruled out: the method staying on `UIAction` with a parameter, because every caller passes `this`, and the
base of all actions then offers an operation that most actions cannot use.

### C8. `ElementReplaceable.plan` loses its `REMOVE` guard

`UIAction.java:275` to `:277` go.

Evidence: the one implementer is `ElementTypeAction` with `FinalDoubleBarlineAction`
(`jet_brains_find_implementations`), a `StickyUIAction`. `ide_find_references` on `SelectionApplicable#plan`
answered one call, in `SelectionActionApplier.apply`, whose toggle is `Toggle.of(isSelected())`, and
`applySelectedState` runs only when the action is checked.

Ruled out: keeping it for the totality of the interface, because no caller can pass the value.

The `newElements.isEmpty()` test of `:285` stays: `plan` states null for "changes no element".

### C9. `perform` takes a source that is not null

`perform(Object source)` (`:485`), and the fallback to `this` goes. The two test callers pass an object
(`ActionReflectorTest.java:95`, `e2e/DialogDriver.java:303`).

Evidence: the six production callers pass `this`, a non-null parameter or `EventObject.getSource()`.

### C10. `SelectableUIAction.isSelected` is `Boolean.TRUE.equals(getValue(SELECTED_KEY))`

The `instanceof` pattern (`SelectableUIAction.java:47`) goes. The initializer at `:38` writes the value, and
`setSelected` and Swing's button models write only booleans.

### C11. `ActionGroup` holds no copy of which action is checked

**Decision:** As written. `propertyChange` compares each member with `evt.getSource()` by identity, which needs no
cast.

The fields `selected` (`ActionGroup.java:21`) and `selectLevel` (`:22`) go. `getSelected` answers the first
member that `isSelected`, or null. `propertyChange`, on `SELECTED_KEY` turning true, calls
`setSelected(false)` on every other member, and does nothing on false, which also ends the recursion and
removes the unchecked cast of `:97`. `clearSelection` calls `setSelected(false)` on every member.
`anySelected` stays. `select` computes `changed` as `!action.isSelected()`.

Evidence: each member's `SELECTED_KEY` already holds the state, the field mirrors it, and the counter exists
only to keep the mirror from hearing the group's own writes. The four guards that go are `:49`, `:67`, `:76`
and `:96`'s `selectLevel == 0`.

Ruled out: the cached field, a second store of the same fact that agrees only while every write is heard. The
derived form can show two checked members while one write is being delivered; `ide_search_text` for
`addPropertyChangeListener` finds no listener that asks a group during a delivery.

### C12. The members of an `ActionGroup` are fixed at construction, and `setSelected` goes

`actions` is `List.copyOf` of the constructor's arguments, so `getActions` (`:31`) answers a list that nobody
can change. `add` (`:40`) is deleted, and `NonDurationActionGroup` passes its joined members to `super`.
`ActionGroup.setSelected` (`:59`) is deleted: its callers outside the class,
`ui/component/ModeCycleButton.java:66` and `ui/component/toolbar/DurationToolbar.java:48`, call
`action.setSelected(true)`, which the group hears. The two `contains` guards (`:41`, `:60`) go with them.

Evidence: `ide_find_references` on `ActionGroup#setSelected` over `src/**` answered those two calls and two
inside the class. `add` is called only by the two constructors, with no repeated action.

### C13. `setName` is protected

`UIAction.setName` (`:473`) has three callers, `UndoRedoAction.java:68` and
`ui/playback/PlayStopAction.java:96`, `:102`, all subclasses.

### C14. What stays: the other guards and `@Nullable`s

**Decision:** As written, and by D1 the `@Nullable`s of the field and the setter of the undo name in `UIAction` go
with them.

- `icon != null` (`:320`), `accelerator != null` (`:326`), and the `@Nullable` of `getName`,
  `getActionCommand` and `getAccelerator`: `ActionPresentation` states each part as one an action may not have.
- `selected != null` (`:425`): an action with no checked state has no value, and `TupletAction` has one
  without being `Selectable`.
- `fontIcon != null` and `icon != null` in `showIcon` (`:450`, `:457`): the two kinds of icon, or none.
- `elementRange == null` in the application to a selection (`:704`): nothing is selected.
- The `@Nullable` of `getUndoOpName`, `Reflectable.admit`, `SelectionApplicable.plan` and
  `ActionGroup.getSelected`: each is a lookup or a plan that can have no answer. The `@Nullable`s of the
  field and setter of the undo name follow D1.
- `UIAction.Toggle` and the sealed bases are already enums or closed types.

### C15. What stays: the other flags

`DISABLE_WHEN_BAR_SELECTED` has two readers (`:648`, `:666`) with one meaning: the action acts on durations,
not on bars. `DISABLE_IN_SELECT_MODE`, `DISABLE_IN_REST_MODE`, `DISABLE_WHEN_GRACE_DURATION_SELECTED`,
`DISABLE_WHEN_SONG_EMPTY` and the rest stay flags. Each names a mode of the app, not one action's rule, and an
override in place of one would repeat the check in several classes or, for `DISABLE_IN_SELECT_MODE`, need a
field to say which `ElementTypeAction` instances have it.

### C16. What stays: `updateEnabledState` answers a boolean, and `HairpinAction` overrides it

The result is read by `HairpinAction.java:72`, `PlayStopAction.java:85` and `SongSettingsOpenAction.java:62`.
`HairpinAction` decides its eligibility in the override and not in `enableFromOwnRule`, because its label
differs between "a flag refused" and "the selection is not eligible", and `enableFromOwnRule` changes nothing.
