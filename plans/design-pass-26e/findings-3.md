# Design Pass 26e — Findings of Step 3

The proposal retires 6 guards: 1 throw (C1), 3 early returns (C7) and 2 `@Nullable` fields (C6).
It introduces 1 type that carries an invariant the code checks at runtime: `Plan.Writing` (C1).

Paths are under `src/main/java/songscribe/`. Line numbers are those of the tree that step 2 left.

## Decisions

#### D1. Where the question "does this action apply to this run" lives

**Decision:** Structure A, with a range-taking default method: `UIAction.Reflectable` gets `default boolean appliesTo(ElementRangeInLine range)`, true when the action admits at least one element of the range and `canToggle(line, index)` holds for each one it admits; `UIAction.enableFromSelection` reads `coordinator.getSelectedElementRange()`, answers false for null and otherwise `reflectable.appliesTo(range)`; delete `SelectionCoordinator.isApplicableToSelection`, `applicabilityCache`, its line in `invalidateSelectionCaches` and the `UIAction` import; the case in `SelectionCoordinatorTest` moves to a test of `Reflectable.appliesTo`; `appliesTo` shares its iteration with `describes` (see C4 and C5), not a second copy of the loop. Add no guard and no cache for an enable update inside an open bracket: if a poster makes one, the `IllegalStateException` names it, and the fix is at that poster with `whenAccepted`, as `GraceModeManager` does (`ui/edit/GraceModeManager.java:630`).

`SelectionCoordinator.isApplicableToSelection` (`ui/selection/SelectionCoordinator.java:466`)
reads only the action (`admit`, `canToggle`) and the selected `ElementRangeInLine`. It memoizes
the answers in `applicabilityCache` (`:79`, `:473`, `:510`). `ide_find_references` answers one
production caller, `UIAction.enableFromSelection` (`ui/action/UIAction.java:630`), and one test,
`SelectionCoordinatorTest`. With C2 and C3, it is the one thing left that makes `ui/selection`
import `ui/action`.

- **Structure A — it moves onto the action, with no cache.** A default method of
  `UIAction.Reflectable`, `boolean appliesTo(ElementRangeInLine range)`, holds the loop.
  `enableFromSelection` reads `coordinator.getSelectedElementRange()` and answers false for null.
  `isApplicableToSelection` and `applicabilityCache` are deleted, and the test case moves with
  the method.
  - Pro: the operation is on the type whose value it is a function of, and `ui/selection` imports
    nothing from `ui/action`.
  - Doubt, not shown to be a con: without the cache, an enable update inside an open bracket,
    before the chain walk, would call `AccidentalAction.canToggle`, which throws for a note that
    the walk has not decided. The cache answers such a call only when the same range and action
    were asked before. No caller that updates enabled states inside a bracket was searched for.
  - The cost is one loop over the run for each enable update of each reflectable action. No case
    in which that is too slow was found.
- **Structure B — the method and the cache stay in the coordinator.**
  - Con: `ui/selection` imports `ui/action` (`SelectionCoordinator.java:44`) and `ui/action`
    imports `ui/selection` (`HairpinAction.java:29`), so the cycle that C2 and C3 cut down stays.
- **Structure C — the method and the cache stay, typed by an interface of `ui/selection`.** For
  example `ElementAdmission`, with `admit` and `canToggle`, which `Reflectable` extends.
  - Pro: no import of `ui/action`, and no change to when anything is computed.
  - Con: the contract of `admit` is split between two packages, and the new interface has one
    implementing family.

I lean to A, because the operation belongs to the action and the cache saves only a short loop.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

#### C1. A `Plan` holds the data of its change, and derives both its stand-ins and its mutation

**Decision:** as written, with two details fixed: `Plan.Writing` computes its stand-ins once, in its private constructor, into an unmodifiable sorted map, and `standIns()` answers that map; `PlannedWrite<E>` carries the two operations that need `E`, its stand-in (`write.applied(element)`) and its run against the line (`line.write(element, write)`), so `Writing` holds `List<PlannedWrite<?>>` with no capture helper.

**The structure.** `Plan` becomes a sealed interface with `SortedMap<Integer, StaffElement>
standIns()` and `void run()`, in place of `Plan(standIns, mutation)`
(`ui/selection/SelectionActionApplier.java:51`, wherever C2 puts it). It has two
implementations:

