# Findings, step 2: the class design of the tie curve

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

## Decisions

### D1. The type of the curve: a symmetric bow, or a curve of four points

**Decision:** structure A, with a signed change of the rise. `swollenBy(thicknessSs)` is
`withRiseShiftedBy(double riseDeltaSs)`: the same bow with `riseSs + riseDeltaSs`, in the sign of `riseSs`
(positive downward). `lensSs(double riseDeltaSs)` is the closed path that goes out along
`withRiseShiftedBy(riseDeltaSs)` and back along `withRiseShiftedBy(-riseDeltaSs)`. The outer curve of a tie
is `center.withRiseShiftedBy(arcSign * TIE_MID_THICKNESS_SS)`. A distance with no sign would need the sign
of the rise, which is not the direction of the arc where the width is zero or less. The bow holds no
thickness, because the stacker and the hit region read one curve.

The record claims that `LayoutResult.TieLayout` "needs a point type". Structure A gives it no point type.
That reverses a claimed finding, so the item is here and not under *Confirmations*.

The twelve `double`s of `TieLayout` (`layout/LayoutResult.java:493`) hold five free values. The one
writer (`layout/LayoutEngine.java:591-599`) passes `endpointYSs` for both end Ys, `outerCpYSs` for both
outer control Ys, `innerCpYSs` for both inner control Ys, and `cp1XSs` and `cp2XSs` twice each. The two
control Xs are `startXSs + indentSs` and `endXSs - indentSs` (`:559-560`). The two control Ys differ from
one shoulder Y by `TIE_MID_THICKNESS_SS` (`:578-579`).

**Structure A: a bow.** `shape.BezierBow` becomes a value type, in package `songscribe.shape`:

- State: `startXSs`, `endXSs`, `baseYSs`, `indentSs`, `riseSs`. `riseSs` is the signed distance from the
  baseline to the two control points, positive downward.
- `xAtSs(double t)` and `yAtSs(double t)`: the cubic evaluation of `NoteAttachedStacker.CubicAxis`
  (`layout/stacking/NoteAttachedStacker.java:375-387`).
- `APEX_RISE_FRACTION`: the `0.75` of `LayoutEngine.TIE_APEX_CONTROL_REACH` (`LayoutEngine.java:105`).
- `controlHullSs()`: the box of the four control points, which `HitRegionBuilder.tieBoundsSs`
  (`layout/HitRegionBuilder.java:330-336`) builds today.
- `swollenBy(double thicknessSs)`: the same bow with its control points `thicknessSs` farther from the
  baseline.
- `lensSs(double midThicknessSs)`: the closed path between this bow swollen by `midThicknessSs` and by
  `-midThicknessSs`. It replaces `BezierBow.lens` and its twelve parameters (`shape/BezierBow.java:49`).
- The static laws `height` and `indent` stay (`BezierBow.java:39,43`).

The tie type of C1 holds a `Line.TiePlacement` and one `BezierBow`, the center curve of the lens.

- Pro: a tie whose two ends differ in Y, or whose control points are not mirror images, cannot be built.
  `LayoutEngine.tieLineAvoidedHeightSs` (`:735`), `tieOuterEdgeDistSs` (`:771`) and
  `tieHeightForOuterEdgeDistSs` (`:775`) are correct only for such a curve, because `0.75` is the weight
  of two equal control Ys at `t = 0.5`.
- Pro: an outer and an inner curve that do not share their ends cannot be built.
- Pro: `shape` imports no `songscribe` package today, and `BezierBow` adds no import.
- Con: the constructor takes five adjacent `double`s. The one call site, the factory of the tie type, can
  transpose two of them. Step 3 decides the form.

**Structure B: four points.** A new record `shape.PointSs(double xSs, double ySs)`. `TieLayout` holds a
`TiePlacement` and six `PointSs`: start, end, two outer control points and two inner. The evaluation is a
static method of `BezierBow` over four `PointSs`, and `BezierBow.lens` takes six.

- Pro: the type can hold a curve that is not symmetric.
- Con: `LayoutEngine.tieLineAvoidedHeightSs` (`:731-768`) stays correct only while every writer passes
  equal control Ys and equal end Ys. No type states that.
- Con: the constructor of `TieLayout` takes six adjacent `PointSs`. A call site can transpose the outer
  and the inner control points, and the lens then has its thickness on the wrong side of the stroke.
- Con: no caller builds a curve that is not symmetric. The search of `slur` in `layout/`, `shape/`,
  `engraving/` and `ui/renderer/` (`ide_search_text`, case ignored) answers only
  `LayoutEngine.TIE_SLUR_MAX_FRACTION`.

