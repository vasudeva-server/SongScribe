# Findings — pass 18n, step 2: class design of `layout/stacking`

Paths with no directory are in `src/main/java/songscribe/layout/stacking/`. Confirmations 1 to 3 dissolve a
type and confirmation 4 moves one, so this document covers step 2 alone, and step 3 runs on the tree that
this step leaves.

## Decisions

### D1. Where the stacker takes the vertical span of a note from

**Decision:** Neither A nor B. The drawn span of an element is its head band, extended to the tip of its stem
layout where it has one. One static function in `layout/stacking` answers it as a `VerticalBand` from the element
and its `@Nullable LayoutResult.StemLayout` (absent: the element has no stem). Step 3 places it. `headBounds` stays
and answers a `VerticalBand`. `computeNoteBounds` is deleted, and with it the reads of `getTopYOffsetSs(direction)`
and `getElementHeightSs(direction)` in `NoteAttachedStacker`. `seedNoteBounds` passes
`builder.getStemLayout(element)` and has no ternary with a second computation. `computePreviewDecorationLayouts`
passes `LayoutResult.StemLayout.unbeamed(note)` when `note.getType().isNoteWithStem()`, and none otherwise.
`StructuralStacker.columnTopWithoutScriptsYSs` (`StructuralStacker.java:130-141`), a third copy of the rule, reads
the top of the same function with `builder.getStemLayout(element)`, and its beamed up-stem branch is deleted; a
beam left below the head top of an up-stem member then answers the head top. `ElementColumn.Extents.headAndStemOf`
and `absoluteBand()` stay as they are, and the stacking package stops reading `absoluteBand()`. No placement on a
line or in the preview changes: a stemless element's glyph box is its head band, so the second computation differs
only for a stemmed note in the preview, on the stem side, where no articulation stands.

Two computations of the vertical span of an element's head and stem exist.

- `ElementColumn.Extents.headAndStemOf` (`src/main/java/songscribe/layout/ElementColumn.java`, in the record
  `Extents`) answers a `VerticalBand` from the notehead offsets of the element type and the stem tip of
  `StemGeometry`. `ElementColumn.absoluteBand()` gives it on the line. `StructuralStacker.java:132`,
  `OpticalSpacing.java:97,184` and `HorizontalSpacingCalculator.java:449` read it.
- `NoteAttachedStacker.computeNoteBounds` (`NoteAttachedStacker.java:258-271`) answers the union of the notehead
  band and the glyph box of the element type (`getTopYOffsetSs(direction)`, `getElementHeightSs(direction)`).
  `seedNoteBounds` (`:286-290`) uses it for each element that has no stem layout, and
  `computePreviewDecorationLayouts` (`:227`) uses it for the preview note.

I did not prove that the two give the same band for every element type. The question is whether the second
stays.

**Structure A — the stacker keeps its own computation.** `computeNoteBounds` and `headBounds` stay in
`NoteAttachedStacker`, and answer a `VerticalBand` (confirmation 3).

- Pro: the preview holds a bare `NoteElement` and no `ElementColumn` (`ui/renderer/ElementFrame.java:107`), and
  this computation needs nothing else.
- Con: the span of a note has two definitions. A change of a stem length in `StemGeometry` reaches spacing and the
  tuplet bracket (`StructuralStacker.java:132`), and does not reach the seed of an element with no stem layout or
  the preview of an articulation, so an articulation in the preview can then stand at another height than on the
  line.

**Structure B — one definition, in `ElementColumn.Extents`.** `seedNoteBounds` reads `column.absoluteBand()` where
the builder has no stem layout, and the preview takes the same band from a static entry that answers
`headAndStemOf(note, Beaming)` for a bare element. `computeNoteBounds` and `headBounds` are deleted.

- Pro: one definition of the span, which `VerticalBand` already carries.
- Con: `Extents.headAndStemOf` gives a beamed note its standard-length tip on purpose
  (`ElementColumn.java`, comment in `calculateStemTipYSs`), so `seedNoteBounds` must still take the tip of
  `LayoutResult.StemLayout` for a note that has one (`NoteAttachedStacker.java:286-290`); the column band replaces
  only the fallback.
