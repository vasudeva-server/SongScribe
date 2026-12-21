# Design Pass — `layout`: `BeamScoring`

Run by `/design-pass 18b` — register row `18b`, *Beam positioning*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/layout/BeamScoring.java`. Tests: none — no test
class references `BeamScoring` (`ide_find_references` on `songscribe.layout.BeamScoring`: its one
caller is `LayoutEngine.calculateBeams`, `LayoutEngine.java:342,363,402`).

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, Beam positioning (`BeamScoring` and its nested types; no test class); nothing to order — it takes constants from `engraving` (`BeamMetrics`, `Staff`, `EngravingConstants`) and its one consumer is `LayoutEngine.calculateBeams`; no unowned state or operation. |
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

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

None: the register tags no item for pass 18b.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 4.** In `BeamScoring`: the comment above the parallel arrays (`// The per-stem inputs,
  unpacked into parallel arrays…`) argues a rejected alternative; the `// Ports of …`,
  `// Port of Beam_configuration + generate_quants.` and `// Ports of Beam_scoring_problem::score_*`
  lines are section banners. The `QuantOffsets` Javadoc says the offsets depend on font metrics
  loaded at run time; `BeamMetrics.BEAM_THICKNESS_SS` and `EngravingConstants.STAFF_LINE_THICKNESS_SS`
  may be compile-time constants, so check it. `solve` states only `@param`s: at least two stems,
  X strictly increasing, which `Beam.members()` and the horizontal spacing guarantee (D1 and D2 of
  `findings-3.md`).
- **→ Step 4/5.** No test class for `BeamScoring`. The quant choice (`chooseBestConfiguration` and
  the scorers) is a real algorithm with a LilyPond reference. `LayoutEngineTest` passed after
  step 3.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
