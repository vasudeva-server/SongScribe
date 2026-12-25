# Design Pass 18j — Findings of Step 3, Unrepresentable States and Placement

Paths are relative to `src/main/java/songscribe/layout/`. Line numbers are those of the file.

**Guards retired: 14, of which `@Nullable`: 7.** C1: the `@Nullable` array of `SpringSolveResult`.
C2: the throw of `SpringSpacer.compress`. C3: the throw of `raiseYieldingRoom`. C4: the floor of the
terminal's X. C6: the `@Nullable` cautionary of `trailingReservationSs`,
`glyphTrailingReservationSs`, `buildSprings`, `buildLiftedSprings` and `buildIdealSprings`. C17: the
throw of `nudgeOf` and `Nudge.heldBackBy`. C18: the three guards of `hasRoomForSlides`.

**Types introduced to carry an invariant: 2.** C1: the sealed cases of `SpringSolveResult`. C15:
`SprungGap`.

## Decisions

None.

## Confirmations

**Decision:** Each entry is confirmed as written, except the entries that carry their own line.

### C1. `SpringSolveResult` is a sealed interface: `Solved(double[] gapLengthsSs)` and `Infeasible`

**Structure.** Each reader matches the case. `LineSolution.staffFit` and
`LineSolution.gapLengthsSs` switch on it, and `solveLine` pins only in the `Solved` case.
`isInfeasible()` and the two factories are deleted.

**Evidence.** `double @Nullable [] gapLengthsSs` stands behind `isInfeasible()`
(`SpringSolveResult.java:31-51`), and three readers test the null instead
(`HorizontalSpacingCalculator.java:394`, `:585`, `:615`).

**Ruled out.** *`solve` returns `@Nullable double[]`.* The type then does not say that null means
that the chain overflows.

### C2. Defect: `SpringSpacer.compress` can throw on a span that holds every floor

**Decision:** Build the structure below. On the pass where every gap is clamped, `freeWeight` is 0 or
a rounding residue, so `unitLevelSs` is infinite or NaN. Only `worstViolator` and the loop that fills
the free gaps may use that value, because both skip clamped gaps.

**Structure.** The loop at `SpringSpacer.java:128` has no pass count: it runs until
`worstViolator` answers null. The throw at `:158` and its comment are deleted. Each pass returns or
clamps one more gap, and with every gap clamped `worstViolator` answers null, so the loop ends.

**Evidence.** `compress` runs when the span is at least the floor sum (`:67-73`). At a span equal to
that sum, rounding in the sequential subtractions (`:149-151`) can leave the last free gap a few
ulps below its floor. It is then clamped on the last pass, and the loop falls through to the throw. A
model of the loop in Python, run on 100,000 random chains with the span equal to the forward sum of
the floors, ends at the throw on 44,614 of them. With no pass count, each gap of such a chain is at
its floor, which is the answer.

**Ruled out.** *A tolerance on the violation.* It adds a constant, and the pass count stays a second
statement of what `clamped` already bounds.

### C3. The hairpin's room on a chain of springs moves to `SpringSpacer`

**Decision:** Build the structure below. The precondition of `raiseYieldingRoom`, that at least one
spring is not `liftExempt`, moves with the method.

**Structure.** `raiseYieldingRoom` and `widenedLengthsSs` move to `SpringSpacer`, as
`raiseYieldingRoom(List<Spring> springs, double distanceSs)`. `compress` returns `double[]`, and
`solve` wraps it. `raiseYieldingRoom` calls `compress` when the natural sum is greater than
`distanceSs`, and widens otherwise, so it reads no result that can be infeasible. The throw at
`HorizontalSpacingCalculator.java:335-337` is deleted. `withHairpinRoom` stays in the calculator.

**Evidence.** The early return at `:326` leaves `distanceSs` above the floor sum, which is at least
the strut sum, so `solve` at `:332` never answers infeasible. Both methods are functions of a chain
of springs and a length, and `SpringSpacer` owns how such a chain gives up or takes up length.

**Ruled out.** *A package-private `compress` that the calculator calls.* Its precondition, a span
that holds every floor, would then cross two types. *The methods stay, and the `Infeasible` case of
C1 throws.* No caller can reach that branch.

### C4. The floor of the terminal's X is deleted, with `SolvedChain`

**Decision:** Build the structure below. In point 3 of D1 of `findings-2.md`, it replaces only the
"raised to …" clause.

**Structure.** The pin of the song's terminal is `type.flushRightXSs(lineWidthSs)`. `SolvedChain` and
`clearingTheLastStrutSs` (`HorizontalSpacingCalculator.java:411-427`) are deleted, and
`LineEnd.pin` takes `(lastColumn, lineWidthSs)`.

