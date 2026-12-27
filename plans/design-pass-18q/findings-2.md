# Findings — Step 2: Class design — `LayoutEngine`

This document covers step 2 only. Item 7 dissolves the record `BeamElementGeometry`, so step 3 runs
on its own, on the tree that this step leaves.

## Decisions

### 1. The form of what varies between `layout` and `displaced`

**Decision:** none of A, B and C. One varying step, and `layOutMarks` makes the builder:
`private static LayoutResult layOutMarks(HorizontalPlacement placement, LyricMeasurement lyricMeasurement, LyricLayoutBuilder.EnteringMark enteringLyricMark, Function<LayoutResult.Builder, LayoutResult.LineHeights> placeBeamsAndDecorations)`.
It makes the builder (`LayoutResult.builder(lyricMeasurement, placement)`) and runs the whole order:
unbeamed stems, ties, slides, `placeBeamsAndDecorations.apply(builder)`, lyrics, `builder.build`. The
`@param builder` clause is deleted. The clause of the function parameter: it writes the beam layouts
and the stacked decorations and answers the heights of the line; it can read the unbeamed stems, the
ties and the slides. `layoutHoldingBeamDirections` passes `placeHorizontally(line, mark).placement()`,
`lyricMeasurement`, and
`builder -> { calculateBeams(builder); return VerticalStackingCalculator.calculate(builder); }`.
`displacedHoldingBeamDirections` passes `committed.placement().displacedBy(displacement)`,
`committed.lyricMeasurement()`, and
`builder -> { moveBeams(committed, builder); DisplacedDecorations.place(committed, displacement, builder); return committed.heights(); }`.
No type for the order of the passes. The beam pass need not come first, because only the decorations
read the beamed stems (`LayoutEngine.java:340-383`), so the beam pass and the decoration pass are one
step, and no mixed pair exists in the signature.

The two entry points run one order of passes: beams, unbeamed stems, ties, slides, decorations,
lyrics, build. They differ in three things, which always go together:

| | `layout` | `displaced` |
|---|---|---|
| the placement | `placeHorizontally(line, mark).placement()` (`LayoutEngine.java:175`) | `committed.placement().displacedBy(displacement)` (`:125`) |
| the beams | `calculateBeams(builder)` (`:177`) | `moveBeams(committed, builder)` (`:127`) |
| the decorations and the heights | `verticalCalculator.calculate(builder)` (`:179`) | `DisplacedDecorations.place(committed, displacement, builder)`, then `committed.heights()` (`:130-132`) |

The record's claimed finding on `LayoutResult.Builder` leaves this to this pass: *the order of the
passes belongs to `LayoutEngine`. Decide there whether the order needs a type.*

- **A. What is there.** Each entry point makes the builder and puts the beams, then calls
  `layOutMarks(builder, enteringLyricMark, Supplier<LineHeights> placeDecorations)` (`:187-203`),
  which runs the rest of the order.
  - Con: the order is in two places. The beam pass is run by each caller, and `layOutMarks` states
    it as a precondition that no type carries: `@param builder holds the beam layouts` (`:183`). A
    caller that does not meet it fails inside `placeDecorations`, where
    `VerticalStackingCalculator.calculate` and `DisplacedDecorations.place` read the stem layout of
    a beamed note from the builder.
- **B. Both varying passes are parameters.**
  `layOutMarks(LayoutResult.Builder builder, EnteringMark enteringLyricMark, Consumer<LayoutResult.Builder> placeBeams, Supplier<LayoutResult.LineHeights> placeDecorations)`
  runs the whole order, the beams first. Each entry point makes the builder and passes its two
  passes. The `@param builder` clause is deleted, because nothing can call the method in a wrong
  state.
  - Con: the two passes are valid only as a pair, and the signature admits a mixed one, such as
    `calculateBeams` with `DisplacedDecorations.place`. The method is private, and its two callers
    are `layoutHoldingBeamDirections` and `displacedHoldingBeamDirections`.
- **C. A type for the variation.** A private nested interface in `LayoutEngine`, with the two
  passes as its methods, and two implementations: one for a fresh layout, with no state, and one
  record `(LayoutResult committed, ColumnDisplacement displacement)` for a displaced one.
  `layOutMarks(builder, enteringLyricMark, passes)` runs the whole order. A mixed pair cannot be
  written.
  - Con: no real downside found in the code. The interface has two implementations that no caller
    outside `LayoutEngine` names, and neither holds an invariant: the record holds only the two
    arguments of `displaced`.

