# Design pass 18b — Step 2 findings: class design of `BeamScoring`

Paths are relative to `src/main/java/songscribe/`. `BS` is `layout/BeamScoring.java`, and `LE` is
`layout/LayoutEngine.java`.

## Decisions

### D1. How a candidate beam position travels through the scorers

A beam position — the Y at the left stem and the Y at the right stem — has the type `BeamPosition`
(`BS:192`), but only `solve` returns it. Everywhere else it is two adjacent `double`s: the six scorers
and `score` each take `(double leftY, double rightY)` (`BS:742, 771, 787, 802, 807, 814, 829`),
`Candidate` holds `leftY, rightY` (`BS:633`), and the unquanted position is the fields
`unquantedLeftY`, `unquantedRightY` (`BS:228-229`). `rightY - leftY` is written at `BS:342, 456, 563,
636, 788, 789, 804, 808, 809, 815, 830`.

- **(a) One type for the pair.** The scorers take a `BeamPosition`; `Candidate` and the unquanted
  position (C1) each hold one; `dy()` moves from `Candidate` (`BS:635`) to `BeamPosition`.
  - Pro: a call cannot transpose left and right, and the `dy` expression has one home.
  - Con: `chooseBestConfiguration` builds one `BeamPosition` for each in-range pair, up to 256 for a
    beam (16 offsets on each side, `BS:658, 692-699`), where it now allocates only when a candidate
    improves on the best (`BS:712-714`). The cost is not measured.
- **(b) The pair stays two `double`s inside the class.** `BeamPosition` stays the result type only.
  - Pro: no allocation in the candidate loop.
  - Con: seven signatures take two adjacent `double`s that a call can transpose with no compile
    error, which `.claude/rules/java.md` (*Signature Rules for Contracts*) forbids; a transposed
    call inverts the sign of the slope that `scoreSlopeDirection` judges (`BS:788-791`).

**Decision:** (a). The scorers, `Candidate` and `UnquantedPosition` take or hold a `BeamPosition`,
and `dy()` lives on `BeamPosition`; `LE:410` reads it too. The allocation con names no consequence:
each pair already runs per-stem and staff-line loops (`BS:774-781, 845-865`).

### D2. One list of the six scorers

`score` (`BS:742-750`) and `breakdownOf` (`BS:752-764`) each list the same six scorers.
`Candidate.initial` (`BS:633`) exists only so that `breakdownOf` can score the candidate again for the
log (`BS:756`). `Demerits.total()` (`BS:600`) is dead: `ide_find_references` on
`songscribe.layout.BeamScoring.Demerits#total` answered 0 usages.

- **(a) `Demerits` is the score.** One method builds the `Demerits` of a position; `Candidate` holds
  the position and its `Demerits`; the comparison at `BS:712` reads `total()`. `score`,
  `Candidate.initial` and `Candidate.demerits` go.
  - Pro: the scorer list exists once, and the logged breakdown is the value that was compared.
  - Con: one `Demerits` is allocated for each in-range pair, up to 256 for a beam, where `score`
    now returns a `double`. The cost is not measured.
- **(b) The total and the breakdown stay separate.** `score` and `breakdownOf` stay, and the dead
  `Demerits.total()` is deleted.
  - Pro: no allocation in the candidate loop.
  - Con: the scorer list is written twice. A scorer added to `score` and not to `breakdownOf` makes
    the logged breakdown disagree with the total that chose the winner, and nothing reports it.

**Decision:** (a). One method builds the `Demerits` of a position; `Candidate` holds the position and
its `Demerits`, and the comparison reads `total()`. `Demerits.total()` sums in the order `score` does
(`BS:601-607`, `BS:743-749`), so the winner does not change.

## Confirmations

**Decision:** confirmed as written, except C1 and C12, which carry their own line.

### C1. One type for both stages; the unquanted position becomes a value

**Decision:** as written, with `UnquantedPosition` holding a `BeamPosition` and `musicalDy` (D1).

The unquanted position is a concept with no type: three mutable fields, `unquantedLeftY`,
`unquantedRightY` and `musicalDy` (`BS:228-230`), written by `leastSquaresPositions`, `slopeDamping`
and `shiftRegionToValid` (`BS:358, 431, 558`) and read by `chooseBestConfiguration`,
`scoreSlopeDirection`, `scoreSlopeMusical` and `scoreSlopeIdeal` (`BS:684-685, 789, 804, 808`).

