# Design pass 18b — Step 3 findings: unrepresentable states and placement of `BeamScoring`

Paths are relative to `src/main/java/songscribe/`. `BS` is `layout/BeamScoring.java`, and `LE` is
`layout/LayoutEngine.java`. Lines are those of the tree step 2 left (HEAD `8f7e07814`).

**Guards retired: 8** — C1, C2, C3, C4, C5 and C6 (`@Nullable` among them: C6), and D1's two tests.

**Types introduced to carry an invariant now checked at runtime: 0** — D2 refused `StemGroup`. C7 to
C16 reshape or move existing code and add none.

## Decisions

### D1. The `xSpan == 0.0` early return in `solve`, and the slope test at `LE:401`

**Decision:** (a). Two member columns cannot share an X: every gap's strut is at least
`MIN_COLUMN_GAP_SS` plus ink extents (`HorizontalSpacingCalculator.calculateMinimumColumnSpacingSs`,
`buildSpring`), and `SpringSpacer.compress` never goes below the strut (`LE:232-243`). Delete both
tests; `solve` states that the stems' X strictly increase. The Javadocs at `BS:309, 874` go.

`BS:878-881` returns a flat beam at the first stem's ideal Y when `xSpan == 0.0` (and, until C1 deletes
it, when `stemCount < 2`); `LE:401` tests `xSpanSs == 0.0` before it divides. Every later routine
(`BS:346-367, 407-448, 539-567, 737-752`) divides by `xSpan`. A beam's `xSpan` is zero only when its
first and last members' columns share an X. Callers that can produce that: none is shown. `Beam.spanning`
requires two non-grace members (`dom/Beam.java`, `MIN_MEMBERS = 2`), each a note
(`mayStandInside`), but no file named for this step says two columns of a line never share an X
(`guides/concepts/horizontal-spacing.md` is silent on it).