**Evidence.** A pin exists only on a line that fits (`:585-587`). The terminal's reservation is at
least its right extent (`:537-541`), so the solved X of the last column is at most
`lineWidthSs - getRightExtentSs()`. For a barline that extent is `bounds.rightSs()`
(`ElementColumn.Extents.rightOf`, `StaffElement.getGlyphWidthSs`), so the solved X is at most
`flushRightXSs`. Each solved gap is at least its strut. The `max` therefore changes nothing beyond
rounding, and its `springs.isEmpty()` branch guards only the `max`.

**Ruled out.** *Keep it.* It is a guard that no line can reach.

### C5. `LastColumnPin.Unpinned` stays a third case, and the two pinned arms share one method

**Structure.** `HorizontalPlacement.pinLastColumn` keeps the three arms. The two pinned arms
(`HorizontalPlacement.java:126-135`) each call one private method that writes the X and answers the
element.

**Evidence.** The two arms are the same two statements.

**Ruled out.** *A null pin.* It is a `@Nullable` whose meaning, *the gaps place the column*, no type
names. *An intermediate `Pinned` interface with `xSs()`.* `InsertionSpacingCalculator` could then
match it and take the terminal's X for an inserted element.

### C6. `LineEnd` has a case for a cautionary with its own bar line, and owns the trailing reservation and the floor of the last gap

**Decision:** `LineEnd` gets the case with its own bar line, owns the trailing reservation and the
floor of the last gap, and the three spring builders take the `LineEnd` in place of the cautionary.

**Structure.** `LineEnd` gets `CautionaryWithOwnBarLine(CautionaryKeySignature.WithOwnBarLine)`,
which pins nothing. `trailingReservationSs` and `glyphTrailingReservationSs` become
`LineEnd.reservationSs(columns, line)`, and take no cautionary: each case states what it adds past
the last glyph, and the case with its own bar line states the lyric's room before that bar line.

`buildSprings`, `buildLiftedSprings` and `buildIdealSprings` take the `LineEnd` in place of
`@Nullable CautionaryKeySignature`. `LineEnd` states the floor of the last gap, in a method such as
`lastGapFloorSs(columns)`:
`LyricPlace.endingAt(columns, lastGapIndex).minDistanceToCautionaryBarLineSs()` for
`BarBehindCautionary`, and 0 for each other case, where `withStrutAtLeastSs(0)` changes nothing.
`buildSprings` keeps its `!springs.isEmpty()` test (C20). `solveLine` holds the `LineEnd` before it
builds the springs, and the call of `buildLiftedSprings` for the log is in `solveLine` too.
`LineEnd.of` keeps its `@Nullable cautionary` parameter. The order of its cases is free: a cautionary
with its own bar line and a song terminal cannot coincide, because each `TerminalType` is a bar and a
line that ends in a bar gets `BehindBarLine`.

**Evidence.** The kind of the line's end is asked in three places: `instanceof` on `lineEnd`
(`HorizontalSpacingCalculator.java:537`), a null test and `instanceof` on `cautionary` for the
reservation (`:523`, `:533`), and `instanceof` on `cautionary` for the floor of the last gap
(`:269`). `LineEnd.of` already classifies from the cautionary (`:432-444`).

**Ruled out.** *The reservation or the floor stays outside `LineEnd`.* A new kind of line end then has
two places to be handled, and the compiler names one.

### C7. `Spring` is a final class with a private constructor, and holds its `GapKind`

**Structure.** The components `weight` and `liftExempt` are replaced by one `GapKind`, and
`weight()` and `liftExempt()` answer from it. The one factory is
`Spring.of(GapKind kind, LineRest lineRest, double leftInkSs)`: the rest is the ink plus
`kind.restSs(lineRest)`, the level offset is the ink, and the strut and the yielding room are 0. The
strut is set by `withStrutAtLeastSs`. No signature then has two adjacent `double`s.

**Evidence.** The canonical constructor has four `double`s that a call can swap, and `of` takes them
in another order (`Spring.java:39-54`). The one caller of `of` derives each argument but the strut
from the kind, the ink and the line rest (`HorizontalSpacingCalculator.java:210-222`). A reference
search on `Spring` shows no construction outside `Spring.java`.

**Ruled out.** *An enum in place of the boolean, beside `weight`.* A spring can then hold a weight
that its kind does not give. *A record as the parameter of `of`.* Its own components are the same
adjacent `double`s.

### C8. `GapKind` is a package-private enum in its own file

**Decision:** Build the structure below. `GRACE_HOST_REST_SS` moves with `GapKind`, and `ColumnGap`
(C12) reads it from there. It is not declared twice.

**Structure.** `GapKind` moves out of the calculator with `restSs`, `minimumInkGapSs`,
`isLiftExempt`, `weight`, the predicates of a tight beam gap, and the constants that only they read.
`Spring.NORMAL_WEIGHT` moves with it.