- `Plan.Writing`: a final class with a private constructor, which holds the `Line` and a list of
  `PlannedWrite<E>(E element, ElementWrite<? super E> write)` in index order. Its factory
  `static @Nullable Writing of(Line line, List<PlannedWrite<?>> writes)` answers null for an
  empty list, and copies the list. `standIns()` maps `line.getElementIndex(element)` to
  `write.applied(element)`. `run()` calls `line.write(element, write)` for each.
- `Plan.Replacing(ElementChange.Replacement replacement)`: `standIns()` is
  `replacement.newElements()`, and `run()` calls `replacement.line().replace(replacement)`.

`ElementModifiable.plan` returns `Writing.of(line, writes)`, so its own `isEmpty` check
(`ui/action/UIAction.java:199`) goes. `ElementReplaceable.plan` keeps its check (`:240`), because
`ElementChange.Replacement` refuses an empty map. `apply` passes `plan::run` to
`withModification`. The compact constructor with its throw and its defensive copy goes
(`SelectionActionApplier.java:53-59`).

**The evidence.** No producer reaches the throw: both return null first (`UIAction.java:199`,
`:240`). `Replacement` already holds "not empty" and an unmodifiable copy
(`dom/ElementChange.java`, `Replacement`). Both producers build the stand-ins and the mutation
from the same `write`, or the same `newElements`. `jet_brains_find_implementations` on
`SelectionApplicable/plan` answers these two.

**The structures that this rules out.** The record of a map and a `Runnable`, with only the throw
deleted. Its con: a plan whose mutation changes an element that no stand-in states is
representable, so the fit gate would accept an edit that it never measured; and an empty plan is
representable, for which `editedLineFullAlert` calls `getFirst()` on nothing. A factory on such a
class answers the second con and leaves the first.

#### C2. `SelectionActionApplier` moves to `ui/action`

**The structure.** `SelectionActionApplier`, with `Plan`, moves from `ui/selection` to
`ui/action`.

**The evidence.** It applies an action: its parameters are a `SelectionApplicable` and a
`Toggle`, and it reads nothing of `ui/selection`. `SelectionApplicable.plan` returns its nested
`Plan` (`UIAction.java:172`), and `UIAction` calls its `apply` (`:694`).

**The structure that this rules out.** It stays. Its con: `UIAction`, the base of every action,
and the class that its interface returns a type of import each other across two packages.

#### C3. `ActionReflector` moves to `ui/action`

**The structure.** `ActionReflector` moves from `ui/selection` to `ui/action`.

**The evidence.** What it holds is the states of the actions, and it reads the registry
(`Actions.allActions()`). Of the selection it calls only the public `selection()` and
`getSelectedElementRange()`.

**The structure that this rules out.** It stays. Its con: `ui/selection`, which says what is
selected, then imports `Actions` and `UIAction`, which import from it.

#### C4. `reflectElement` and `reflectRun` are one rule

**Decision:** one structure replaces C4 and C5: `UIAction.Reflectable<E>` gets `default boolean describes(List<StaffElement> elements)`, true when the action admits at least one element and `matchesElement` holds for each one it admits; `ActionReflector` has one private `reflect(List<StaffElement> elements)`, which calls `setSelected(reflectable.describes(elements))` for each reflectable action and then `updateGraceNoteActionEnabled` with `anyMatch` of `getType().isGraceNote()` over the elements, computed once; `reflectElement(element)` calls `reflect(List.of(element))`, `triggerReflection` calls `reflect(run.elements())`, and `reflectRun`, the enum `Reflection` and the static `reflectionOf` are deleted. `describes` and `appliesTo` (D1) are written once, as a private method of `Reflectable` over a list of elements with a test that takes the admitted element and its position in the list (at least one admitted, and the test holds for every admitted): `describes` passes `matchesElement(admitted)`, and `appliesTo` passes `canToggle(line, bounds.begin() + position)` over `range.elements()`.

**The structure.** One private method `reflect(List<StaffElement> elements)` selects each
reflectable action that admits at least one element and matches each element that it admits. It
then calls `updateGraceNoteActionEnabled` with `anyMatch` of `isGraceNote` over the elements,
computed once. `reflectElement(element)` calls it with `List.of(element)`, and `reflectRun(run)`
is replaced by a call with `run.elements()`.

**The evidence.** For one element, the loop of `reflectRun`
(`ui/selection/ActionReflector.java:282`) selects an action exactly when the reflection is
`MATCHES`, which is the body of `reflectElement` (`:318-320`).

**The structure that this rules out.** Two methods. Its con: the rule is written twice (`:298`,
`:320`), and `hasGraceNote` is set inside the loop of each action (`:295`), which ends early at
the first mismatch.

