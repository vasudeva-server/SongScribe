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
| 3 Unrepresentable states and placement | 🔄 | ⏳ | — | |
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

- **→ Step 2.** `BeamScoring` is one class of about 990 lines: a mutable pipeline
  (`computeStemInfos` → `computeUnquantedPositions` → `chooseBestConfiguration`) and six nested
  constant holders. Decide whether the unquanted-position stage and the quant-scoring stage are
  separate types. Stage state: `unquantedLeftY`, `unquantedRightY`, `musicalDy`, `stemIdealYs`,
  `stemShortestYs` (`BeamScoring.java:194-230`).
- **→ Step 3.** The call order is a hidden precondition: `computeUnquantedPositions` needs
  `computeStemInfos` to have run; the stem-info arrays and unquanted fields are non-final and zero
  until then (`BeamScoring.java:226-230, 324-328`). `dirSign` is an `int` ±1 that the caller derives
  from `stemDirection.isUp()` (`LayoutEngine.java:392`). `forcedFraction` is a raw 0–1 `double`.
  `chooseBestConfiguration` returns `@Nullable Candidate`, and `solve` falls back to the unquanted
  position when it is null (`BeamScoring.java:677, 917-929`).
- **→ Step 3 (placement).** `calcStemInfo(StemInput)`, `quantBound`, `withinQuantRange`, the
  `score*` methods, `staffLinesInBeamGaps` and `badSecondaryQuant` are package-private, but the only
  production caller uses `solve`, and no test references them.
- **→ Step 3.** `BeamScoring.java:359, 432, 470, 559` test `stemCount == 0`, `<= 1` or `<= 2` in
  private methods reached only after `solve` returns early for `stemCount < 2 || xSpan == 0.0`
  (`:908`); the `== 0` and `<= 1` tests are dead guards. `minimiseLeastSquares` (`:414`) tests
  `count == 0.0` on the same path.
- **→ Step 3.** The early return at `BeamScoring.java:908-911` gives a flat beam at the first stem's
  ideal Y, or 0.0 for no stems — a default. Whether a beam can have fewer than two members, or two
  members at one X, needs `dom/Beam.java`.
- **→ Step 3.** `LayoutEngine.java:343, 388-391, 409, 425` guard an empty `stemInputs`;
  `columnsByElement.require` (`:357`) adds every member, so the list is empty only when the beam has
  no members.
- **→ Step 3 (placement).** `ScorerLiterals.STAFF_LINE_STEP_SS = 1.0` (`BeamScoring.java:113`) and the
  literal `1.0` in `QuantOffsets.HANG_SS` (`:170`) may be the staff space that a `BeamMetrics` or
  `Staff` constant names. `SlopeDamping.FEASIBLE_POINT_INSET_SS` (`:131`) belongs to
  `shiftRegionToValid`, not to slope damping.
- **→ Step 4.** `BeamScoring.java:202-205` is a rejected-alternative comment; `:283, 321-322, 588,
  731-732` are section banners. `LayoutEngine.java:339` ("Members without a column are skipped") is
  false, because `require` throws. The `QuantOffsets` Javadoc (`:152-155`) says the offsets depend
  on font metrics loaded at run time; check it against `BeamMetrics.BEAM_THICKNESS_SS`. The Javadoc
  of the dead `calcStemInfo(StemInput)` (`:293-297`) holds port notes that the private overload
  needs.
- **→ Step 5.** The quant choice (`chooseBestConfiguration` and the scorers) is a real algorithm
  with a LilyPond reference.
- **→ Step 3.** Step 2 built D1, D2, C1, C2, C7 and the C12 deletions of `findings-2.md`. The owners
  that C3, C4, C5, C6 and C12 name still wait for their form: `StemInput` holds the head twice,
  the first stem's X is the caller's subtraction, `solve` takes `int dirSign` and a raw
  `forcedFraction`, and the non-empty input of `solve` has no type. The three slope scorers became
  private, because they take the private `UnquantedPosition`; the other scorers, `quantBound`,
  `withinQuantRange`, `staffLinesInBeamGaps` and `badSecondaryQuant` stay package-private for the
  placement decision.
- **→ Step 4/5.** No test class for `BeamScoring`; no contract on `solve` or the records beyond
  `@param`s.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