Lean: B. The con of B cannot be reached from outside the class, and C adds three types to refuse a
call that only two private methods could write. A doubt remains, because C is the only structure in
which the pair is a type.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 2. `LayoutResult.BeamLayout` owns the making of a beam's layout

The concept *the drawn geometry of one beam* has one type, `LayoutResult.BeamLayout`
(`LayoutResult.java`, record `BeamLayout`), but every way of making one is in `LayoutEngine`:
`calculateBeams` (`:220-281`), `beamLayoutOn` (`:287-328`), `computeBeamElementGeometry`
(`:330-337`) and `moveBeams` (`:137-154`), with the constants `BEAM_DEPTH_SS`,
`MIN_BEAM_THICKENING_FACTOR` and `MAX_BEAM_THICKENING_FACTOR` (`:50-54`). The invariant that
`LayoutResult.BeamLine` states, *each member's stem ends on it at the stem's center*, is made only
by `beamLayoutOn`. The sibling layouts own their making: `TieLayout.of`, `SlideLayout.of` and
`LayoutResult.StemLayout.unbeamed`.

Structure: `BeamLayout` is the owner of both makings, the scored one and the moved one, and of the
thickening constants. `LayoutEngine` keeps only the two loops over the beams of the line. Step 3
decides the form and makes the moves.

Ruled out:

- *The making stays in `LayoutEngine`.* The record's claimed finding names the flaw: `LayoutEngine`
  holds the beam work together with the order of the passes, and `beamLayoutOn` is a function of a
  `BeamLine`, a `Beam` and the columns that names no pass.
- *A new class for the beam work* (`BeamLayouts` or the like). It would hold only static methods
  that return a `BeamLayout`, which is the static bag that *Extraction* in
  `~/.claude/guides/design.md` forbids.

### 3. `BeamScoring.SolvedBeam` and `LayoutResult.BeamLine` stay two types

Both describe the straight line of a beam, and `calculateBeams` converts one into the other
(`:267-277`). What stays: they are not dissolved into one.

Reason: they are two lines. `SolvedBeam` is the center of the beam farthest from the noteheads, Y up
from the middle staff line, *as the ends of LilyPond's `Beam.positions` are*
(`BeamScoring.java`, record `SolvedBeam`); `BeamLine` is the outer edge, Y down, which the stems end
on. The con of one type: `BeamScoring` computes in Y up throughout (`position.leftYUpSs()`,
`position.dy() / xSpan` in `BeamScoring.solve`), so a `solve` that returned a `BeamLine` would put
the flip of the axis and the half thickness of the beam into the scorer, whose numbers are compared
with LilyPond's.

### 4. `LayoutResult.BeamLayout.thickeningSs` stays a stored component

The thickening is a function of the slope of the beam line (`:273-276`), so it could be derived from
`line.slope()` and not stored. What stays: the component.

The con of the derived form: `moveBeams` gives the moved beam a new slope, `riseSs /
footprint.widthSs()` (`:150`), and keeps `committedLayout.thickeningSs()` (`:152`). A derived
thickening would change with the displacement, and with it `BeamMetrics.beamTranslationSs(thickeningSs)`,
so the inner beams and the drawn stem ends (`BeamLayout.outerEdgeYSs`, `stemInsetSs`) would move
vertically during a preview. The contract of `displaced` forbids that: *each mark has the Y, the
rise and the height that it has there* (`:107-108`).

### 5. `LayoutResult` owns the entering lyric mark that it was laid out with

**Decision:** `LayoutResult` owns the entering mark that it was laid out with, and `displaced` takes
no mark. Step 3 decides the form and builds it.

`displaced` takes `enteringLyricMark` with the precondition *the mark that `committed` was laid out
with* (`LayoutEngine.java:104`). No type carries it: `LayoutResult` holds the mark that leaves the
line (`getLyricMarkIntoNextLine`) and not the one that entered. The one caller,
`LineComponent.drawnLayoutResult` (`ui/component/score/LineComponent.java:869`), passes its own
field. It cannot pass a mark that `committed` was not laid out with, because `setEnteringLyricMark`
sets `committedLayout = null` when the mark changes (`ui/component/score/LineComponent.java:245-248`).
The precondition is held only by that invalidation in the caller.

Structure: `LayoutResult` is the owner of the entering mark, and `displaced` takes no mark. Step 3
decides the form.