#### C5. `Reflection` and `reflectionOf` move onto `UIAction.Reflectable`

**Decision:** refused as written: `Reflection` and `reflectionOf` do not move onto `Reflectable`, they are deleted, and `describes` of the line of C4 takes their place. The comment in `getReflectableActions` that names `reflectionOf` (`ui/selection/ActionReflector.java:99-101`) is corrected in the same edit, wherever C6 leaves the cast.

**The structure.** `Reflectable` holds the nested enum `Reflection` (`NOT_ADMITTED`, `MATCHES`,
`DIFFERS`) and a default method `Reflection reflectionOf(StaffElement element)`, in place of the
private static generic helper (`ui/selection/ActionReflector.java:326-340`).

**The evidence.** The helper reads only `admit` and `matchesElement` of its argument, so its
result is a function of the action and the element. `ide_find_references` on
`Reflectable#matchesElement` answers one call, inside the helper.

**The structure that this rules out.** It stays private in the reflector. Its con: the type that
declares `admit` and `matchesElement` does not state how they combine, and the combination needs
a generic static helper outside it to capture `E`.

#### C6. The two lists of actions are derived on each use

**The structure.** Delete the fields `reflectableActions` and `managedActions`
(`ui/selection/ActionReflector.java:56`, `:59`). `getReflectableActions()` and
`getManagedActions()` filter `Actions.allActions()` on each call.

**The evidence.** Each is a pure filter of the registry (`:97`, `:119`), which holds a few dozen
actions.

**The structure that this rules out.** The constructor fills two final fields. Its con:
`MainFrame` constructs the `ScoreView`, and so the reflector, before `Actions.initialize(this)`
(`ui/component/MainFrame.java:232-236`), so both lists would be empty for the whole process.

#### C7. The three restores have no early return

**The structure.** Delete `if (savedActionStates.isEmpty()) { return; }` in
`restoreActionStates`, `restoreSelectedActionStates` and `restoreEnabledStatesLackingFlag`
(`ui/selection/ActionReflector.java:144`, `:168`, `:189`).

**The evidence.** After each return come only a loop over `savedActionStates` and its `clear()`,
and both do nothing on an empty map.

#### C8. What stays: the guards that keep the saved states the user's own

**What stays.** `saveActionStates` returns when states are saved already
(`ui/selection/ActionReflector.java:132`): a second save would record what the selection shows.
`lastReflectedElementRange` stays `@Nullable` (`:64`), where null means that nothing is reflected.
Both comparisons with it stay: `:259` reflects a run once, and `:218` does not save for a run
that was reflected already.

**The structure that this rules out.** Delete the comparison at `:218`, because
`saveActionStates` guards itself. Its con: `restoreSelectedActionStates` and
`restoreEnabledStatesLackingFlag` empty the saved states and leave `lastReflectedElementRange`
set, so a selection notification for the same run would then save reflected states as the user's
choices. No sequence that reaches this was shown, and none was ruled out.

#### C9. What stays: the other nulls and their guards

**What stays.**

- `songDidChangeReflectSelection` returns for no selected range and for an untouched line
  (`ui/selection/ActionReflector.java:245`, `:249`): both are states that a song change meets.
- `UIAction.SelectionApplicable.plan` stays `@Nullable`, and `apply` returns for null
  (`ui/selection/SelectionActionApplier.java:74`): an action can change nothing in a run.
- `ElementReplaceable.plan` returns null for `Toggle.REMOVE` (`ui/action/UIAction.java:231`):
  `applyToSelectionIfActive` passes `REMOVE` when the action is deselected.
- `Reflectable.admit` stays `@Nullable` (`UIAction.java:132`): it is a lookup that can miss.

#### C10. What stays: the `@Nullable` parent of `FitRefusals.accepts`

**What stays.** `accepts(verdict, @Nullable Component parent, editedLineFull)`
(`ui/FitRefusals.java:56`). Null means the default parent, which is what null means in
`OptionDialogs.showErrorMessage`, to which the value goes. Three callers pass null and
`SelectionActionApplier` passes the `ScoreView`.

**The structures that this rules out.** Delete the parameter. Its con: the alert of the applier
is then placed by the active window (`OptionDialogs.defaultParent`), and no longer by the window
of the score. Require a component, which each of the three other callers can reach: it changes
nothing that the user sees, and each caller would name a component only so that the dialog finds
the window that it finds without one.