- Con: where the glyph box and the head-and-stem band differ for an element type, each mark over such an element
  moves. I named no such type, and the visual gate would have to show that there is none.

### D2. How far the reservation of a tie reaches in X, once it holds the outline

**Decision:** Neither A nor B as written. The X range of the reservation is that of the painted ink of the tie,
because the reservation is the outer profile of the ink itself (the **Decision:** of confirmation 5). The clause
*never the noteheads it joins* (`NoteAttachedStacker.java:305`) is deleted: a center-attached end stands over its
notehead. The clause that replaces it: the reservation of a tie is the outer edge of its painted ink, outline
included, over the whole X range of that ink, within twice the tie flatness (`{@value}`). It says nothing about
noteheads. The comment at `NoteAttachedStacker.java:181-185` stays true and stays.

Confirmation 5 moves the reservation of a tie outward in Y by half of the outline. The round pen of the outline
(`src/main/java/songscribe/layout/TieLayout.java:88-90`, `OUTLINE_THICKNESS_SS` and `OUTLINE_HALF_WIDTH_SS`) also
paints that far past each end of the arc in X. `seedTieArcIntoExtents` promises that the reservation spans exactly
the X range of the arc (`NoteAttachedStacker.java:305`).

**Structure A — the Y moves, and the X range stays that of `outerCurve()`.**

- Pro: an articulation of a note whose tie attaches at the edge of the notehead stays where it stands with no tie,
  which the comment at `NoteAttachedStacker.java:181-185` states as intended.
- Con: the ink of the outline reaches `OUTLINE_HALF_WIDTH_SS` past each end of the reserved range, so the clause
  *a tie reserves its painted ink, outline included* is false over that width: a mark whose footprint, widened by
  its horizon padding, ends inside it does not clear the outline there.

**Structure B — each end of the reservation also moves outward by `OUTLINE_HALF_WIDTH_SS` in X.**

- Pro: the reservation holds all of the painted ink, and the clause is true with no exception.
- Con: a script whose footprint, widened by `StackingUtils.SCRIPT_HORIZON_PADDING_SS`, ends within
  `OUTLINE_HALF_WIDTH_SS` of the start of an edge-attached arc is pushed outward, where today it stands as with no
  tie. I did not compute whether a staccato or an accent comes that near for any note type.

## Confirmations

**Decision:** Confirmed as written, except the entries that carry their own line.

### 1. `StackingContext` dissolves; each stacker takes the `LayoutResult.Builder`

`StackingContext` (`StackingContext.java:33-58`) holds a `LayoutResult.Builder` and its `LineColumns`, and answers
both whole: `getBuilder()`, `getLineColumns()`, and `getColumns()` and `getLine()`, which are
`lineColumns.columns()` and `lineColumns.line()`. It narrows nothing and owns no invariant, so it is the builder
under a second name. `ide_find_references` on `songscribe.layout.stacking.StackingContext` answered seven Java
references, all in the package: the field and the constructor parameter of `NoteAttachedStacker`,
`StructuralStacker` and `SystemStacker`, and the one construction at `VerticalStackingCalculator.java:48`. On
`StackingContext#getBuilder()` it answered eleven calls, in all three stackers.

The structure: `StackingContext.java` is deleted. Each stacker's constructor takes the `LayoutResult.Builder`, and
reads `builder.lineColumns()` for the columns and the line. `SystemStacker`'s private methods stop taking a
`builder` parameter beside the field.

The other structure was a context that hides the builder and answers only what the stackers read. Its con: the
stackers write through `builder.decorationLayouts()` (`NoteAttachedStacker.java:158,205`, `StructuralStacker.java:80,125,288`,
`SystemStacker.java:75,112,129,182,205`) and read `getStemLayout`, `requireStemLayout`, `tieLayouts` and
`staffHeader`, so the type would hand out the mutable table of the builder and forward each read by the same name,
and it would still refuse no call that a stacker must not make.