- **(a) Delete both tests; `solve` states the precondition that the stems' X strictly increase.**
  - Pro: no default answer exists for the impossible beam; `BS:874` ("short-circuit here, so no scorer
    needs a zero-span guard") goes with it.
  - Con: if two member columns ever shared an X, `slope` is `NaN`, `chooseBestConfiguration` keeps the
    first candidate (`BS:690`: `best == null`), and the beam is drawn at `NaN` geometry; nothing named
    shows that this cannot happen.
- **(b) Keep both tests.**
  - Pro: a zero-span beam is drawn flat, as before.
  - Con: the return is an arbitrary default, a flat beam at the first stem's ideal Y, for an input that
    no caller is shown to produce; `design.md` says this must never be written.

### D2. How the input of `solve` carries "at least two stems"

**Decision:** (b), with no throw. `StemGroup` retires no guard: `subList(1, size - 1)` assumes the same
two members. The owner is `Beam` (`dom/Beam.java:42-43`, `spanning`): the `Beam.members()` `@return`
is strengthened from "never empty" to at least `{@value #MIN_MEMBERS}`, and `solve` states the
precondition. C8 and C10 go to the `BeamScoring` constructor.

`solve` takes `List<StemInput>` (`BS:870`, `LE:395`). Nothing in the type says it holds two stems, and
`BS:247-249` and `BS:343-344` read `getFirst()`, `getLast()`, `stemXs[0]` and `stemXs[stemCount - 1]`.
`Beam.members()` promises "never empty" (`dom/Beam.java`), and `Beam.spanning` refuses fewer than two
non-grace members. The class cannot be reached with fewer than two (C1).

- **(a) A record `StemGroup(StemInput first, StemInput last, List<StemInput> between)`.** `solve`
  takes it with the `Direction`. The group owns the stem count, the first and last stem, and, with C8
  and C10, the origin of X and the forced fraction. `LE` builds it from `members.getFirst()`,
  `members.getLast()` and `members.subList(1, size - 1)`.
  - Pro: first and last exist by type; no `getFirst()` call can meet an empty list; the derived facts
    of the group (maximum beam count, forced fraction, X span) live in one type that both `BeamScoring`
    and `LE` read.
  - Con: `LE:345-374` builds its inputs in one loop that is also the source of the debug log; it must
    be split into first, last and between, and `subList(1, size - 1)` throws on a one-member beam,
    which is the same impossibility reported at a different line.
- **(b) `List<StemInput>` stays; `solve` states the precondition "at least two stems".**
  - Pro: `LE` keeps its loop; `BeamScoring` keeps its array fill (C9 of step 2).
  - Con: the invariant is a Javadoc clause that no type and no call checks; a one-member list reaches
    `xSpan == 0.0` and, under D1 (a), `NaN`.

If (a) is refused, C8 and C10 go to the `BeamScoring` constructor, as written there.

### D3. Where the beam's X span comes from at `LE:396, 401`

**Decision:** neither. `solve` returns a record of the left Y and the Y-up slope, with `dy / xSpan`
computed in `BeamScoring`, and `BeamPosition` becomes private. `calculateBeams` reads only the left Y
and the slope, and holds only the first column's X, so the span never leaves `BeamScoring`.

`LE:396` reads `stemInputs.getLast().xSs()` as the span, which holds only because the caller subtracted
the first column's X (`LE:363`). C8 makes `BeamScoring` measure X from the first stem, so `StemInput.xSs`
is absolute and that read gives the last X, not the span. `BeamScoring` computes the span itself
(`BS:247`), and `LE` needs it to turn `beamPosition.dy()` into a slope (`LE:401`).

- **(a) `LE` computes the span from its own columns**: the first and last members' column X, which it
  already reads for `BeamLine`'s origin (`LE:359, 410`).
  - Pro: no new type; `solve` still returns `BeamPosition`.
  - Con: the span is computed twice, once in `BeamScoring` and once in `LE`, from the same two columns.
- **(b) `solve` returns the position and the span in one record, `SolvedBeam(BeamPosition position,
  double xSpanSs)`.**
  - Pro: the span exists once, and `LE` cannot pair a position with the wrong span.
  - Con: a record whose one consumer reads two fields at one place (`LE:396-401`); the second
    field is a value `LE` can already read.

## Confirmations

**Decision:** confirmed as written, except C6, C7 and C13, which carry their own line.

### C1. Dead guard: `stemCount < 2` in `solve` (`BS:878`)

Delete the `stemCount < 2` operand. No caller produces a one-stem group: the one caller is
`LE:395`, and a `Beam` holds at least two non-grace notes (`dom/Beam.java`, `Beam.spanning`
refuses `joined.size() < MIN_MEMBERS`; `Beam.members()` is every non-grace note in the span,
`joinsWithinSpan`). The `xSpan == 0.0` operand is D1's. Also delete the `stemIdealYs[0]` default that
the `stemCount < 2` case needed only for itself, unless D1 keeps the test.

### C2. Dead guard: `stemCount <= 1` in `slopeDamping` (`BS:408`)

Delete it. `slopeDamping` is reached only from `computeUnquantedPosition`, which `solve` calls after the
`xSpan` test; a group of fewer than two stems cannot reach it (C1).

### C3. Dead guard: `count == 0.0 || den == 0.0` in `minimiseLeastSquares` (`BS:390-392`)

Delete the test and its `LeastSquaresFit(0.0, …)` result. `count == stemCount ≥ 2`. `den = count·Σx² − (Σx)²` is
`count²` times the variance of the stem X; it is zero only when every stem has the same X, and
`minimiseLeastSquares` is reached only when `xSpan != 0.0`, so the first and last X differ and `den > 0`.

### C4. Redundant branch: `dy == 0.0` in `setMinimumDy` (`BS:399-401`)

Delete it. For `dy == 0.0` the result of the next line is `Math.signum(0.0) * …`, which is `0.0` (and
`-0.0` for `-0.0`, which compares equal to `0.0` everywhere the result is read: `BS:364`, `BS:437`).

### C5. Dead operand: `damping + concaveness != 0.0` in `slopeDamping` (`BS:434`)

Delete that operand; `damping != 0.0` stays (it is the forced-flat case, C9). `damping` is `1.0` when the
operand is evaluated, and `concaveness` is never negative: `calcConcaveness` returns `0.0`,
`CONCAVE_FORCE_FLAT`, or `calcPositionsConcaveness`, a sum of `Math.max(…, 0.0)` divided by positive
numbers (`BS:520-531`). The sum is at least `1.0`.

### C6. `chooseBestConfiguration` is total: retire its `@Nullable` (`BS:652-653`)

**Decision:** as written, except the local accumulator: the fallback in `solve` and the
`if (best != null)` go, and one `if (best == null) throw RuntimeError.exit(...)` after the loop
stands for the proof, as *Reacting to null* in `null-handling.md` states. The return is non-null.

`chooseBestConfiguration` returns `Candidate`, and `solve` loses the `best == null` branch with its
`LOG.debug` and the `unquanted.position()` fallback (`BS:886-899`), and `chooseBestConfiguration` loses
the `if (best != null)` before `logChoice` (`BS:702`). The local `Candidate best = null` stays as the
loop's accumulator, not a contract.

Why no caller can reach null: the unquanted position satisfies the stem-length bound at every stem
(`shiftRegionToValid`, `BS:539-567`), so at each edge it lies at least `minimumLengthSs` from the head,
away from the notehead, where `minimumLengthSs` is `2.24`, `2.30` or `3.11` ss for a maximum beam count of
1, 2 or 3 (`BS:265-267`, with `BEAM_THICKNESS_SS = 0.48`, `BEAM_TRANSLATION_SS = 0.81`). The edge's quant
bound is only `widen` from the head, `0.74`, `1.55` or `2.36` ss for an edge count of 1, 2 or 3 and no
more than the maximum (`BS:620-625`). The candidate offsets run from `-2` to `1.81` around
`(int) unquanted` (`BS:632-646`), a base within 1 of the unquanted Y. So on each edge an offset exists
that puts the candidate on the right side of the bound, and the double loop is never empty.

The alternative, keeping the fallback, has this con: it returns the unquanted position, a value no scorer
chose, for a case that cannot happen.

### C7. `StemInput` holds the head once (`BS:168`)

**Decision:** as written, with `headYUpSs()` calling `Staff.halfSpacesToSs(headHalfPos)`
(`engraving/Staff.java:50`).

`StemInput(double xSs, double headYUpSs, int headHalfPos, int beamCount)` becomes
`StemInput(double xSs, int headHalfPos, int beamCount, boolean forced)` (forced: C10), with
`headYUpSs()` as a method that returns `headHalfPos * Staff.HALF_SPACE_SS`. `LE:364-365` passes
`-getStaffPosition().value()` only. `BS:241` reads `stem.headYUpSs()`.

Ruled out: holding a `StaffPosition`. `StaffPosition.MIN` and `MAX` are not symmetric
(`StaffPosition.toSs` Javadoc), so the Y-up negation that C11 of step 2's findings leaves with the caller cannot
be a `StaffPosition`.

### C8. `BeamScoring` measures X from the first stem (`BS:240, 247`)

`StemInput.xSs` carries the column's X as `LE` has it (`LE:363` passes `column.getXSs()` unmeasured), and the
constructor stores `stemXs[i] = stem.xSs() - first.xSs()`; `xSpan` is `stemXs[stemCount - 1]`. The
`firstColumnXSs` variable and the `stemInputs.isEmpty()` test at `LE:342, 358-360` go: `LE` reads the first
member's column before the loop, for `BeamLine`'s origin (`LE:410`). The `@param xSs … relative to the first
stem` (`BS:164`) goes with the convention.

Under D2 (a) the `StemGroup` owns this, and `LE` passes absolute X to it. The span that `LE` needs is D3's.

### C9. `calcConcaveness` and the forced-flat branch stay (`BS:451`, `BS:434`)

`if (stemCount <= 2) return 0.0` stays: a two-note beam is the minimum (`MIN_MEMBERS = 2`) and
`isConcaveSingleNotes` reads `positions[1..last-1]`. `damping != 0.0` in `slopeDamping` stays: it is the
forced-flat case of LilyPond's `slope_damping`, reached when `concaveness >= CONCAVE_FORCE_FLAT`.

### C10. Forced stems: `StemInput` carries the fact, `BeamScoring` derives the fraction

`StemInput` gains `boolean forced`, which `LE:349-355` sets from its existing rule. `BeamScoring`'s
constructor counts the forced stems and sets `forcedFraction = forcedCount / stemCount` (`BS:273`); `solve`
and the constructor no longer take `double forcedFraction`. `LE:343, 353, 386` and the `forcedStemCount`
in the log at `LE:381-382` go; `logInputs` (`BS:904`) already logs `forcedFraction`.

A `boolean`, not an enum: it is a fact of the stem with two values, not a mode that a parameter selects,
so `.claude/rules/java.md` (*Boolean "type" parameters*) does not apply.

### C11. `solve` takes the `Direction`

`solve(List<StemInput>, Direction)`, and the constructor sets `dirSign = direction.sign()`; the `int dirSign`
field stays final and private, because the arithmetic multiplies by it at ten sites
(`BS:289, 550-556, 565, 624-628, 746-748, 817-820, 843-855`). `LE:385` goes; `LE:400` reads
`stemDirection.sign()` (`dom/Direction.java`: `this == UP ? 1 : -1`). `logInputs` (`BS:912`) logs the
`Direction`.

### C12. `shrinkExtraWeight`'s `factor` parameter is dead (`BS:712`)

Both callers pass `ScorerLiterals.SHRINK_EXTRA_WEIGHT_FACTOR` (`BS:748, 777`), and the two adjacent
`double` parameters can be transposed without a compile error. The method takes `x` only and reads the
constant.

### C13. `Staff` owns the line spacing

**Decision:** as written, with `Staff.LINE_SPACING_SS = 2 * HALF_SPACE_SS`.

`Staff.LINE_SPACING_SS = STAFF_HEIGHT_SS / 4.0` (the distance between two staff lines, 1.0). It replaces
`ScorerLiterals.STAFF_LINE_STEP_SS` (`BS:113`; read at `BS:270, 827`, `ide_find_references` answered 2
usages), the literal `1.0` in `QuantOffsets.HANG_SS` (`BS:155`), and `BeamMetrics.STAFF_SPACE_SS`
(`engraving/BeamMetrics.java:33`, private, the same value). `Staff` holds the other two staff-geometry
constants of the same unit (`STAFF_HEIGHT_SS`, `HALF_SPACE_SS`).

Ruled out: leaving `STAFF_LINE_STEP_SS` in `ScorerLiterals`. It is not a LilyPond literal inside a
scorer (`BS:96`); it is the staff's own geometry, and `BeamMetrics` already holds a private copy.

### C14. `FEASIBLE_POINT_INSET_SS` leaves `SlopeDamping` (`BS:127-131`)

It becomes a private constant of `BeamScoring`, beside its one reader `shiftRegionToValid` (`BS:565`;
`ide_find_references` answered 1 usage). It is LilyPond's `point_in_interval` step, not a slope-damping
value. A constant read by one method does not need a holder, and C8 of step 2 keeps a holder only where it
names a LilyPond source for several constants.

### C15. Members read only inside `BeamScoring` become private

`ide_search_text` for `BeamScoring` answered only `LE:341, 362, 395` outside the class, which use
`StemInput` and `solve`. Package-private and used only inside: the constructor (`BS:225`),
`quantBound` (`BS:620`; `ide_find_references` answered 2 usages, both in `chooseBestConfiguration`),
`withinQuantRange` (`BS:627`), `scoreStemLengths` (`BS:737`; 1 usage, `demeritsOf`),
`scoreHorizontalInterQuants` (`BS:781`), `scoreForbiddenQuants` (`BS:798`), `staffLinesInBeamGaps`
(`BS:813`), `badSecondaryQuant` (`BS:841`), and the nested `StemInfo` (`BS:171`). All become `private`.

### C16. The five constant holders become private

`GrobDefaults`, `QuantParameters`, `ScorerLiterals`, `SlopeDamping` and `QuantOffsets` (`BS:57-159`) are
package-private `static final class`es read only inside `BeamScoring` (the search of C15). They become
`private`, and so do their members that are not already, so that a test or a second class cannot take
a LilyPond literal for the engraving's own constant.

### C17. Stays: `StemInput`'s adjacent `int` components

After C7, `headHalfPos` and `beamCount` are adjacent `int`s. They stay: `StemInput` is the parameter
object that `.claude/rules/java.md` asks for, with one construction site (`LE:362`), and a wrapper for
`beamCount` would have to be created and unwrapped at that one site against `ElementType.beamCount()`,
which returns `int` project-wide.

### C18. Stays: the conditionals of the LilyPond port

These are domain logic, not guards, and each is reached: `idealRight - idealLeft == 0.0`,
`idealLeft == 0.0 && stemCount == 2 && chordDy != 0.0` (`BS:346, 352`; equal-height or middle-line ends
happen), `dy != 0.0` in `calcPositionsConcaveness` (`BS:528`; two equal outer notes), `dy != 0.0` in
`scoreHorizontalInterQuants` (`BS:784`), and `edgeBeamCount >= 2` and `>= 3` in the scorers
(`BS:805, 847, 854`).

### C19. Stays: `@Nullable Candidate bestFlat` and the `logChoice` parameter (`BS:665, 934`)

Honestly partial: `bestFlat` is the lowest-demerit candidate with `|dy| < BEAM_EPS`, and a beam with no
flat candidate in range has none. It is logging only; the parameter's Javadoc states what null means.