Structure:

- A private record `UnquantedPosition` holds the position and `musicalDy`. Each of the three
  sub-stages returns one instead of writing fields; `slopeDamping` and `shiftRegionToValid` take the
  one before. `computeUnquantedPositions` returns the last.
- `chooseBestConfiguration` and the three slope scorers take the `UnquantedPosition` as a parameter.
- The constructor fills `stemIdealYs` and `stemShortestYs`; `computeStemInfos` (`BS:285`) dissolves
  into it. Every field of `BeamScoring` is then final and set at construction, and `BeamScoring`
  stays one type: the scoring problem of one beam group, as `Beam_scoring_problem` is.
- `StemInfo` (`BS:186`) stays as the return pair of the private `calcStemInfo`.

Ruled out:

- **The fields stay mutable.** A scorer called before `computeUnquantedPositions` reads 0 for all
  three and returns a plausible score; `BS:324-326` states the order as a precondition only.
- **A second type for the quant stage, holding the group and the unquanted position.** The scorers
  read `stemXs`, `stemIdealYs`, `stemShortestYs`, `xSpan`, `dirSign`, `edgeBeamCountLeft`,
  `edgeBeamCountRight` and `extraDemerit` (`BS:771-890`), and the first stage reads the first five
  of them too (`BS:363-364, 402-404, 457, 568-577`). The second type would own no state but the
  `UnquantedPosition`, and would read every private field of the first.

### C2. Dead member: `calcStemInfo(StemInput)`

`BS:298`. `ide_find_references` on `songscribe.layout.BeamScoring#calcStemInfo(StemInput)` answered 0
usages. Delete it; the private `calcStemInfo(double)` (`BS:302`) is the one that is called (`BS:287`).

### C3. `StemInput` holds the head position twice

`StemInput.headYUpSs` and `StemInput.headHalfPos` (`BS:183`) are one value in two units. The caller
builds them from the same `StaffPosition`: `-getStaffPosition().toSs()` and
`-getStaffPosition().value()` (`LE:365-366`), and `StaffPosition.toSs()` is
`value * Staff.HALF_SPACE_SS` (`engraving/StaffPosition.java`, `jet_brains_find_symbol
StaffPosition/toSs`). A `StemInput` can be built with two values that disagree, and then the
concaveness test (`BS:474, 488`) and the stem lengths (`BS:304`) describe different heads.

Structure: `StemInput` owns the invariant. It holds `headHalfPos` only, and answers the Y in staff
spaces from it. Step 3 settles the form.

### C4. `BeamScoring` owns the X origin

`scoreStemLengths` interpolates as though the first stem is at X = 0
(`rightY * stemX / xSpan + leftY * (xSpan - stemX) / xSpan`, `BS:776`), and so does
`shiftRegionToValid` (`BS:568-571`); `xSpan` is computed as last minus first (`BS:254`). The origin
holds only because the caller subtracts the first column's X (`LE:359-364`) and the `@param` asks for
it (`BS:179`). A caller that passes absolute X gets a wrong interpolation and no error.

Structure: the `BeamScoring` constructor owns the invariant: it measures each stem's X from the first
stem. `LE:405` reads the span from the last `StemInput` on the same convention, so it changes with
the form. Step 3 settles the form.

### C5. `Direction` owns the stem direction that `solve` takes

`solve` takes `int dirSign` documented as +1 or -1 (`BS:895, 899`). The caller writes
`stemDirection.isUp() ? 1 : -1` (`LE:392`), which is the body of `Direction.sign()`
(`dom/Direction.java`, `jet_brains_find_symbol Direction/sign`: `this == UP ? 1 : -1`).

Structure: `solve` takes the `Direction` that `Beam.direction()` returns (`LE:335`), and
`BeamScoring` reads `sign()` from it. A value other than ±1 cannot then reach the class, and the
copy of `sign()` at `LE:392` goes; `LE:407` reads `sign()` too. Step 3 settles the form.

### C6. `BeamScoring` owns the forced fraction

`forcedFraction` is a raw 0–1 `double` (`BS:896-899`) that the caller computes as
`forcedStemCount / memberCount` (`LE:344-355, 393`). Its numerator is a fact about each stem and its
denominator is the stem count, both of which `BeamScoring` already receives one stem at a time; it is
LilyPond's `forced_stem_count / stem_count` in `Beam::calc_stem_shorten`, which `BS:279-280` ports.

