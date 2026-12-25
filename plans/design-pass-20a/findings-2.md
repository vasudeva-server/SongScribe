# Findings — pass 20a, step 2: class design

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `plans/`.
The document covers step 2 only: decision 2 offers a structure that renames a type.

## Decisions

### D1. Whether `SelectionCoordinator` stays a `Disposable`

**Decision:** Structure C, with the guard owned by the reflector.

1. `ScoreView` constructs `new ActionReflector(selectionCoordinator)` beside the coordinator and
   holds it. The `ActionReflector` constructor becomes public.
2. `getActionReflector()` moves to `ScoreView`, and its five callers
   (`ui/edit/GraceModeManager.java:479, 630, 653`, `ui/component/ScoreViewController.java:592, 616`)
   reach it there.
3. `SelectionCoordinator` loses the field `actionReflector`, `getActionReflector()`,
   `implements Disposable`, `dispose()` and the *Lifecycle* part of its Javadoc (`:70-73`).
4. `SelectionCoordinatorTest` loses `disposeCoordinator`, and the Javadoc of `createCoordinator`
   loses its sentence about it.
5. `invalidateSelectionCaches()` no longer calls `invalidateReflectionGuard()`.
6. `ActionReflector` gets its own `@Handler(priority = HandlerPriority.HIGH)` for
   `SongDidChangeNotification` that calls `invalidateReflectionGuard()`.
7. `SelectionActionApplier.apply` calls, in the same `whenAccepted`, the coordinator's
   `invalidateSelectionCaches()` and `score.getActionReflector().invalidateReflectionGuard()`.
   `invalidateReflectionGuard()` stays package-private.

Steps 6 and 7 clear the guard at the same moments as the code does now, so no behavior changes.
`ActionReflector` stays a `Disposable` with no caller, which
`plans/design-pass-register/carry-forward.md:324-327` holds for pass 20c.

`SelectionCoordinator implements Disposable` (`ui/selection/SelectionCoordinator.java:75`), and
`dispose()` (`:104`) ends its own subscription and calls `actionReflector.dispose()`.

Facts:

- `ide_find_references` on `songscribe.ui.selection.SelectionCoordinator#dispose()` answers three
  usages: its own Javadoc link (`:72`), `plans/design-pass-20a/record.md`, and
  `src/test/java/songscribe/ui/selection/SelectionCoordinatorTest.java:98`. No production caller.
- The one production construction is `ui/component/ScoreView.java:177`, and the one production
  construction of `ScoreView` is `ui/component/MainFrame.java:232` (`ide_find_references` on
  `songscribe.ui.component.ScoreView#ScoreView(SongDocument)`: that line and
  `src/test/java/songscribe/rendering/SongRenderer.java:152`). `ScoreView` registers itself for the
  process (`ui/component/ScoreView.java:223`), so nothing ever retires the coordinator's owner.
- `lifecycle/Disposable.java:26-27`: a class that lives for the process does not implement it.
  `guides/conventions/messages.md:36`: implement `Disposable` when "an owner retires its instances".
- When confirmation C1 is built, the coordinator registers nothing itself, and `dispose()` only
  forwards to `ActionReflector.dispose()`. `ActionReflector` is constructed by the coordinator
  (`SelectionCoordinator.java:88`) and subscribes in its constructor
  (`ui/selection/ActionReflector.java:67-70`). Its own lifetime is pass 20c's item
  (`plans/design-pass-register/carry-forward.md:324-327`).

**Structure A — delete `implements Disposable` and `dispose()` from `SelectionCoordinator`.**
The class Javadoc loses its *Lifecycle* part (`:70-73`). `SelectionCoordinatorTest` loses
`disposeCoordinator`.

- Pro: the type states what is true, that nothing retires a coordinator; no member exists for a
  test only.