**Structure C: `java.awt.geom.CubicCurve2D.Double`**, two for each tie.

- Con: its fields are public and not final, so a reader of a stored `LayoutResult` can change the curve.
- Con: it has no evaluation at `t`, so `CubicAxis` stays in the stacker.

## Confirmations

**Decision:** confirmed as written, except the entry that carries its own line.

### C1. One top-level type is the geometry of a tie and the stored result

`LayoutResult.TieLayout` becomes the top-level `layout.TieLayout`, in package `songscribe.layout`, as
`SlideLayout` is (`layout/SlideLayout.java:38`). `LayoutResult` stores it. Its members:

- `static TieLayout of(Line.TiePlacement placement, LineColumns columns, LineCrossingLimits crossingLimits)`:
  the body of `LayoutEngine.tieLayout` (`LayoutEngine.java:486-600`).
- Private: `TieAttachment` (`:603`), `tieStartXSs`, `tieEndXSs`, `tieEndpointXSs`, `tieSeatSs`,
  `tieSeatRowHasDot`, `tieLineAvoidedHeightSs`, `tieOuterEdgeDistSs`, `tieHeightForOuterEdgeDistSs`
  (`:608-776`).
- The constants of `LayoutEngine.java:76-114`, with `NOTE_HEAD_GAP_SS`.
- `placement()`, `startXSs()`, `endXSs()`, and the curve that D1 settles.

`LayoutEngine.calculateTies` (`:478`) keeps the loop and calls `TieLayout.of`.

Evidence: `ide_find_references` of `LayoutResult.TieLayout` answers one constructor call
(`LayoutEngine.java:591`) and three production readers (`NoteAttachedStacker.java:336`,
`HitRegionBuilder.java:330`, `ui/renderer/TieRenderer.java:66`).

The structure that is ruled out: `LayoutResult.TieLayout` stays a record, and a class `TieGeometry` holds
the computation. The canonical constructor of a public record is public. Each of the three readers, and
each test, can then build a tie that the rules of `tieSeatSs` did not seat.

Dependency direction: `layout.TieLayout` reads `shape.BezierBow`, `dom` and `engraving`.
`layout.stacking.NoteAttachedStacker` and `ui.renderer.TieRenderer` read `layout.TieLayout`. `layout` reads
`shape` today (`LayoutEngine.java:46`). No new direction appears.

### C2. Every tie constant goes to `TieLayout`, and two visibilities narrow

**Decision:** as written, except `TIE_APEX_CONTROL_REACH`. It goes to `BezierBow` as the public
`APEX_RISE_FRACTION`, as C3 states, and `TieLayout` reads it.

- `TieRenderer.java:51` reads `TieLayout.TIE_OUTLINE_THICKNESS_SS`.
- `LineCrossingLimits.forTies` (`layout/LineCrossingLimits.java:65`) reads `TieLayout.NOTE_HEAD_GAP_SS`, as
  the record states. `TieLayout.of` takes a `LineCrossingLimits`, so the two types still name each other.
  The rule that a tie keeps its notehead gap at the end of a line is a rule of `LineCrossingLimits`
  (`LineCrossingLimits.java:31-32`), and the gap is a value of the tie. An `of` that takes the two limits
  as `double`s is ruled out: a call site can transpose `entryXSs` and `exitXSs`.
- `STAFF_LINE_TIE_CLEARANCE_GAP_SS` is `public` (`LayoutEngine.java:91`), and `TIE_HEIGHT_LIMIT_SS`,
  `TIE_RATIO`, `TIE_SLUR_MAX_FRACTION`, `TIE_DOT_ROW_NUDGE_SS`, `TIE_OUTER_STAFF_LINE_SEAT_SS`,
  `TIE_OUTER_EDGE_LINE_CLEARANCE_SS`, `TIE_HEIGHTENED_INK_HEIGHT_SS`, `TIE_APEX_CONTROL_REACH` and
  `TIE_MID_THICKNESS_SS` are package-private. All become `private`. Evidence: `ide_search_text` of the
  regex `TIE_[A-Z_]+|NOTE_HEAD_GAP_SS|STAFF_LINE_TIE_CLEARANCE_GAP_SS` over `src/**`, without
  `LayoutEngine.java`, answers only `TieRenderer.java:51` (`TIE_OUTLINE_THICKNESS_SS`),
  `LineCrossingLimits.java:65` and `src/test/java/songscribe/layout/LineCrossingLimitsTest.java:243`
  (`NOTE_HEAD_GAP_SS`).

### C3. The Bezier evaluation is stated twice, and `BezierBow` owns it

