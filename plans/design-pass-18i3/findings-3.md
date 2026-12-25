# Findings — Step 3, Unrepresentable states and placement — Span mark geometry (18i3)

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own **Decision:** line.

**Yield.** Guards retired: 5 — two empty-obstacle-list checks (C1), the ink-height throw (C3), the
missing-articulation-layout skip (C4) and the missing-stem-layout fallback (C5). No `@Nullable`
declaration of the target goes. Types introduced to carry an invariant that the code checks at
runtime: 0. C6, C7 and C10 change the form of existing types.

### C1. The bracket's obstacle list is never empty: both checks for it go

**Decision:** As *Structure* states, with one change: the precondition of `clearanceChord` is
"`obstacles` holds at least one column whose element is a `NoteElement`".

**Structure.** `clearanceChord` states the precondition "`obstacles` is not empty".
`slopeDySs` loses `if (obstacles.size() < 2)` and its comment (`layout/TupletGeometry.java:147-150`),
and `clearanceLeftYSs` loses `if (!obstacles.isEmpty())` (`:204`) and the `POSITIVE_INFINITY` sentence
of its Javadoc (`:186-187`). The two arm folds run always. With this, `stackTuplets` cannot read a NaN
rise (record, *Findings raised*).

**Evidence.**

- Every attached tuplet holds a pitched note: `TupletValidator.measure` requires
  `Span.pitchedNoteCount >= Tuplet.MIN_PITCHED_NOTES` under both strictnesses, and `Tuplet.outcomeFor`
  removes a tuplet that a change would leave without one (`dom/Tuplet.java`). A pitched note's column
  is not a rest.
- One column needs no guard. Its tip rise and staff rise are both 0, and the edge run is the notehead
  width or the stem thickness, so `slopeDySs` gives 0.

**Ruled out: a type that holds a first obstacle and the rest.** The one producer
(`StructuralStacker.stackTuplets`) builds the list from a stream of columns, so it would have to fail
on an empty stream itself. The type would move the runtime check to the producer, not remove it.

### C2. The two ends of the slope are notes

**Decision:** `slopeDySs` takes its two ends from the first and the last obstacle whose column element
is a `NoteElement`. `clearanceLeftYSs` and its two arm folds keep `obstacles.getFirst()` and
`getLast()` of the whole list. `TupletGeometry.NoteObstacle` is renamed `ColumnObstacle`, here and
wherever this document names it, and the first line of its Javadoc becomes "what one spanned column
that is not a rest presents to a tuplet bracket".

**Structure.** `slopeDySs` reads its contour from the first and the last obstacle whose column element
is a `NoteElement`. `clearanceLeftYSs` keeps every obstacle, the two arm folds included.

**Evidence.** `collectNonRestSpannedColumns` drops only rests (`StructuralStacker.java:187-200`), and
`BarElement`, `BreathMarkElement` and `KeyChangeElement` are not rests and not notes. A strict
validation refuses a bar or a breath mark inside a tuplet; a lenient one does not
(`TupletValidator.validate` Javadoc). So a loaded tuplet "rest, barline, note, note" takes its left
slope end from the barline: its `seatSp` and its `getNoteheadWidthSs`. LilyPond's bracket contour is
read from note columns.

**Ruled out: leave bars and breath marks out of the obstacle list.** The bracket would then no longer
clear them, which changes what is drawn beyond the slope.

### C3. The ink-height throw goes

**Structure.** `measureNumberInkHeightSs` (`layout/TupletGeometry.java:83-93`) is deleted, and
`TUPLET_NUMBER_INK_HEIGHT_SS` is initialized with
`TextMeasurement.inkHeight(TextMeasurement.requireVisualBounds("3", TUPLET_FONT))`.

**Evidence.** The message names a font that failed to load. `LocalFonts.load` does not return in that
case, and `requireVisualBounds` does not return for empty text. The font is a bundled resource, and
the text is a constant, so no caller produces a zero height.

### C4. A spanned note's staccato and accent always have a layout

**Structure.** In `StructuralStacker.scriptObstacles`, `if (layout == null) { continue; }` (`:175`)
goes. The method reads the layout through a `requireDecorationLayout` accessor on the builder, which
throws `RuntimeError.exit` (`guides/conventions/null-handling.md`).