- Con: `ActionReflector.dispose()` then has no caller at all, and each test of
  `SelectionCoordinatorTest` (`createCoordinator`, `:90-94`) leaves one `ActionReflector`
  subscribed until the collector runs (the bus holds it weakly,
  `message/MessageSubscription.java:27-29`). Its handler `songDidChangeReflectSelection`
  (`ActionReflector.java:229`) then runs for the `SongDidChangeNotification` of a later test's
  `changeOf`, against a coordinator of an earlier test. Pass 20c inherits a `Disposable` reflector
  with no caller.

**Structure B — keep `Disposable`; `dispose()` forwards to the reflector only.**

- Pro: the test retires what the constructor registered, so no listener of one test hears another.
- Con: `dispose()` stays a production member whose only caller is a test
  (`SelectionCoordinatorTest.java:98`), and the class stays a process-lifetime `Disposable`, which
  `lifecycle/Disposable.java:26-27` bars.

**Structure C — the coordinator does not construct the reflector.** `ScoreView` constructs
`ActionReflector(selectionCoordinator)` beside the coordinator and holds it;
`getActionReflector()` moves to `ScoreView` (callers: `ui/edit/GraceModeManager.java:479, 630, 653`,
`ui/component/ScoreViewController.java:592, 616`). The coordinator then has neither a registration
nor a `Disposable` member, and `Disposable` is deleted from it as in A.

- Pro: A's result, and the test of the coordinator constructs no reflector, so A's con does not
  arise.
- Con: `invalidateSelectionCaches` (`SelectionCoordinator.java:587-591`) calls
  `actionReflector.invalidateReflectionGuard()`, so the coordinator still needs the reflector that it
  no longer constructs. That call must get another route, and which one is right depends on who
  owns the reflector's guard (`ActionReflector.java:61`, `:220-222`), which is pass 20c's type.

Lean: C, because it removes the cycle of construction (the coordinator makes a reflector that holds
the coordinator) and both rules are then met. The doubt is the route of
`invalidateReflectionGuard`: C is right only if the guard can be cleared without the coordinator
knowing the reflector, for example by the reflector's own handler of `SongDidChangeNotification`
(`ActionReflector.java:228-243` clears it already when the selected line is touched) and by
`SelectionActionApplier` calling the reflector itself (`ui/selection/SelectionActionApplier.java:103`).

### D2. The name and the home of `ElementSelection`

**Decision:** Structure B, with the name `ElementRangeInLine`.

- The record is renamed to `ElementRangeInLine` and moves to `songscribe.dom`. The name follows
  `dom/ElementInLine.java:26`, a line and one element. `LineElementRange` is not used, because it
  reads as a sibling of `dom/LineRange.java:32`.
- `Selection.Range.toElementSelection()` becomes `toElementRangeInLine()`. `single` keeps its name.
- Parameters and locals named `selection` at the five sites that are not selected are renamed to say
  what they are (`pair`, `candidate`, `range`).
- The `@param range` clause loses "the selected elements as the user chose them" and keeps the fact
  that the range is not widened over paired elements.
- `SelectionCache` and `SelectionCoordinator.getSelection()` keep their names. The name of
  `getSelection()` beside the type `Selection` belongs to step 3.

`ElementSelection(Line line, ElementRange range)` (`ui/selection/ElementSelection.java:32`) has the
Javadoc "A run of elements within a staff line, named by index". It holds no anchor and no state of
the selection. `ide_find_references` on the type in production files answers 59 usages.

It names two things:

- **what is selected**: `SelectionCoordinator.getSelection()` (`:404`),
  `Selection.Range.toElementSelection()` (`ui/selection/Selection.java:103`), the caches, and the
  readers of those;
- **a run that is not selected**: the pair of a note and its predecessor in
  `ui/MusicEditOperations.java:115`; the tie candidates that
  `ui/selection/RangeQueries.java:183-218` builds from an index
  (`tieCandidateWithPredecessor`, `tieCandidateEndingAt`); the last inserted element in
  `ui/SlideOperations.java:67` and `:87`.

`ui/playback/PlaybackController.java:102, 357, 367` imports `ui.selection` for it and reads only
`range().size()` and `startLocation()`.