- `NoteAttachedStacker.CubicAxis.at` (`NoteAttachedStacker.java:375-387`) evaluates the cubic.
- `LayoutEngine.TIE_APEX_CONTROL_REACH = 0.75` (`LayoutEngine.java:105`) is that evaluation at `t = 0.5`
  with two equal control values: `3 · (1/2)³ · 2`. Its readers are `:114`, `:735`, `:771` and `:775`. It has
  no Javadoc.

Both go to `shape.BezierBow`: the evaluation as `xAtSs` and `yAtSs`, the fraction as a named constant.
`CubicAxis`, `evaluateBezierXSs` and `evaluateBezierYSs` (`NoteAttachedStacker.java:361-387`) are deleted.
The two methods are package-private, and the search of `evaluateBezier[XY]Ss` over `src/**` answers only
`NoteAttachedStacker.java:342-348`.

The structure that is ruled out: the evaluation on `TieLayout`. Its contract names no tie, and
`TieLayout` would be two concepts: a cubic bow, and the place of a tie on a line.

### C4. Three readers take the outer curve from `TieLayout`

Each reader picks the outer curve out of the twelve components by hand today:

- the stacker: `startXSs`, `cp1XSs`, `cp2XSs`, `endXSs` and the four Ys (`NoteAttachedStacker.java:362-370`);
- the hit region: the same eight (`HitRegionBuilder.java:332-335`);
- the renderer: all twelve, in the parameter order of `BezierBow.lens` (`TieRenderer.java:71-78`).

`TieLayout` gets `outerCurve()`, a `BezierBow`, and `lensSs()`, the closed path. The stacker samples
`outerCurve()`. `HitRegionBuilder.tieBoundsSs` is deleted, and `addTies` (`HitRegionBuilder.java:217`)
registers `outerCurve().controlHullSs()`. `TieRenderer.renderTie` fills and strokes `lensSs()`.

What stays:

- The hit region is the hull of the control points, not the ink. The Javadoc of `addTies`
  (`HitRegionBuilder.java:216`) states it at the start commit.
- The reservation of the stacker follows the outer curve and does not add the half of
  `TIE_OUTLINE_THICKNESS_SS` that the renderer strokes outside it (`NoteAttachedStacker.java:342-350`,
  `TieRenderer.java:84-85`). To add it moves each mark over a tie by 0.025 staff space.
- The sample count (`TIE_BOUND_MIN_SAMPLES`, `NoteAttachedStacker.java:149,340`) and the `Chord`s stay in
  the stacker. `Chord` is `layout.Chord`, and `shape` must not read `layout`.

### C5. `TieLayout.LINE_ORDER` and its sort are dead

Delete `TieLayout.LINE_ORDER` (`LayoutResult.java:503-505`) and the `sorted` call (`LayoutResult.java:92`).

Evidence: `ide_find_references` of `LayoutResult.Builder#addTieLayout` answers one caller,
`LayoutEngine.java:482`, inside the loop over `Line.ownedTies()` (`:481`). `ownedTies` lists the entering
half first, then the tie of each note in element order (`dom/Line.java`, `ownedTies`). That is the order
of `LINE_ORDER`: `range().begin()` ascending, and the half that does not hold its anchor first. The sort
changes nothing. The `@return` of `LayoutResult.tieLayouts()` (`LayoutResult.java:218`) links the
comparator, and then names the order of `Line.ownedTies`.

### C6. Nothing varies, and no hierarchy is added

- A whole tie and a half of a broken tie are one computation. They differ only in where each end X comes
  from, which `placement.holdsAnchor()` and `holdsEnd()` select (`LayoutEngine.java:548-553`). `TieLayout`
  gets no subtype, unlike the sealed `SlideLayout`, whose two forms are drawn differently.
- `TieAttachment` stays an enum of two values (`LayoutEngine.java:603`).
- `BezierBow` gets no interface and no slur form. Its only readers are `LayoutEngine.java:558,575` and
  `TieRenderer.java:71` (`ide_find_references` of `songscribe.shape.BezierBow`).
- No type is added for the columns of the two ends, as the record states.

### C7. `TieLayout` owns the invariant that a drawn tie has a positive width

No type carries it. `NoteAttachedStacker.seedTieBounds` skips a tie whose `endXSs - startXSs` is zero or
less (`NoteAttachedStacker.java:315-319`). `LayoutEngine.tieLayout` builds that tie without a check
(`:555`), `TieRenderer` draws it, and `HitRegionBuilder` registers it. The owner is the factory
`TieLayout.of`, as `SlideLayout.Glissando.between` owns the least length of a glissando
(`SlideLayout.java:119-131`). Step 3 decides whether a line can produce such a tie, and the form.
