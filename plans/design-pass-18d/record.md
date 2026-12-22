# Design Pass — `hit`

Run by `/design-pass 18d` — register row `18d`, *Hit vocabulary*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/hit/HitPriority.java`
- `src/main/java/songscribe/hit/HitRegion.java`
- `src/main/java/songscribe/hit/HitRegistry.java`
- `src/main/java/songscribe/hit/HitTarget.java`
- `src/main/java/songscribe/hit/package-info.java`

Tests:

- `src/test/java/songscribe/hit/HitTargetLivenessTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

- **→ Step 5.** `hit/HitTargetLivenessTest` was changed by pass 13 and is untriaged: its cases
  write each decoration through `Line.write` on a song whose rules keep it, and check liveness
  across the undo of an edit in place of a snapshot copy. It imports no `layout` type.

## Findings raised

- **→ Step 4.** `hit/package-info.java:5` says that the package depends only on `songscribe.dom`, but
  `HitTarget` imports `songscribe.error.RuntimeError`, which stays. Correct the sentence.
- **→ Step 4.** Step 3 added `Tie.isTied`, `Line.draws`, `HitTarget.Slide.requireSlide` and
  `HitTarget.ofSlide`, and changed the parameter of `HitRegistry.hitTest` to a `Point2D.Double`. Check
  their Javadocs, and the paragraph on coordinates of `HitRegistry`.
- **→ Step 4.** `HitTarget.java:59` calls `Element` "a note head", but it holds any `StaffElement`.
  The Javadoc of `HitTarget` says "a click can address", but renderers also build targets as
  selection keys.
- **→ Step 5.** `HitRegistry.regions()` (`HitRegistry.java:94`) is read only by
  `LayoutResult.toString` (`LayoutResult.java:432`) and the e2e `HitRegionDriver.java:90`. After step 2,
  `HitRegion` and `shapeSs` are public for e2e alone. `HitPriority`, `rank()` and
  `HitRegion.priority()` have no reader outside `hit`.
- **→ Step 5.** `Tie.isTied` and `Line.draws` are new and have no test. `HitRegistry.hitTest` has none
  for its order of priority and area. Judge each against the testing floor.
- **→ Pass 18m.** `LayoutResult.java:113` uses `HitRegistry.EMPTY` as a placeholder until
  `withHitRegistry` attaches the registry. `getHitRegistry` (`:213`) promises `EMPTY` for a line with
  nothing clickable, which cannot occur, because `HitRegionBuilder.addStaffLine` always adds a region.
  Without the placeholder, `HitRegistry.EMPTY` has no reader: delete it.
- **→ Pass 18p.** `HitRegionBuilder.build` (`HitRegionBuilder.java:66`) makes the same promise.
- **→ Pass 20.** `SelectionCoordinator.isSelected` (`SelectionCoordinator.java:297`) has an arm for
  `Tie` that throws `AssertionError`.

## Domain promises decided