**Structure A — keep the name and the package.**

- Pro: 54 of the 59 usages are of the selection, and `getSelection()` returns it.
- Con: at the five sites above a value typed `ElementSelection` is not selected, so
  `RangeQueries.tieCandidateWithPredecessor` returns a "selection" that the user did not make.

**Structure B — rename it to say what it is, a range of elements on one line, and move it to
`songscribe.dom`** beside `StaffElementRun.ElementRange`, whose components and whose
`ElementLocation` it is built from. `Selection.Range.toElementSelection()`,
`ElementSelection.single` and the parameters named `selection` at the five sites are renamed with
it. The name is not `LineRange`: `dom/LineRange.java:32` is a range of lines in a change report.
A name that is free: `LineElementRange`.

- Pro: one name at the selection and at the five other sites; `ui/playback`, `ui` and `ui/action`
  stop importing `ui.selection` for a value that has nothing of the selection.
- Con: none found in the code. No `dom` method takes the type: `Line` takes `ElementRange` or
  `EffectiveRange` (`dom/Line.java:593, 613`), so in `dom` it would have readers only in `ui`.

**Ruled out — dissolve it into `Selection.Range`.** `Range` requires an anchor inside the range
(`Selection.java:77-82`), which the five sites do not have, and a selected line reads as an
`ElementSelection` over every element (`SelectionCoordinator.java:404-411`) while its `Selection`
is a `Target`, not a `Range`.

Lean: B with the type left in `ui/selection`'s place only if the advisor finds a `dom` home wrong;
the rename is the part that the five sites need.

### D3. Which type owns "the selection is on the active line"

**Decision:** none of A, B or C as stated: one state field, and the selection carries its line.

- `Selection` gains `Line line()`. `Range` has it already. `Target` becomes
  `Target(Line line, HitTarget.Selectable target)`, and its Javadoc (`Selection.java:176-179`) is
  replaced: the line is the one that the target was selected on.
- `SelectionCoordinator` replaces the fields `activeLine` and `selected` with one field of a private
  sealed interface with three variants: `NoLine`, `ActiveLine(Line line)` and
  `Selected(Selection selection)`.
- `getActiveLine()` derives from it: null, `line`, or `selection.line()`.
- `setSelection` takes the new state. `clearActiveSelection()` maps `Selected` to
  `ActiveLine(selection.line())`.
- `select` becomes `select(Line, HitTarget.Selectable)`. Its one production caller holds the line
  (`ui/component/score/LineSelectionHandler.java:430-440`, `lc.getLine()`).
- `selectLyric` builds `Target(element.requireParentLine(), …)`.
- The patterns `Selection.Target(var target)` at `SelectionCoordinator.java:249` and `:257` gain the
  line component.
- The readers of `Range.line()` do not change.

A `Target` whose target is not on its line stays writable, as now. `revalidate` tests it with
`isLiveOn` (`SelectionCoordinator.java:337`). No sound type closes this, because
`HitTarget.StaffLine` and a tie across a line break have no single owning line.

`SelectionCoordinator` holds `@Nullable Line activeLine` (`:79`) and `@Nullable Selection selected`
(`:84`). The Javadoc of `selected` states "On `activeLine`". Three pairs are legal: nothing and no
line; a line and nothing selected; a line and a selection on it. Two are not: a selection with no
active line, and a `Range` whose `line()` is not the active line.

- `setSelection(@Nullable Line, @Nullable Selection)` (`:152`) is the one assignment, and accepts
  both illegal pairs.
- `select(HitTarget.Selectable)` (`:182-184`) passes `activeLine` as it stands, so with no active
  line it stores a selection with no line. Its Javadoc makes that the caller's precondition; the
  one caller meets it (`ui/component/score/LineSelectionHandler.java:423-440`).
- `repairSelection` returns for `line == null` with a target (`:337`), which is that illegal pair.
- `Selection.Range` carries its own line (`Selection.java:71`); `Selection.Target` carries none
  (`:180`), and its Javadoc gives the reason.