### 2. `StackingUtils` is no concept, and none of its members needs a new type

`StackingUtils` (`StackingUtils.java:37`) holds members of four owners that exist: the Y of the outer staff lines
and of their ink (`Staff`, `StaffPosition`, `EngravingConstants`), the ceiling and floor of an anchor
(`StaffAnchor`, the only reader, at `StackingLayer.java:117-119`), the seat of a staccato dot inside the staff
(read only by `StackingLayer.stackStaccato`, `stackAtCenter` and `quantizeStaccatoCenterSs`), the reservation of an
ink box (`StaffExtents`), and two horizontal margins of the stackers. Step 3 places each member, and the class is
deleted when the last one moves. Step 2 adds no type for it.

`STAFF_TOP_Y_SS` and `STAFF_BOT_Y_SS` (`StackingUtils.java:49,56`) are `-Staff.STAFF_HALF_SS` and
`Staff.STAFF_HALF_SS` under second names, as the record's *Findings claimed* states. They and
`BOTTOM_STAFF_LINE_POSITION`, whose only reader is `STAFF_BOT_Y_SS` (`ide_find_references` on
`StackingUtils#BOTTOM_STAFF_LINE_POSITION`: one reference, `StackingUtils.java:56`), are deleted, and their readers
(`StackingUtils.java:62,64,105,113`) read `Staff.STAFF_HALF_SS`.

The other structure was to keep the class under the name of a concept, such as the geometry of the staff for
stacking. Its con: `reserveInk`, the staccato distances and the two margins are no function of the staff, so the
class would stay a bag under that name, and `VerticalStackingCalculator.java:102,112,133` would still read
`Staff.STAFF_HALF_SS` beside it.

### 3. `NoteAttachedStacker.NoteBounds` dissolves into `VerticalBand`

**Decision:** `NoteBounds` is deleted and `VerticalBand` gets `union(VerticalBand other)`. With D1,
`computeNoteBounds` goes, so the constructions left are the head band (`NoteAttachedStacker.java:254`) and the
degenerate band of a stem tip (`:290`).

`NoteBounds(double topSs, double botSs)` (`NoteAttachedStacker.java:243-248`) is a vertical span with a union.
`VerticalBand(double topSs, double bottomSs)` (`src/main/java/songscribe/layout/VerticalBand.java`) is the type of
that concept, and its constructor refuses a top below its bottom. The structure: `NoteBounds` is deleted,
`VerticalBand` gets `union(VerticalBand other)`, and `headBounds`, `computeNoteBounds`, `seedNoteBounds` and
`computePreviewDecorationLayouts` hold a `VerticalBand`. The four constructions (`NoteAttachedStacker.java:254,246,270,290`)
each give a top that is not below the bottom: the notehead offsets, a minimum and a maximum, a top and that top
plus a height, and one tip twice.

The other structure was to keep `NoteBounds`. Its con: `new NoteBounds(topSs, botSs)` takes two adjacent `double`s
with no check, so a transposed call at `:254` or `:270` compiles and reserves the note at the wrong edges, which
`VerticalBand` refuses.

D1 decides whether `headBounds` and `computeNoteBounds` stay; this entry holds for what stays.

### 4. `ElementAtColumn` and `NoteGeometry.centeredOverNotehead` move to `songscribe.layout.stacking`

