# Findings — step 2, Class design

## Decisions

None.

## Confirmations

**Decision:** confirmed as written, except confirmations 1, 2 and 5, which carry their own line.

### 1. The regions of one mark get a type

**Decision:** confirmed, corrected. The mark of an ending is the whole ending, not one bracket:
`EndingBracketGeometry.computeCollisionRegions` returns one bracket's regions, and
`StructuralStacker.java:553-559` joins both brackets. That join is ending geometry, so it moves to
`EndingBracketGeometry`, which becomes the producer of the whole ending's regions and returns the new
type. The new type has four construction sites today, not three (`SystemStacker.java:107,125,210`,
`StructuralStacker.java:564`). A third alternative is ruled out: `StackingLayer` shifting the offsets
itself. `MetronomeContent.java:280` shifts its `items` by the same `topYSs`, and the items are drawn
from the placed Y, so a shift in the reader separates the ink from the reservation. The same con rules
out a constructor that shifts the regions without a word.

The concept "the collision regions of one composite mark" has no type: it travels as
`List<CollisionRegion>` from three producers to one reader, and carries two invariants that each
producer keeps by hand.

- **Not empty.** `StackingLayer.stackAboveWithRegions` starts `elementYSs` at `Double.MAX_VALUE`
  (`StackingLayer.java:193`) and lowers it once per region, so an empty list returns a
  placement at `Double.MAX_VALUE`. `MetronomeContent.Builder.build` (`MetronomeContent.java:273-276`)
  throws on an empty list; nothing else checks.
- **The highest region starts at offset 0.** Stated as prose at `StackingLayer.java:183-186` and in
  the `regions` clause of `MetronomeContent` (`MetronomeContent.java:53-54`). Kept by
  `MetronomeContent.Builder.build` with `translateYSs(-topYSs)` (`MetronomeContent.java:281`), by
  `EndingBracketGeometry.computeCollisionRegions` through the literal `0` of the arm
  (`EndingBracketGeometry.java:202-203`), and by `SystemStacker.stackAttribution` through
  `new CollisionRegion(0, 0, …)` (`SystemStacker.java:126`). The reader depends on it: the returned
  placement's Y is "the top edge of the mark" only when it holds. `MetronomeContentTest.java:109`
  tests it for one producer.

**Structure.** A new type in `songscribe.layout`, beside `CollisionRegion`, holds the regions of one
mark and owns both invariants; no instance exists that breaks either. `MetronomeContent.regions`,
the argument of `StackingLayer.stackAboveWithRegions`, and the value that
`StructuralStacker.stackEndings` (`StructuralStacker.java:553-565`) and
`SystemStacker.stackAttribution` build become this type. `CollisionRegion` stays the element type.
`guides/subsystems/vertical-stacking.md` lists the new type under *Membership*. Step 3 decides the
form of the construction and which operations move onto the type.

**Ruled out: leave the list, and keep the invariants as Javadoc.** Three producers then each keep
"not empty" and "highest at 0" by convention, a fourth producer can pass a list whose highest region
is not at 0 and get a placement whose Y is above the mark's ink, and the test at
`MetronomeContentTest.java:109` covers only one of the three.

**Ruled out: carry the type forward to Stacking (18n)**, where its reader is reviewed. Typeset
content (18g) and Span geometry (18i) would then write the contract of `MetronomeContent.regions`
and of `computeCollisionRegions` against a list, and 18n would rewrite both. The same order argument
settled decision 1 of `findings-1.md`.

### 2. `Footprint` owns the order of its two numbers

**Decision:** confirmed, with one fact corrected: the subtraction is in `Endpoints.widthSs()` and
`InkExtent.widthSs()`; the stackers only pair the left edge with the width
(`StructuralStacker.java:485`, `NoteAttachedStacker.java:599`). A left/right pair to a footprint is a
function of `Footprint`'s value.

