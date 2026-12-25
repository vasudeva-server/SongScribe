# Design Pass — `ui/selection`: `Selection`, `SelectionCoordinator`, `SelectionCache`; `dom`: `ElementRangeInLine`; `ui/component/score`: `SelectionDragTracker`

Run by `/design-pass 20a` — register row `20a`, *Selection*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production:

- `src/main/java/songscribe/ui/selection/Selection.java`
- `src/main/java/songscribe/dom/ElementRangeInLine.java`
- `src/main/java/songscribe/ui/selection/SelectionCoordinator.java`
- `src/main/java/songscribe/ui/selection/SelectionCache.java`
- `src/main/java/songscribe/ui/component/score/SelectionDragTracker.java`

Tests:

- `src/test/java/songscribe/ui/selection/SelectionCoordinatorTest.java`
- `src/test/java/songscribe/ui/selection/SelectionTest.java`
- `src/test/java/songscribe/e2e/SelectAllElementsTest.java`
- `src/test/java/songscribe/e2e/StaffHeaderPointerTest.java`, only its cases of a drag selection

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | Review complete, 56 findings fixed, 3 declined, no workaround. *Changed:* a whole line is a third shape of `Selection` (`HitTarget.StaffLine` is not `Selectable`); a mouse press and the rubber band have one value each; one query each for the lyric that a selection edits and for the notes that accept a stem direction; stems turn in whole stem groups. *Advisor:* the third shape; the closure of the stem groups, so a flip of a note tied into a beam turns the whole beam (tell the user in the report); 57 to 59 declined (`invalidateReflectionGuard` has no missing duty, `Range.range()` keeps its name, the check in `isSelected` is live). *For step 8:* new or changed e2e tests, not run: `SelectionActionStatesTest`, `ClickGestureTest` (Shift late in a click), `SelectAllElementsTest`, `StaffHeaderPointerTest`; new helper in `AppDriver`. No unit test was run after the fixes. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed.

- `Selection.Range.splicedFor` (`ui/selection/Selection.java:120`) is an exhaustive
  switch over `Mutation` with no `default` arm. A new mutation that moves element indices compiles
  there only after the selection pass decides how it splices.
- `ui/selection/SelectionCoordinatorTest` and `e2e/SelectAllElementsTest` were added
  by pass 14c. Pass 18d added the cases of the redraw and of a line that moves to
  `SelectionCoordinatorTest`. The other cases are untriaged: their subject is the selection.
- `SelectionCoordinator.spliceElementRange` (`ui/selection/SelectionCoordinator.java:349`)
  folds the selected range over `notification.getBatch().mutations()` with
  `Selection.Range.splicedFor(Mutation)` by hand. A `Range.splicedFor(MutationBatch)` would own the
  fold, including the end-of-range backstop the method's Javadoc keeps. It belongs on `Range`,
  which this pass owns, and not on `MutationBatch`, which would then depend on `ui/selection`.
- `e2e/StaffHeaderPointerTest` was added by pass 18h and is untriaged: its subject is
  the preview, a pending paste and a drag over the staff header. This pass triages the drag only. The
  item stays in `carry-forward.md` for passes 25r and 25s.
- `hit/HitTarget` is the one name of a thing on a staff line,
  for a click and for the selection. `Selection.Target` stores its `Selectable` part, and
  `Selectable.isLiveOn` stays on the target. Do not add a second hierarchy in `ui/selection`: each kind
  would repeat the components of a `HitTarget` kind, with a conversion at each boundary. The five span
  kinds (`Hairpin`, `Ending`, `Beam`, `Trill`, `Tuplet`) and the four kinds that name a place on an
  element (`Lyric`, `Slide`, `Articulation`, `Attachment`) have no common supertype below `Selectable`, so
  that a new kind does not compile until each consumer decides what to do with it. What a press, a
  double-click or Delete does stays a switch at the consumer, because `hit` imports no UI type.
  `Slide.requireSlide` and `Attachment.requireAttachment` hold the one throw for a target whose occupant is
  gone; a consumer writes none. The item stays in `carry-forward.md` for the other passes that it names.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Pass 20c.** `SelectionActionApplier.apply` invalidates the selection caches and the reflection
  guard inside its bracket, and the `SongDidChangeNotification` of the same edit does both again.
  `ActionReflector` also clears its guard on every such notification, while
  `songDidChangeReflectSelection` clears it only when the selected line is touched. Nobody has
  checked whether the unconditional clear is redundant.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