Settled at the map of pass 18c (the record's *Findings claimed*). `ide_find_references` on
`songscribe.layout.ElementAtColumn` over `src/**` answered eight references: `NoteGeometry.java:107` and seven in
`NoteAttachedStacker.java` (`:35,234,331,340,345,371,412`). The structure: `ElementAtColumn` moves to
`songscribe.layout.stacking` and is package-private; `centeredOverNotehead` leaves `NoteGeometry` with it;
`NoteGeometry.getNoteheadCenterXSs` and `centeredOffsetSs` stay. Line 31 of `guides/subsystems/line-layout.md`,
which lists `ElementAtColumn`, is deleted. Step 3 decides which type of the package holds the operation.

### 5. Defect: the reservation of a tie leaves out its outline

**Decision:** The defect is that the reservation leaves out the outline. The fix takes no rise shift, no Y
translation and no X reach value: `TieLayout` owns its painted ink as one `Shape`, and the stacker reserves the
real outer edge of that shape.

1. `public TieLayout.inkSs()` answers the painted ink: the lens united with the stroke of its outline by the round
   pen `OUTLINE_THICKNESS_SS` wide (round caps, round joins), as one `java.awt.geom.Area`, so that its outline does
   not cross itself, as `ShapeProfile` requires. The `BasicStroke` is defined once, in `TieLayout`.
2. `TieRenderer.renderTie` fills `layout.inkSs()`. `TIE_OUTLINE_STROKE` and the `g2.draw` call are deleted.
   `lensSs()` and `OUTLINE_THICKNESS_SS` become private. The tests that read them read `inkSs()` instead
   (`TieLayoutTest.java:469,474` for the constant, `:544` for the lens).
3. `NoteAttachedStacker.seedTieBounds` reserves for each tie
   `ShapeProfile.outerEdge(tieLayout.inkSs(), tieLayout.side(), <tie flatness>)`, placed by
   `StaffExtents.reserveProfile(side, <left of the ink's bounds>, profile, <edge of the ink's bounds on the side of
   the arc>)`, as the staccato dot is reserved. `seedTieArcIntoExtents`, its sampling loop and
   `TIE_BOUND_MIN_SAMPLES` with its comment are deleted. The stacker reads no outline constant and no
   `outerCurve()`.
4. The tie flatness is a named constant of its own, 0.001 staff space, and not `ShapeProfile.FLATNESS_SS`, whose
   departure of twice 0.01 is as large as the defect. Twice 0.001 is no more than the sagitta of the 16 chords.
5. `outerCurve()` stays, for `HitRegionBuilder.java:197` and the tests that read it.

A mark over the middle of a tie stands 0.025 staff space farther, and up to about 0.018 more than that where its
footprint binds near an end of a short, steep tie. The edge pixels of a tie can differ in antialiasing, because the
ink is filled as one area. Both are for the visual gate.

`NoteAttachedStacker.seedTieBounds` (`NoteAttachedStacker.java:299-303`) reserves `TieLayout.outerCurve()`, which
its Javadoc states is the edge *without the outline* (`TieLayout.java:207-210`). The painted ink reaches
`TieLayout.OUTLINE_THICKNESS_SS / 2` farther (`TieLayout.java:88-90,212`). The fix: `TieLayout` answers the curve of
the outer edge of its painted ink, which is `outerCurve()` with its rise moved outward by `OUTLINE_HALF_WIDTH_SS`,
and `seedTieBounds` reserves that curve. A mark over a tie then stands 0.025 staff space farther from it. The
contract clause and the tests that the record names are the work of steps 4 and 5. D2 decides the X range.

### 6. `VerticalStackingCalculator` owns the order of the tiers, and no other class can run one

`calculate` (`VerticalStackingCalculator.java:55-120`) calls `seedNotesAndTies`, `stackArticulations`,
`stackTuplets`, `stackOuterScripts`, `stackRemaining` and `SystemStacker.stack` in the one order in which each tier
finds the reservations it clears (`NoteAttachedStacker.java:167-173,196-197`, `StructuralStacker.java:83,89-90`).
No type carries the order, and the constructors and these methods are `public`. `ide_find_references` on
`songscribe.layout.stacking.StructuralStacker`, with the package excluded, answered no Java reference; on
`SystemStacker` it answered one, `VerticalStackingCalculator.java:120`; on `NoteAttachedStacker`, with the package
excluded, it answered `ArticulationRenderer.java:51` (`articulationDirection`), `ElementFrame.java:107` and
`PreviewArticulationTest.java:88` (`computePreviewDecorationLayouts`), and `TieLayoutTest.java:526,550` (two
constants).

The structure: `VerticalStackingCalculator` is the owner. `StructuralStacker` and `SystemStacker` become
package-private classes, with package-private constructors and tier methods. `NoteAttachedStacker` stays `public`
for its two static members and its constants, and its constructor, `seedNotesAndTies`, `stackArticulations` and
`stackOuterScripts` become package-private.

The other structure was one type that takes the builder and exposes no step, with the three stackers as its
private parts. Its con: the three already are that to every caller outside the package once they are
package-private, and `calculate` reads the layers between the tiers (`:60-62,67-68,73,89-92,101-102,118-119`), so
the steps cannot close behind one call of another type.

### 7. `NoteAttachedStacker` owns the promise that the footprint of an articulation is its ink box

`ArticulationRenderer.render` (`src/main/java/songscribe/ui/renderer/ArticulationRenderer.java:51-63`) takes
`layout.xSs()` as the left edge of the ink. That holds because `stackStaccatoOnly` and `stackAccentAboveExtents`
give the footprint the width `articulation.getType().ink().widthSs()` (`NoteAttachedStacker.java:353,365-367,379`),
and `DisplacedDecorations.shifted` (`DisplacedDecorations.java:161-163`) keeps the width. `NoteAttachedStacker` is
the only producer of the layout of an articulation, so it is the owner. Step 3 decides whether a type can carry
it, and step 4 writes the clause otherwise.

### 8. What stays

- **`StaffAnchor`, `AlignedSide` and `InnerEdge` stay three types**, and their `double`s stay bare. Settled (the
  record's *Findings claimed*).
- **`KeySignExtents` stays a type apart from `StaffExtents`**, and no record holds the two. Settled (the same).
- **`StackingLayer.reserve` and `reserveTypeset` stay two methods**, and `expandedExtentYSs` stays beside
  `StaffExtents.innerEdgeYSs`. Settled (the same).
- **`NoteAttachedStacker` keeps `seedNotesAndTies` and `stackArticulations` as two calls.** Settled (the same).
- **The three stackers get no common interface.** What varies between them is not one operation: the calls of
  `NoteAttachedStacker` and `StructuralStacker` alternate (`VerticalStackingCalculator.java:56,71,80,85,95`), and
  each call has its own precondition, so a `stack()` of an interface would name none of them.
- **`DynamicGrouper.Member` stays a sealed interface of `OfHairpin` and `OfDynamic`.** The kind of the mark is what
  varies, and `StructuralStacker.resolvePlacement` (`StructuralStacker.java:209-216`) switches over it with no
  default. `OfDynamic` stays a class with a private constructor. Settled (the record's *Findings claimed*).
- **`DynamicGrouper.group` stays a static function in `layout/stacking`, and does not move onto `Line`.** It reads
  `DynamicGeometry` (`DynamicGrouper.java:97`), which is in `songscribe.layout`, and `songscribe.dom` does not
  depend on that package.
- **`StructuralStacker.DynamicPlacement` stays a private record of one member's demand**
  (`StructuralStacker.java:254-268`). It is not `InnerEdge`: it holds the edge that the member would have alone and
  the offset from the shared line, from which `innerEdgeFor` makes the `InnerEdge`.
- **`Outline` stays one record of a footprint and two profiles** (`Outline.java`). The accent takes a sloped inner
  profile with a flat outer one, and the staccato a flat inner one with a round outer one
  (`NoteAttachedStacker.java:357-358,384-385`), so the two edges are independent values.
- **`DisplacedDecorations` stays one type.** It reads the committed table and writes the displaced one, and holds
  no rule of stacking.
- **Dead members: none found.** Each member read for this document has a reader in production code; the queries
  are those of confirmations 1, 2, 4 and 6, and `ide_find_references` on `ElementColumn#absoluteBand()`,
  `NoteAttachedStacker#stackOuterScripts(StaffExtents)`, `NoteAttachedStacker#articulationDirection(NoteElement)`,
  `StackingContext#getColumns()`, `DynamicGrouper.Member.OfHairpin#range()` and `StackingUtils#STAFF_BOT_Y_SS`.
  No query was made for the private members or for the other constants of the package.