**Evidence.** `NoteAttachedStacker.stackArticulations` places every staccato and accent of every
`NoteElement` column (`stackStaccatoColumn`, `stackAccentColumn`; `StackingLayer.stackStaccato` and
`placeAndReserveClamped` place on every path), and `VerticalStackingCalculator.calculate` runs it
before `stackTuplets`.

### C5. A beamed note always has a stem layout

**Structure.** `StackingUtils.resolvedStemTopYSs` (`layout/stacking/StackingUtils.java:105`) is
deleted. `StructuralStacker.rawObstacleTopSs` reads `topYSs()` through a `requireStemLayout` accessor
on the builder, which throws `RuntimeError.exit`.

**Evidence.** `ide_find_references` on `StackingUtils#resolvedStemTopYSs` answers one usage
(`StructuralStacker.java:150`), reached only for a `BEAMED` column whose element is a `NoteElement`.
`LayoutEngine` runs `calculateBeams` and `calculateUnbeamedStems` (`:170-171`) before the vertical
stacking (`:176`), and `LayoutResult.getStemLayout` states that every stemmed note of the line has a
stem layout (`LayoutResult.java:209-210`).

### C6. `BracketExtent` is made only by its producer

**Structure.** `TupletGeometry.BracketExtent` becomes a final class with a private constructor, the
factory `of`, and the accessors `run()` and `arms()`.

**Evidence.** Its two components are `Footprint`s that a caller can transpose, and the canonical
constructor accepts any pair, and a run narrower than `MIN_SPAN_WIDTH_SS`, by which
`clearanceLeftYSs` and `Sloped.topYAtSs` divide. `ide_find_references` answers one construction, in
`of` (`TupletGeometry.java:126`).

**Ruled out: a record.** A record cannot hide its canonical constructor.

### C7. `BracketFrame` cannot hold an extent that disagrees with its layout

**Structure.** `TupletGeometry.BracketFrame` becomes a final class with a private constructor and the
factory `from`. Its methods stay.

**Evidence.** The anchor X and the width are in both `extent` and `layout`, and the canonical
constructor accepts a pair that disagrees (record, *Findings raised*). `ide_find_references` answers
one construction, in `from` (`TupletGeometry.java:271`). The form holds until pass 18m stores the
extent in `Sloped`.

**Ruled out: a record of `(Footprint arms, Sloped layout)`.** Its constructor still accepts arms that
were not derived from the layout.

### C8. One rule for the bound edge of a column

**Structure.** A private method of `BracketExtent` gives the offset of a column's bound edge from the
column's X for a `SpanEnd`: at the left, the notehead width less the stem thickness for an up-stem,
and otherwise 0; at the right, the notehead width. The slope adds the column's X to it. `of` adds it
to `run.xSs()` for the anchor column and to `run.rightXSs()` for the end column, then moves each
outward by `ARM_EXTENSION_SS`. The up-stem test of `of` is on the anchor column's element, so `of`
takes no `Tuplet`: `of(Footprint elementRun, LineColumns.SpanColumns columns)`.

**Evidence.** The rule is stated at `TupletGeometry.java:120-124` and at `:217-234`. The result of
each is unchanged. The offset form is necessary because `BracketFrame.from` gives a run that the
user offset has moved, while the columns have not moved.

### C9. The up-stem test is on `NoteElement`

**Decision:** `NoteElement` gets `@Nullable Direction stemDirection()`, the drawn direction, or `null`
when the note draws no stem: `getType().isNoteWithStem() ? direction() : null`. `NoteElement.isStemUp()`
is `stemDirection() == Direction.UP`. `ElementColumn.stemDirection()` becomes
`element instanceof NoteElement note ? note.stemDirection() : null` and keeps its readers.
`Tuplet.anchorStemUp`, the bound-edge rule of C8 and `StructuralStacker.rawObstacleTopSs` read
`isStemUp()`.

**Structure.** `NoteElement.isStemUp()` is `getType().isNoteWithStem() && direction().isUp()`.
`Tuplet.anchorStemUp` delegates to it, and so do the bound-edge rule of C8 and
`StructuralStacker.rawObstacleTopSs` (`:148-149`).

**Evidence.** Record, *Findings claimed*, 18i4: the test goes on the note element. It is stated at
`dom/Tuplet.java:134-138` and `layout/TupletGeometry.java:230-232`.

