# Design Pass 18c3 — Step 2 findings: class design of Slide geometry

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. The stored slide becomes a sealed type with one case for each slide kind

**Decision:** `SlideLayout` is a top-level sealed interface in `songscribe.layout`, and permits the records
`SlideLayout.Glissando` and `SlideLayout.Fall`. `LayoutResult` only stores it. The rest is as written. Nested
in `LayoutResult`, it would make `LayoutResult` and `SlideGeometry` depend on each other, because `Glissando`
owns the minimum length (item 11). `LayoutResult` already stores top-level types, such as `StaffHeader`.

**Structure.** `LayoutResult.SlideLayout` becomes a sealed interface that permits two records,
`SlideLayout.Glissando` and `SlideLayout.Fall`. `SlideGeometry.Endpoints` dissolves into
`SlideLayout.Glissando`. `SlideGeometry` keeps no result type. Its two computations return
`SlideLayout.Glissando` (nullable, as today) and `SlideLayout.Fall`. `ofGlissando` and `ofFall` go.

**Evidence.**

- What varies in this system is the slide kind. `Slide` has two values, and each has its own geometry.
- `SlideLayout` holds the two kinds as two nullable components, and its Javadoc states "Exactly one
  component is ever populated" (`layout/LayoutResult.java:480-497`). A `SlideLayout` with both null or both
  set compiles.
- Every reader tests for null to find the kind: `layout/HitRegionBuilder.java:144-156`,
  `ui/renderer/SlideRenderer.java:223-227` and `:253`, `src/test/java/songscribe/e2e/HitRegionDriver.java:77-80`.
- `SlideLayout.ofGlissando` only wraps an `Endpoints` (`LayoutResult.java:491-493`). The wrapper adds no
  fact, so the two types are one concept.
- `Endpoints` is constructed in one place, `layout/SlideGeometry.java:137`. Query: `ide_find_references` on
  `songscribe.layout.SlideGeometry` shows no other construction, in production or tests.
- The form exists in the same file: `LayoutResult.DecorationLayout` is a sealed interface with one record for
  each kind (`LayoutResult.java:505-507`).

**Other structures, and the con of each.**

- Keep `SlideGeometry.Endpoints` and add `SlideLayout.Glissando(Endpoints)`. The case would wrap one record
  and add nothing, and each reader would unwrap it (`HitRegionBuilder.java:158`, `SlideRenderer.java:253`).
- Put the sealed type in `SlideGeometry` and store it in `LayoutResult`. The stored results of the other
  marks are nested in `LayoutResult` (`TieLayout`, `DecorationLayout`), and the register keeps
  `LayoutResult.TieLayout` as the stored result when the tie curve gets its geometry type. This one result
  would be the exception.

This reaches `LayoutResult.java`, which is a file of pass 18m, and the readers named above.

### 2. The fall gets a type

**Decision:** `SlideLayout.Fall(double originXSs, double originYSs)` in layout space. It answers
`inkBoundsSs()`, and it owns the fall glyph as a public constant that `SlideRenderer` and
`ElementColumnBuilder` read. The preview shift moves the origin.

**Structure.** `SlideLayout.Fall` is a record of the fall glyph's draw origin in layout space. It answers
the ink rectangle of the glyph. `SlideGeometry.computeFallBoundsSs` returns it in place of a
`Rectangle2D.Double`.

**Evidence.**

- The fall has no type today. It is a bare `Rectangle2D.Double` (`SlideGeometry.java:140`,
  `LayoutResult.java:489`).
- The rectangle is the draw origin moved by the glyph bbox (`SlideGeometry.java:141-154`). The renderer
  undoes the move to get the origin back (`SlideRenderer.java:349-352`). The same bbox arithmetic is
  written in both directions.
- The renderer rebuilds the rectangle by hand to shift a fall (`SlideRenderer.java:237-238`).
- The hit region and the e2e driver need the rectangle (`HitRegionBuilder.java:144-148`,
  `HitRegionDriver.java:79-80`). The renderer needs the origin. A type that holds the origin and answers
  the rectangle gives each reader its value with no inverse.

**Other structure, and its con.** Keep `Rectangle2D.Double` as the component of `Fall`. The inverse at
`SlideRenderer.java:349-352` stays, and it must name the same glyph as `SlideGeometry.java:147` for the
drawn glyph to land on the hit rectangle.

### 3. `NoteContext` is renamed to what it holds

**Decision:** `SlideGeometry.NoteAnchors(Footprint inkExtent, double centerYSs)`. The two X values are the ink
span of the note on the line, which `Footprint` models. Three adjacent `double` components could be transposed.