**Structure A — the coordinator owns it, with no new type.** Every public method that selects
names its line, so no caller can produce an illegal pair; step 3 decides the form
(`select(Line, HitTarget.Selectable)`, and `setSelection` split so that no signature takes a
selection with a nullable line).

- Pro: no caller-facing type changes; `Range.line()` keeps its readers
  (`ui/component/ScoreViewController.java:529, 541, 918`, `ui/component/ScoreInputHandler.java:321`,
  `ui/action/EditLyricAction.java:69`).
- Con: inside the class the pair is still two fields, and "the `Range`'s line is the active line"
  holds because three call sites pass the same line twice (`:164`, `:195`, `:370`), not because a
  type says so.

**Structure B — one field of a new sealed state type** in the coordinator:
nothing, `ActiveLine(Line)`, `Selected(Line, Selection)`.

- Pro: a selection with no line cannot be written, anywhere.
- Con: `Selected(lineA, Range(lineB, …))` can still be written, so it carries half of the invariant.
  To carry the other half, `Range` must lose its line, and then `Range.contains`, `singleElement`,
  `splicedFor` and the readers of `Range.line()` listed under A each need the line from another
  place.

**Structure C — every `Selection` carries its line**: `Target(Line, HitTarget.Selectable)`, and
`Selection.line()` on the interface. The coordinator holds `activeLine` only for "a line and
nothing selected".

- Pro: the line of a selection has one source for both shapes.
- Con: `activeLine` and `selected.line()` are then two sources for one fact whenever something is
  selected, which is the state that `Selection.Target`'s Javadoc (`Selection.java:176-179`) exists
  to prevent.

Lean: A. B and C each add a second place for the line and still leave one illegal pair writable.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### C1. One entry for "the song changed": `revalidate`

**Decision:** confirmed, with one change from D1: `revalidate` invalidates `contentCache` and
`applicabilityCache` only, then repairs. The reflection guard is not part of it, because
`ActionReflector` clears it in its own handler. `invalidateSelectionCaches()` stays package-private
for `SelectionActionApplier`.

`SelectionCoordinator` hears `SongDidChangeNotification` twice: `ScoreViewController.songDidChange`
calls `revalidate` at `ABOVE_HIGH` (`ui/component/ScoreViewController.java:123, 324-331`), and the
coordinator's own handler `songDidChangeInvalidateCaches` invalidates the caches at `HIGH`
(`SelectionCoordinator.java:581-584`).

Structure: `revalidate` invalidates the selection caches first, then repairs the selection. The
handler `songDidChangeInvalidateCaches`, the field `subscription` (`:95`) and its construction
(`:99`) are deleted. The coordinator is then no listener of the bus.

Evidence: `revalidate` already "must run ahead of every other reader of the selection for the
notification" (`:303-305`), and its caller states that the order is "program order within this one
method rather than … a second priority constant" (`ScoreViewController.java:326-330`). The caches
are keyed by line and index range (`ui/selection/SelectionCache.java:33-44`), which is what
`revalidate` splices.

The other structure, the handler as it is: `revalidate` announces a changed selection
(`:319-321`) one priority level before the caches are invalidated, so each reader of that
announcement that asks `isApplicableToSelection` or `selectionHasDurations` reads the caches
before the invalidation. No stale answer was found, because the announcement is made only when the
selection changed, and a changed selection has another key. The order of the two is held by two
priority constants in two classes.

### C2. `SelectionDragTracker` belongs to `LineSelectionHandler`, not to the coordinator

Structure: `SelectionDragTracker` moves to `songscribe.ui.component.score`, package-private. Each
`LineSelectionHandler` constructs one for itself, and the tracker ends that handler's drag.
`SelectionCoordinator.dragTracker` (`:86`) and `getDragTracker()` (`:572`) are deleted, with
`LineComponent.isDraggingSelection()` and `clearSelectionBand()`
(`ui/component/score/LineComponent.java:911-917`).