**Evidence.** `ElementColumn` (C9), `Spring` (C7) and `ColumnGap` (C13) need it, and its contract
names none of the calculator (`HorizontalSpacingCalculator.java:92-167`).

**Ruled out.** *It stays nested, package-private.* `Spring` and `ElementColumn` then depend on the
calculator for a classification of two columns.

### C9. The ink rules of two columns move to `ElementColumn`

**Structure.** `left.minimumSpacingToSs(right)` replaces `calculateMinimumColumnSpacingSs`, and
`left.rightExtentTowardSs(right)` replaces `rightExtentFacingSs`. `HorizontalNudges.Link` calls the
first.

**Evidence.** Both are functions of two columns that need not be neighbors
(`HorizontalNudges.java:89-90`), so `ColumnGap` cannot own them. They read only what the columns
hold (`HorizontalSpacingCalculator.java:83-90`, `:180-186`).

**Ruled out.** *They stay static in the calculator.* They are functions of the values of one type.

### C10. `ColumnGap` is a final class that owns the lyric requirement

**Structure.** `lyricGapRequirementSs` becomes `ColumnGap.lyricRequirementSs()`. The two lyric places
are private fields with no accessor, and `isInsidePair` is private. `LyricLift` asks the gap and no
longer calls the calculator. This needs a class, because a record's accessors are public to the
package.

**Evidence.** The lyric places are *not to be read for a gap inside a pair* (`ColumnGap.java`), a
precondition that no type carries. Their one reader tests `isInsidePair` first
(`HorizontalSpacingCalculator.java:722-748`), and `LyricLift.java:62` is its one outside caller.

**Ruled out.** *Sealed cases for a gap inside a pair and one between places.* No caller branches on
the case, so the types add nothing that hiding the fields does not.

### C11. The strut of a gap moves to `ColumnGap`

**Decision:** Build the structure below. `isolated` and `isInsidePair` both build the list of the two
columns: write it once.

**Structure.** `strutLengthSs` becomes `ColumnGap.strutSs()`, with `glissandoReservationFloorSs` and
`graceCompressionFloorSs` as its private parts. `calculateMinimumPairDistanceSs(a, b)` becomes
`ColumnGap.isolated(a, b).strutSs()`, where `isolated` is the gap of two columns with no other column
(`HorizontalSpacingCalculator.java:193-195`).

**Evidence.** `strutLengthSs` is a function of one `ColumnGap` (`:197-208`).

**Ruled out.** *It stays in the calculator.* A function of one type's value goes on that type.

### C12. The distances of a paired grace note and its host move to `ColumnGap`

**Decision:** Build the structure below. Step 4 states the precondition in the Javadoc, and no code
checks it. Write the ideal distance as the left ink of the gap plus the rest of
`GapKind.GRACE_TO_HOST`, by the same expression that `spring(LineRest)` of C13 uses.

**Structure.** `idealGraceHostDistanceSs` and `naturalGraceHostDistanceSs` become methods of
`ColumnGap`, with the precondition that `prev` is the grace note. `LyricPlace.widestPairReachSs` asks
`ColumnGap.isolated(textColumn, hostColumn)`.

**Evidence.** Both take the two neighbors of a pair (`HorizontalSpacingCalculator.java:239-251`,
`LyricPlace.java`, `widestPairReachSs`). The compression floor of C11 reads the ideal distance.

**Ruled out.** *They stay.* C11 then makes `ColumnGap` call back into the calculator.

### C13. The building of one spring moves to `ColumnGap`

**Decision:** `buildSpring` moves to `ColumnGap`, and `buildSprings` asks the `LineEnd` for the floor
of the last gap.

**Structure.** `buildSpring` becomes `ColumnGap.spring(LineRest)`, with `leftInkSs` as its private
part. `buildSprings` stays in the calculator, and asks the `LineEnd` for the floor of the last gap
(C6).

**Evidence.** `buildSpring` reads one gap, and from the line only its line rest
(`HorizontalSpacingCalculator.java:210-223`).

**Ruled out.** *`Spring.of(ColumnGap, LineRest)`.* `Spring` is the value that the solver reads, and
would then hold the collision rules of columns.

### C14. The X of the first column moves to `StaffHeader`

**Structure.** `calculateAnchorXSs(columns, headerKey)` becomes
`new StaffHeader(headerKey).firstColumnXSs(columns)`.

**Evidence.** It reads the header's `firstInkXSs` and `firstSyllableLimitXSs` and the first column
and its lyric (`HorizontalSpacingCalculator.java:487-495`).

**Ruled out.** *It stays private in the calculator.* Its contract is where a column stands against
the header, which names no caller and is the header's to state.

### C15. `SprungGap(ColumnGap gap, Spring spring)` carries the pairing of a spring with its gap