**Structure.** `SlideGeometry.NoteContext` becomes `SlideGeometry.NoteAnchors`, with the components
`centerYSs`, `leftXSs` and `rightXSs`. It stays nested in `SlideGeometry`.

**Evidence.**

- The record holds the points of a note where a slide attaches. "Context" names no concept.
- `glissRightXSs` is read for a fall, not only for a glissando (`SlideGeometry.java:141`).
- No code outside `SlideGeometry` reads a component. Queries: `ide_find_references` on
  `NoteContext#cySs` and `NoteContext#glissRightXSs` answer only `SlideGeometry.java:66-68`, `:106-109`
  and `:141-142`. `LayoutEngine` and `SlideRenderer` only pass the record back.

**What stays.** The record stays a public type. The other form passes the note, its X and its `Beaming`
for each of two notes into the glissando computation. That is six parameters, and a call site could
transpose the two X values.

### 4. Dead: `NoteContext.shiftedX`

**Deletion.** Delete the method.

**Evidence.** `ide_find_references` on `songscribe.layout.SlideGeometry.NoteContext#shiftedX` answers 0
usages. `SlideRenderer` adds the preview shift to the element X before it builds the record
(`SlideRenderer.java:272-277`).

### 5. Dead: the component `NoteContext.note`

**Deletion.** Delete the component.

**Evidence.** `ide_find_references` on `songscribe.layout.SlideGeometry.NoteContext#note` answers one
usage, `SlideGeometry.java:65`, inside `shiftedX`, which item 4 deletes.

### 6. Dead: the parameter `middleLineYSs` of `noteContextAt`

**Deletion.** Delete the parameter and its `@param`. Delete `SlideRenderer.LAYOUT_MIDLINE_Y_SS`
(`SlideRenderer.java:51`), which exists only to fill it. The anchors are then always in layout space.

**Evidence.** `ide_find_references` on `songscribe.layout.SlideGeometry` shows three calls of
`noteContextAt`. Each passes zero: `LayoutEngine.java:751-752` passes the literal `0`, and
`SlideRenderer.java:205-206` and `:272-277` pass `LAYOUT_MIDLINE_Y_SS`, which is `0.0`. The renderer
converts to component space later, when it draws (`SlideRenderer.java:327-330`, `:351-352`).

The deletion also removes the two adjacent `double` parameters `elementXSs` and `middleLineYSs`, which a
call site could transpose.

### 7. What stays: one class for both slide kinds

`SlideGeometry` is not split into a glissando class and a fall class. Both computations start from the
same anchors of the same note (`SlideGeometry.java:106-107`, `:141-142`), and `LayoutEngine.calculateSlides`
builds the anchors once before it switches on the kind (`LayoutEngine.java:714-716`).

### 8. What stays: a final class of static methods, with no interface

`SlideGeometry` stays a final class with a private constructor and static methods. It holds no state. The
sibling types have the same form: `NoteGeometry`, `DotGeometry`, `StemGeometry` and `TrillGeometry`. Nothing
varies that an interface would carry: the kind is a closed enum of two values, and item 1 gives the result
its two cases.

### 9. What stays: the source of a note's X is not abstracted

`noteContextAt` takes the element X as a number. The layout reads it from `ColumnsByElement`
(`LayoutEngine.java:749`). The renderer reads it from `LayoutResult` and adds a preview shift
(`SlideRenderer.java:272-277`), or takes the X of a preview element that is on no line
(`SlideRenderer.java:205-206`). An interface over the three sources would have one method that returns the
number each caller already holds.

### 10. What stays: `Beaming` is passed beside its note

`noteContextAt` keeps `Beaming` as a parameter beside the `NoteElement`. The record of this pass claims
this under *Findings claimed*, and the register keeps the item for pass 18f.

### 11. Owners of the invariants that no type carries

**Decision:** as written, with a fourth invariant: the drawn fall, its hit rectangle and its reservation use one
glyph. Owner: `SlideLayout.Fall`.

Step 3 decides the form of each.

- **The angle and the length of a glissando agree with its two points.** Owner: `SlideLayout.Glissando`.
  Today `Endpoints` stores all six values (`SlideGeometry.java:73-76`). `HitRegionBuilder.glissandoStripSs`
  reads the start, the angle and the length (`HitRegionBuilder.java:338-350`), and
  `SlideRenderer.drawGlissando` reads the two points (`SlideRenderer.java:327-330`).
- **A stored glissando is at least `MIN_RECT_LENGTH_SS` long.** Owner: `SlideLayout.Glissando`. Today the
  check is in `computeEndpoints` (`SlideGeometry.java:131-133`), and the public record constructor accepts
  any length.
- **A note has exactly one stored slide kind.** Owner: `SlideLayout`. Item 1 retires it.