**Ruled out: the two read `ElementColumn.stemDirection`.** `Tuplet` is a DOM type and cannot read a
layout column. `stemDirection` stays: it answers a direction or none, for `OpticalSpacing` and
`HorizontalSpacingCalculator`.

### C10. `BracketRange` holds an `EndingBracketShape.Closure`

**Structure.** `boolean hasClosingStroke` becomes `EndingBracketShape.Closure closure` (step 2, C6).
`secondBracketRange` converts `Ending.isSecondBracketClosed()`, `firstBracketRange` passes `CLOSED`,
`armEndXSs` and the region builder compare with `CLOSED`, and `EndingRenderer.java:82-84` passes the
component to `EndingBracketShape.points`.

**Evidence.** `layout/BracketRange.java:29`, `ui/renderer/EndingRenderer.java:82-84`.

### C11. The two ending labels are stated once

**Decision:** Each label is stated once, as the constructor argument of its `BracketRange.Slot`
constant. `label()` returns it and the bounds are measured from it, as C13 states. This item builds
nothing separate, and its *Structure* is not built.

**Structure.** `LABEL_1_BOUNDS_SS` and `LABEL_2_BOUNDS_SS` measure `BracketRange.Slot.FIRST.label()`
and `SECOND.label()`.

**Evidence.** `EndingBracketGeometry.java:61-65` measures the literals `"1."` and `"2."`, and
`BracketRange.java:35-37` builds the same strings for the drawing.

### C12. `BracketRange.Pair.inkFootprint()`

**Structure.** `Pair` gets `Footprint inkFootprint()`: from half a stroke left of `first.x1Ss` to half
a stroke right of `second.x2Ss`. `EndingBracketGeometry.inkLeftXSs` is deleted.
`Volta.xSs` and `Volta.widthSs` read the footprint, and `stackEndings` passes its `xSs()` to
`reserveAbove`.

**Evidence.** Step 2, C5. `EndingBracketGeometry.java:200-202`, `LayoutResult.java:628-635`,
`StructuralStacker.java`, `stackEndings`.

### C13. The collision regions of an ending are an operation of `Pair`

**Decision:** `BracketRange.Slot` holds its label as a constructor argument: `FIRST("1.")` and
`SECOND("2.")`. The constructor `Slot(String label)` assigns two private final fields: `label`, from
the parameter, and `labelBoundsSs`, a `Rectangle2D`, as
`TextMeasurement.requireVisualBounds(label, EndingBracketGeometry.ENDING_FONT)`. It reads no static of
`Slot` and compares with no constant. `label()` returns the field, and a private accessor
`labelBoundsSs()` on `Slot` is read by the private per-bracket region method of `BracketRange`.
`LABEL_1_BOUNDS_SS`, `LABEL_2_BOUNDS_SS` and `EndingBracketGeometry.labelBoundsSs` are deleted, so
`EndingBracketGeometryTest` reaches the label bounds only through `Pair.collisionRegions()`.
`Pair.collisionRegions()` replaces `EndingBracketGeometry.computeCollisionRegions`, and
`computeBracketRegions` becomes a private method of `BracketRange`; their Javadoc moves with them.
`EndingBracketGeometry` keeps `computeBracketRanges`, the constants and `ENDING_FONT`.

**Structure.** `EndingBracketGeometry.computeCollisionRegions(brackets)` becomes
`BracketRange.Pair.collisionRegions()`, and `computeBracketRegions` becomes a private method of
`BracketRange`. Their Javadoc moves with them. `EndingBracketGeometry` keeps the producer
`computeBracketRanges`, the constants and `labelBoundsSs`, which needs its font.

**Evidence.** The regions are a function of the `Pair`'s value and of nothing else
(`EndingBracketGeometry.java:184-241`). `BracketRange` already reads
`EndingBracketGeometry.HALF_STROKE_SS`.

**Ruled out: it stays a static of `EndingBracketGeometry`.** An operation on one type's value would
stay apart from the type, beside `Pair.inkFootprint` of C12, which describes the same ink.

### C14. A closed first bracket stays a fact of the producer

**Structure.** `Pair` keeps two `BracketRange`s, and no type or check requires the first to be closed.

**Evidence.** `firstBracketRange` is the one producer of a first bracket and passes a constant
(`EndingBracketGeometry.java:138`). The regions and the drawing treat the closure of either bracket
alike.

**Ruled out: a `Pair` that stores only the second bracket's closure.** Its components would be bare
adjacent `double`s in place of the two brackets. A check in the constructor would be a guard that no
caller reaches.