Structure: `StemInput` carries whether its stem is forced, and `BeamScoring` derives the fraction, so
no value outside 0–1 can be passed. The rule for *forced* (`LE:349-355`) stays with the caller, which
holds the notes. Step 3 settles the form.

### C7. `RendererGeometry` dissolves

`RendererGeometry` (`BS:137-150`) holds four aliases and nothing else: `STAFF_RADIUS_SS =
Staff.STAFF_HALF_SS`, `BEAM_THICKNESS_SS = BeamMetrics.BEAM_THICKNESS_SS`, `BEAM_TRANSLATION_SS =
BeamMetrics.BEAM_TRANSLATION_SS`, `STAFF_LINE_THICKNESS_SS =
EngravingConstants.STAFF_LINE_THICKNESS_SS`. Each constant then has two names; the class already
reads `BeamMetrics` directly at `BS:264`, and its caller reads `BeamMetrics.BEAM_THICKNESS_SS` for
the same thickness at `LE:407`.

Structure: delete `RendererGeometry`, and use the `engraving` constants at each use. Keeping it has
this con: a reader of `RendererGeometry.BEAM_THICKNESS_SS` and of `BeamMetrics.BEAM_THICKNESS_SS`
cannot tell from the names that they are one value.

### C8. Stays: the five other constant holders

`GrobDefaults`, `QuantParameters`, `ScorerLiterals`, `SlopeDamping` and `QuantOffsets`
(`BS:57-135, 156-174`) stay as nested holders. Each names the LilyPond source of its values
(`define-grobs.scm`, `Beam_quant_parameters::fill`, bare literals in the scorers, `slope_damping`,
the quant positions), which a flat list of constants on `BeamScoring` would need a banner comment to
say.

### C9. Stays: the stems as parallel arrays

`stemXs`, `stemHeadYs`, `stemHeadHalfPositions`, `stemIdealYs` and `stemShortestYs`
(`BS:208-210, 226-227`) stay arrays, and no private per-stem record replaces them. All five are
private, final, sized by the one `stemCount` (`BS:236-241`) and, after C1, filled in the one
constructor loop, so nothing can make them disagree; `isConcaveSingleNotes` and
`calcPositionsConcaveness` take the half-position array whole (`BS:474, 488`). After C3,
`stemHeadYs` is derived in that loop.

### C10. Stays: no type per stem direction

The direction varies, and the class multiplies by `dirSign` or branches on it (`BS:304, 314,
572-577, 583, 648, 652, 778-780, 846-849, 872-873`). No up and down subtypes or strategy are
introduced: each branch is one comparison or one constant that mirrors LilyPond's `my_dir`
arithmetic, and no branch holds behavior of its own.

### C11. Stays: the Y-up and Y-down conversion is the caller's

`BeamScoring` works in Y-up scoring space for input and output (`BS:39-40, 176-192`), and
`LayoutEngine.calculateBeams` negates on the way in (`LE:365-366`) and on the way out, where it also
moves from the beam's center to its outer edge and computes the Y-down slope (`LE:407-410`).
`BeamPosition` stays in scoring space. The alternative — `BeamScoring` takes Y-down values and
returns a `LayoutResult.BeamLine` — has this con: the class would hold values in both conventions,
and every ported formula between `BS:302` and `BS:890` is written against Y-up.

### C12. `BeamScoring` owns the non-empty group; step 3 settles it

**Decision:** the caller cannot produce an empty group, so the empty-group guards are dead and are
deleted now. `Beam.members()` promises never empty, and `Beam.spanning` refuses fewer than
`MIN_MEMBERS` (`dom/Beam.java:113`); `LE:357` uses `require`, so `stemInputs.size() == memberCount ≥
1`. Delete the empty tests at `BS:254-256, 359, 559`, the `0.0` default at `BS:909`, and the empty
guards at `LE:391, 425`. `stemCount < 2` (`BS:908`) stays. Step 3 chooses the form that makes the
input of `solve` non-empty by type.

No type carries "at least one stem". The constructor, `leastSquaresPositions`, `shiftRegionToValid`
and `solve` each test `stemCount == 0` (`BS:254-256, 359, 559, 909`), and the one caller calls `solve`
only when `stemInputs` is not empty (`LE:391-402`). The owner is the input that `solve` accepts.
Whether `Beam.members()` already promises a minimum count is not stated in the named files, so step 3
reads `dom/Beam.java` for it before it chooses the form.