`new Footprint(double, double)` takes two adjacent `double`s that a call site can transpose with no
compile error. `ide_find_references` on `songscribe.layout.Footprint` shows 16 construction sites in
production. Two of them hold a left and a right edge and subtract by hand to get the width
(`StructuralStacker.java:485` through `HairpinEndpoints.Endpoints.widthSs`, and
`NoteAttachedStacker.java:599` through `TrillGeometry.InkExtent.widthSs`), so the left/right pair and
the left/width pair both reach the constructor. The owner of the invariant is `Footprint`. Step 3
decides the form.

### 3. `CollisionRegion` owns the order of its four numbers

`new CollisionRegion(double, double, double, double)` takes four adjacent `double`s. Eight production
sites construct one: `EndingBracketGeometry.java:202,210,214,221`, `MetronomeContent.java:226,259`,
`SystemStacker.java:126` and `CollisionRegion.java:12` (`ide_find_references` on
`songscribe.layout.CollisionRegion`). The owner of the invariant is `CollisionRegion`. Step 3 decides
the form.

### 4. `CollisionRegion` does not hold a `Footprint`

A region's `xOffsetSs` and `widthSs` are a horizontal extent, and `StackingLayer.java:199,216` turn
them into a `Footprint`. They stay two components of `CollisionRegion`. A `Footprint`'s `xSs` is
absolute on the line: `StaffExtents.ySet` and `yGet` (`StaffExtents.java:168,218`) clamp it to the
line as it is. A region's X is an offset from its mark. A `Footprint` component inside
`CollisionRegion` would be a relative X in the type that every reader takes as absolute.

### 5. `CollisionRegion` is not a `BBox`

**Decision:** confirmed, for another reason: `BBox` is a glyph's ink, and a region is a reservation
that need not be ink — a text region is the font's line box (`MetronomeContent.java:49-52`). The "two
origins" reason below is weak, because `BBox` does not assume that the box holds its origin.

`BBox` is a glyph's box about the glyph's origin (`AccidentalGeometry.getAccidentalBoundsSs` returns
one, and `VerticalStackingCalculator.seedAccidentals` adds the note's center to its Y). A
`CollisionRegion` is measured rightward and downward from the top-left corner of a mark that has no
glyph origin. The two stay separate types: a shared type would have two origins.

### 6. Nothing varies in `Footprint` or `CollisionRegion`

Both are records with no subtype and no interface, and stay so. Every reader of a `Footprint`
(`StaffExtents.ySet`, `StaffExtents.yGet`, `Outline`, `StackingLayer`) treats all footprints alike,
and `StackingLayer.stackAboveWithRegions` treats all regions alike. A reservation that slopes or
follows a shape is a `Chord` or a `StaffExtents.Profile`, not a kind of `Footprint`.

### 7. `ElementAtColumn` stays as it is, with its type parameter

Decision 2 of `findings-1.md` moves it in 18n; this step changes nothing in it. What varies is the
element type, and both forms have a caller: `ElementAtColumn<NoteElement>` at
`NoteAttachedStacker.java:434,467`, where the body needs a note (`articulationDirection`,
`getStaffPosition`, `NoteAttachedStacker.java:440-451`), and `ElementAtColumn<StaffElement>` at
`NoteAttachedStacker.java:523`, where `ElementColumn.getElement()` returns a `StaffElement`. It is
not folded into `ElementColumn`: `NoteAttachedStacker.computePreviewDecorationLayouts`
(`NoteAttachedStacker.java:239`) has a note and an X and no column. It carries no invariant: any
element with any X is usable.

### 8. No dead member

- `Footprint.xSs`, `Footprint.widthSs`: read at `StaffExtents.java:168-172,218-221`,
  `StackingLayer.java:192,327-328`, `Outline.java:35`.
- `CollisionRegion.xOffsetSs`, `yOffsetSs`, `widthSs`, `heightSs`: read in
  `StackingLayer.stackAboveWithRegions`.
- `CollisionRegion.translateYSs`: `ide_find_references` on
  `songscribe.layout.CollisionRegion#translateYSs` returns one caller, `MetronomeContent.java:281`.
- `ElementAtColumn.element`, `columnXSs`: read at `NoteGeometry.java:122` and
  `NoteAttachedStacker.java:440,473`.