Ruled out: *the parameter stays.* The mark is a fact of how `committed` was made, so a parameter can
only restate it or contradict it.

### 6. `VerticalStackingCalculator` is not instantiated

**Decision:** as written, except that the call `VerticalStackingCalculator.calculate(builder)` is in
the function that `layoutHoldingBeamDirections` passes to `layOutMarks`, as item 1 states.

`LayoutEngine.verticalCalculator` (`:63`) holds an instance of a class that has no field. Query:
`jet_brains_get_symbols_overview` of `layout/stacking/VerticalStackingCalculator.java`, depth 1,
answers five methods and no field. `ide_find_references` on the class, in `src/**`, answers one
construction, at `LayoutEngine.java:63`, and one Javadoc link.

Structure: `VerticalStackingCalculator.calculate` is static, the class has a private constructor,
and the field `verticalCalculator` is deleted. `layoutHoldingBeamDirections` calls
`VerticalStackingCalculator.calculate(builder)`.

### 7. Dead: `BeamElementGeometry`, `computeBeamElementGeometry`, `MIN_STEM_SS`

- `BeamElementGeometry.elementYSs` and `stemLenSs` are read only as arguments of the trace log in
  `beamLayoutOn` (`:301-303`, `:317-319`). The layout uses `beamYSs` alone (`:324`).
- `MIN_STEM_SS` (`:56`) is read only at `:320`, where the same log prints it as `natural=`. It is the
  constant `StemMetrics.STEM_LENGTH_SS`, so the log line states nothing about the stem.

Structure: delete the record `BeamElementGeometry`, the method `computeBeamElementGeometry` and the
constant `MIN_STEM_SS`. The tip of a member's stem is
`beamLine.yAtSs(lineColumns.stemCenterXSs(note, stemDirection))`. The trace log keeps the tip and
the French shortening, computes what else it prints inside its `isTracingBeams` branch, and loses
`(natural=…)`.

### 8. `BEAM_DEPTH_SS` is private

It is package-private (`:50`). `ide_find_references` on `LayoutEngine#BEAM_DEPTH_SS`, over all
project files, answers one use, at `LayoutEngine.java:276`. It becomes private, on the owner that
item 2 names.

### 9. What stays: `LayoutEngine` is an instance for `layout` and `horizontalNudges`

**Decision:** `LayoutEngine` stays an instance for `layout` and `horizontalNudges`, because the two
share its state, and `OpeningNoteOffsetLimits.limitedOffsets` reuses one engine over the lines.

`layout` and `horizontalNudges` are instance methods, and `displaced` is static. What stays: the
instance. It holds the `LyricMeasurement` and the `ElementColumnBuilder` made from it (`:60-68`),
which both instance methods need to measure a line from nothing; `displaced` measures nothing,
because `committed` holds the measurement (`:125`).

The other structure is three static methods that each take the `LyricMeasurement`. No real downside
was found for either, and the instance fits the callers: `LineComponent.performLayout`
(`ui/component/score/LineComponent.java:253`) constructs one for each layout,
`OpeningNoteOffsetLimits.limitedOffsets` (`OpeningNoteOffsetLimits.java:51`, `:56`) makes one and
calls it for each line, and the test helper is `LineLayouts.layOut` (`LineLayouts.java:351`,
`:355`).

### 10. What stays: no type for the result of each pass, and the three loops

**Decision:** no type for what a pass leaves. The three loops stay in `LayoutEngine`, as the passes
whose order `layOutMarks` owns, and `NudgedLine` stays.

- `LayoutResult.Builder` stays the one object that the passes write and later passes read. The order
  of the passes is in `layOutMarks`, with one function parameter and no type (item 1), and needs no
  type for what one pass leaves. The con of such types is the one that pass 18n recorded for a context
  over the builder: each would hand out the same table, and refuse no wrong call.
- `calculateUnbeamedStems`, `calculateTies` and `calculateSlides` (`:340-383`) stay in
  `LayoutEngine`. Each is a loop over the line that puts what `StemLayout.unbeamed`, `TieLayout.of`
  and `SlideLayout.of` give into the builder, and holds no rule of its own.
- `NudgedLine` (`:87`) stays. It is the one result of `horizontalNudges`, whose one caller is
  `OpeningNoteOffsetLimits.limitedOffsets` (`ide_find_references` on
  `LayoutEngine#horizontalNudges`: one use, `OpeningNoteOffsetLimits.java:56`).