Evidence:

- The tracker "never changes the selection" (its Javadoc, `ui/selection/SelectionDragTracker.java:32-38`),
  and reads nothing of the coordinator.
- The coordinator only constructs it and hands it out. `ide_find_references` on
  `SelectionCoordinator#getDragTracker()` answers one usage,
  `ui/component/score/LineSelectionHandler.java:358`.
- `ui/selection` imports `ui.component.score.LineComponent` for it
  (`SelectionDragTracker.java:30`).
- Its `@Nullable LineComponent draggingLine` exists because one tracker serves every line. With one
  tracker for each handler the line is a constructor argument.
- `ide_find_references` on `LineComponent#isDraggingSelection()` and on
  `LineComponent#clearSelectionBand()` answers one usage each, both in the tracker (`:48-49`).
  They forward to `LineSelectionHandler.isDragging()` and `handleRelease()`, which a tracker in the
  same package calls itself.

The other structures: the tracker stays in the coordinator, with the cons that the three middle
bullets name. Folding its listener into `LineSelectionHandler` is equally sound; the class is kept
because its Javadoc holds the one fact about Swing that explains the listener.

### C3. `Selection` has three shapes, and `Target` wraps `HitTarget.Selectable`

**Decision:** `Selection` is `sealed` with three shapes, `Range`, `WholeLine` and `Target`, and no
hierarchy of kinds is added. D3 adds the line to `Target`, which changes nothing of this.

`Selection` is `sealed`, with `Range`, `WholeLine(Line)` and `Target(Line, HitTarget.Selectable)`.
What varies is the shape, and no hierarchy of selectable kinds is added in `ui/selection`. A whole
line is a shape of its own because it answers elements, as a `Range` does and no `Target` does.
`HitTarget.StaffLine` has no components, so the shape repeats none.

Evidence: `plans/design-pass-20a/record.md`, the last item of *Findings claimed*: each kind would
repeat the components of a `HitTarget` kind, with a conversion at each boundary
(`SelectionCoordinator.isSelected` passes the target through as it is).

### C4. `Selection.Range` owns "a range of more than one element never reaches the terminal"

**Decision:** confirmed: `Selection.Range` is the owner. Step 3 decides the form, which must cover
`Selection.Range.spliced` (`ui/selection/Selection.java:164-173`), because it constructs ranges
itself.

Structure: the owner is `Selection.Range`. Step 3 decides the form.

Evidence: the coordinator's Javadoc states that `Range` "does not enforce this, so code that passes
a new range to `setSelection` without `setRange` re-opens the hole" (`SelectionCoordinator.java:59-62`).
`Range` holds the line and the range that the rule is a function of (`Selection.java:71`), and it
constructs ranges itself in `spliced` (`:164-173`), past the clamp of `setRange` (`:187-196`).

The other structure, the coordinator as the owner as today: the record's public constructor builds
`Range(line, range, anchor)` with a range of several elements that ends on the terminal, and
`spliceElementRange` assigns a spliced range without the clamp (`SelectionCoordinator.java:370`).

### C5. What stays: the caller of a selecting method announces the change

**Decision:** confirmed for this and no further: the private assignment `setSelection` does not
announce. Whether each public selecting operation of the coordinator announces is not settled here.
It is a question of ownership for step 3, with the double post of `prepareSelection` and
`selectTarget` in the record's *Findings raised*.

`setSelection` repaints and does not post `MusicSelectionDidChangeNotification`; "each caller
handles its own notification" (`SelectionCoordinator.java:162`). Only `revalidate` announces
(`:319-321`), because it is a whole change in one call.

The other structure, `setSelection` announces every assignment: a drag assigns on each mouse move,
`activateLine` and then `selectRange` (`ui/component/score/LineSelectionHandler.java:526-537`), and
announces once at the release (`:410`). It would then post twice for each move, the first time
with nothing selected, for which `ActionReflector` restores the saved action states and then saves
them again (`ui/selection/ActionReflector.java:192-207`).