**Decision:** Build the structure below. The log of `logLineSolve` also takes the lists of
`SprungGap`, in place of pairing the lifted and the corrected springs with the columns by index.

**Structure.** `buildSprings` answers `List<SprungGap>`. `LyricLift.applyLyricLift` and
`OpticalSpacing.applyCorrections` each take and answer that one list. `buildIdealSprings` maps it to
`List<Spring>` for `withHairpinRoom` and the solver.

**Evidence.** Both passes take `springs` and `columns`, whose sizes must differ by one
(`LyricLift.java:43-45`, `OpticalSpacing.java:71-73`), and index them together. Nothing checks it.

**Ruled out.** *`Spring` holds its `ColumnGap`.* The chain of the solver then holds columns, which
`SpringSpacer` never reads.

### C16. The optical corrections and the log take a `ColumnGap`, and no two `double`s are adjacent

**Structure.** `correctionSs`, `verticalOverlapSs`, `oppositeStemCorrectionSs`,
`sameDirectionCorrectionSs` and `downstemAfterBarlineCorrectionSs` of `OpticalSpacing`, and
`whitespaceSs(ColumnGap, double)` and `appendCorrectionBreakdown` of the log, take a `ColumnGap`.
`saturatedMagnitudeSs(overlapSs, maxSs)` becomes `saturation(overlapSs)`, a fraction from 0 to 1
that each caller multiplies by its maximum. The corrections stay on `OpticalSpacing`, which owns
their constants.

**Evidence.** Each takes a left and a right column, or two `double`s, that a call can swap
(`OpticalSpacing.java`, `HorizontalSpacingCalculator.java:654-676`).

**Ruled out.** *The corrections move to `ColumnGap`.* One correction of three effects, with its
constants, is a pass with a subject of its own, and `ColumnGap` would hold both.

### C17. `HorizontalNudges` holds only the columns that are held back

**Decision:** Build the structure below. `limitedOffsets` still answers in line order: iterate
`lineColumns.columns()` and look up each column, and do not iterate the `IdentityHashMap`.

**Structure.** The map is `Map<ElementColumn, HeldBack>`, with
`record HeldBack(double offsetSs, Cause cause)`. The offset of a column is that of its `HeldBack`, or
else its stored nudge. `of` fills nothing first, `nudgeOf` and its throw are deleted, and
`limitedOffsets` lists the columns that have an entry.

**Evidence.** `of` puts every column in the map (`HorizontalNudges.java:104-106`), so the throw of
`nudgeOf` is reached by no caller. `heldBackBy` is null exactly where the offset is the stored one.

**Ruled out.** *A null check in another form in place of the throw.* The map stays full of entries
that repeat what the element holds.

### C18. The three guards of `InsertionSpacingCalculator.hasRoomForSlides` are deleted

**Structure.** The range test (`InsertionSpacingCalculator.java:123-125`), the test for a slide that
is already there (`:130`) and the empty-map return (`:136-138`) are deleted. The Javadoc states at
step 4 that each index holds a note without that slide.

**Evidence.** A reference search shows one production caller, `ui/SlideOperations.java:115`. It passes
indices on which `line.noteAt` already succeeded and whose slide differs, and calls only when there is
at least one.

### C19. What stays: the `@Nullable`s of a thing that can be absent

**Decision:** The `@Nullable`s below stay. The cautionary parameters of the three spring builders are
not among them (C6).

`LineSolution.cautionary`, `HorizontalPlacement.cautionaryPlacement` and its helpers, and the
`cautionary` parameter of `LineEnd.of`: a line draws none. `HorizontalPlacement.pinnedElement`: the gaps place each element.
`SpringSpacer.worstViolator`: a lookup that finds nothing. `HairpinEndpoints.requiredRoom`, and the
skip at `HorizontalSpacingCalculator.java:308`: a projected line can lack an end of a hairpin.
`ElementColumn.stemDirection`, tested in `OpticalSpacing`: a column can have no stem.

### C20. What stays: the guards that a caller can reach

`columns.isEmpty()` in `HorizontalPlacement.space` and `MeasuredLine.fits`: a line can be empty.
`!springs.isEmpty()` in `buildSprings`: a line can hold one bar line. The early return of
`raiseYieldingRoom`: the springs can already hold the distance. The test of
`glissandoReservationFloorSs`: a projected line can hold a glissando with no note after it.

### C21. What stays: the precondition that the columns of a solve are not empty

`solveLine` and `MeasuredLine.solution` state it. Its callers are `HorizontalPlacement.space` and
`MeasuredLine.fits`, which test it, and `calculateInsertion`, whose line holds the inserted element.

**Ruled out.** *A type for a list that is not empty.* It wraps the list at three call sites to carry
a fact that each already holds. *`solveLine` answers for no column.* The cautionary and the line's end
are read from the last column.