### C15. `isSingleNote` moves to `Trill`

**Structure.** `Trill.isSingleNote()` replaces `TrillGeometry.isSingleNote(Trill)`.

**Evidence.** It reads only the trill (`layout/TrillGeometry.java:42-44`), and its readers are
`TrillGeometry.inkExtentSs` and `TrillRenderer.java:91`.

### C16. `TrillGeometry.inkExtentSs` is renamed `footprint`

**Structure.** The name becomes `footprint`, as `HairpinEndpoints.footprint` and
`DynamicGeometry.footprint`.

**Evidence.** It returns a `Footprint` and carries the suffix of a bare `double`
(`layout/TrillGeometry.java:46`).

### C17. The hit region reads the tuplet's `Style`

**Structure.** `HitRegionBuilder.tupletHitShapeSs` tests
`TupletGeometry.Style.from(tuplet) == TupletGeometry.Style.NUMBER_ONLY`.

**Evidence.** `HitRegionBuilder.java:299` reads `tuplet.isNumberOnly()`, a second statement of the mode
that the stacker and the renderer read from `Style`.

### C18. The ink of the tuplet bracket is stated once, and the hit region covers it

**Decision:** As *Structure* states. The arm's ink depth, `BRACKET_ARM_HEIGHT_SS` plus half the stroke
width, is one named value beside the stroke width in `engraving/TupletMetrics`. `Style.heightSs()`,
`Style.marginSs()`, `TupletRenderer` and `HitRegionBuilder` read it, and none adds the half stroke
again.

**Structure.** The stroke width of the bracket (`TupletRenderer.TUPLET_BRACKET_SS`) moves to
`engraving/TupletMetrics`. `Style.BRACKETED.heightSs()` ends at the ink of the arm, half a stroke below
`BRACKET_ARM_HEIGHT_SS`, and `marginSs()` shrinks by the same amount, so the bracket is drawn where it
is now. `HitRegionBuilder` covers the stroked ink, half a stroke past the path on each side.

**Evidence.** The renderer draws each arm to `BRACKET_ARM_HEIGHT_SS + thickness / 2`
(`TupletRenderer.java:128`). The reservation (`TupletGeometry.java:66`) and the hit shape
(`HitRegionBuilder.java:310-315`) end at `BRACKET_ARM_HEIGHT_SS`, and the hit shape runs along the
center of the horizontal stroke and of each arm, so half of each stroke is outside it.

**Ruled out: only the hit shape grows.** `Sloped.lowestYSs` would still end above the ink, and the arm
ink depth would be stated by the renderer and the hit region separately from `heightSs`.

### C19. `collectNonRestSpannedColumns` takes a `Tuplet`

**Structure.** The parameter `Span<?> element` becomes `Tuplet tuplet`.

**Evidence.** It holds a span, not an element, and `ide_find_references` answers one call, with a
tuplet (`StructuralStacker.java`, `stackTuplets`).

### C20. What stays

- `scriptObstacles`: `!(column.getElement() instanceof NoteElement note)` (`:160`). A bar, a breath
  mark or a key change inside a loaded tuplet reaches it (C2).
- `scriptObstacles`: `articulation == null` (`:169`). `NoteElement.findArticulation` is an honest
  lookup.
- `collectNonRestSpannedColumns`: `column.isRest()` (`:195`), and the test of
  `rawObstacleTopSs` for a beamed up-stem (`:147-149`). Each selects, and rejects nothing.
- `MIN_SPAN_WIDTH_SS` (`TupletGeometry.java:52`). `TupletValidator` accepts a tuplet of one element
  whose written value divides into N parts, and its run has width 0.
- The clamp of `NoteObstacle.topYSs`, and the slope veto and clamp of `slopeDySs`. They are
  engraving rules.
- `BracketExtent.of` keeps `Math.max` for the floor, and `ScriptObstacle` keeps its two `double`s: its
  one construction takes the Y and the center of one layout.
- `EndingBracketGeometry`: `startElement instanceof BarElement` and `endBar == null`. The second is
  the honest partial `Ending.getEndBar`.
- `BracketRange` keeps `x1Ss` and `x2Ss` as two `double`s: record, *Findings claimed*, refuses role
  types for horizontal positions.
- `TrillGeometry` has no guard and no `@Nullable`.
