# Design pass 19d — findings of step 2

Paths are under `src/main/java/songscribe/` unless they start with `src/` or `guides/`. A reference
count comes from `ide_find_references` on the named symbol, over the whole project.

## Class design

### Decisions

#### D1. `shape/EndingBracketShape`: a type of its own, or part of `layout/BracketRange`

**Decision:** B. `shape/EndingBracketShape.java` is deleted. `Closure` becomes the nested enum
`BracketRange.Closure`. `BracketRange.pathSs()` takes no parameter and returns the `Point2D[]`
polyline (left leg bottom, left corner, arm end, and the right leg bottom only when closed), with the
Y of the arm's path as zero. `BracketRange.outlineSs()` becomes private, because its one reader left
is `computeBracketRegions` (`ide_find_references` gives that and `EndingRenderer.java:70`), and
`pathSs()` and the regions both derive from it. The three test classes that name the enum
(`BracketRangeTest`, `EndingInkRectTest`, `EndingBracketGeometryTest`) name `BracketRange.Closure`.

`EndingBracketShape` holds one function, `points(Rectangle2D outlineSs, Closure closure)`
(`shape/EndingBracketShape.java:47`), and the enum `Closure` (`:36`). `points` has one caller,
`ui/renderer/EndingRenderer.java:76`, and both of its arguments come from one `BracketRange`:
`bracket.outlineSs()` and `bracket.closure()`. `Closure` is a component of `BracketRange`
(`layout/BracketRange.java:38`), and `EndingBracketGeometry` (`layout/EndingBracketGeometry.java:122`,
`:144-145`) is the only production code that makes one. `BracketRange.outlineSs` already depends on
the closure (`layout/BracketRange.java:130-132`: the right edge is half a stroke further on an open
bracket), and `BracketRange.computeBracketRegions` (from `:152`) states the same strokes a second
time, as ink boxes: arm, left leg, and a right leg only when closed.

- **Structure A — the type stays in `shape`.** `EndingBracketShape` keeps `points` and `Closure`.
  Which code calls `points` is then a placement, for step 3.
  - Pro: `layout` already takes outlines from `shape` (`layout/TieLayout.java:152`,
    `layout/stacking/NoteAttachedStacker.java:100`). The precedent does not reach this type:
    `dom/ArticulationType.java:44` reads `AccentShape` and `dom` cannot import `layout`, and
    `BezierBow` is a general curve that two layout types hold. Nothing outside `layout` and the one
    renderer reads `EndingBracketShape`.
  - Con: `points` takes the outline and the closure as two values, and only a `BracketRange` holds
    a pair that agrees. An outline of a closed bracket passed with `Closure.OPEN` draws an arm that
    ends half a stroke short of the ink that `BracketRange.Pair.inkFootprint`
    (`layout/BracketRange.java:83-87`) reports. The signature cannot refuse that call.
- **Structure B — the type dissolves into `BracketRange`.** `Closure` becomes
  `BracketRange.Closure`. `points` becomes `BracketRange.pathSs()`, with no parameter, beside
  `outlineSs()` and `labelOriginSs(Slot)`, with the Y of the arm's path as zero as they have it.
  `shape/EndingBracketShape.java` is deleted. `layout` no longer imports `shape` for an ending.
  - Pro: the bracket's strokes and their ink boxes are then in one type, and no call can pair an
    outline with the wrong closure.
  - Con: No real downside found. `shape` imports no project package, and this takes nothing from it
    that another package reads: the query on `EndingBracketShape` gives `layout/BracketRange`,
    `layout/EndingBracketGeometry`, `ui/renderer/EndingRenderer`, and three test classes under
    `src/test/java/songscribe/layout/`.

Leaning to B, because `points` is a function of one `BracketRange` and of nothing else, which is
the placement rule of `~/.claude/guides/design.md`, *Extraction*. Not certain, because A is the form
the tie and the accent have.

#### D2. `shape/TupletBracketShape`: a type of its own, or part of `layout/TupletGeometry.BracketFrame`

**Decision:** B. `shape/TupletBracketShape.java` is deleted. `BracketFrame.leftArmPathSs(double
gapLeftXSs)` returns arm bottom (`leftArmXSs`, `armInkBottomYAtSs(leftArmXSs)`), corner
(`leftArmXSs`, `bracketLineYAtSs(leftArmXSs)`), gap edge (`gapLeftXSs`,
`bracketLineYAtSs(gapLeftXSs)`). `rightArmPathSs(double gapRightXSs)` returns gap edge, corner, arm
bottom, mirrored. Both are in layout space. The renderer draws the whole tuplet, its number
included, under one `g2.translate(0, invariants.middleLineYSs())` inside its `GraphicsState.save`
scope, and converts no Y. `leftArmXSs`, `rightArmXSs`, `bracketLineYAtSs` and `armInkBottomYAtSs`
stay public, because `HitRegionBuilder.tupletHitShapeSs` reads them.

`TupletBracketShape` holds `leftArm(Line2D lineSs, double armBottomYSs)` and
`rightArm(Line2D lineSs, double armBottomYSs)` (`shape/TupletBracketShape.java:40`, `:54`). Each has
one caller, `ui/renderer/TupletRenderer.java:124` and `:130`. Each argument there is built from
queries on one `BracketFrame`: `leftArmXSs`, `rightArmXSs`, `bracketLineYAtSs`, `armInkBottomYAtSs`
(`ui/renderer/TupletRenderer.java:105-118`), and the two edges of the gap for the number.
`layout/HitRegionBuilder.java` `tupletHitShapeSs` builds the outline of the same bracket from the
same four queries.

- **Structure A — the type stays in `shape`.** Which code calls it is a placement, for step 3.
  - Pro: the form of `BezierBow` and `AccentShape`, as in D1.
  - Con: in `leftArm` the corner is `P1` of the line and the gap edge is `P2`; in `rightArm` the
    gap edge is `P1` and the corner is `P2` (`shape/TupletBracketShape.java:36-38`, `:50-52`). A
    line passed with its ends the other way round compiles, and draws the vertical arm at the gap.
- **Structure B — the type dissolves into `BracketFrame`.** `BracketFrame` gets
  `leftArmPathSs(double gapLeftXSs)` and `rightArmPathSs(double gapRightXSs)`, each a `Point2D[]`
  in layout space: arm bottom, corner, gap edge. `shape/TupletBracketShape.java` is deleted.
  - Pro: the caller passes one X for each arm, and no `Line2D` whose ends have a role.
    `TupletRenderer.java:108-118` goes: six conversions of a Y that the frame gave.
  - Con: No real downside found. The paths are in layout space, so the renderer draws them under a
    translation by `LineInvariants.middleLineYSs`, as `ui/renderer/TieRenderer.java:54` does for the
    tie.

Leaning to B for the reason of D1. The same doubt holds.

### Confirmations

**Decision:** confirmed as written, except the entries that carry their own **Decision:** line.

#### C1. Each of the six renderers becomes a class of static methods with one entry

`BeamGroupRenderer`, `TieRenderer`, `HairpinRenderer`, `TrillRenderer`, `TupletRenderer` and
`EndingRenderer` lose `INSTANCE` and `getInstance()`, and keep a private constructor. Each gets one
entry, `static void render(LineInvariants invariants, Graphics2D g2)`, which draws every mark of its
kind on the line. It replaces `renderBeams` (`ui/renderer/BeamGroupRenderer.java:68`), `renderTie`
(`TieRenderer.java:52`), `renderHairpinsFromLine` (`HairpinRenderer.java:89`),
`renderTrillsFromLine` (`TrillRenderer.java:47`), `renderTupletsFromLine` (`TupletRenderer.java:48`)
and `renderEndings` (`EndingRenderer.java:47`). The loops of
`ui/component/score/LineRenderer.java:225-231` and `:233-239` move into `BeamGroupRenderer.render`
and `TieRenderer.render`, and each of the six methods of `LineRenderer` (`:225-258`, `:269`) becomes
one static call. Every other method of the six renderers becomes private and static;
`BeamGroupRenderer.getBeamHighlightColor` (`:89`) has one reference, at `:69`.

- Evidence: the record's *Findings claimed* gives the form and the order of parameters. The query on
  each renderer class gives one reference outside its own file, in `LineRenderer`.
- Ruled out: an entry for one mark, with the loop in `LineRenderer`. The subject of four of the
  renderers is a mark with its layout, a pair that only `LayoutResult.decorationLayouts()` holds, so
  `LineRenderer` would name the store of each kind, as it does today for two
  (`LineRenderer.java:228`, `:236`), and the renderer of the kind would name it too.

#### C2. `GlyphRun.Span` dissolves into `layout/Footprint`

`GlyphRun.Span(leftXSs, rightXSs)` with `widthSs()` (`ui/renderer/GlyphRun.java:45-50`) is the
horizontal extent that `Footprint(xSs, widthSs)` with `rightXSs()` and `Footprint.spanning(left,
right)` already is (`layout/Footprint.java`). `GlyphRun.startingAt` takes a `Footprint`.
`TrillRenderer.java:87` passes `Footprint.spanning(...)`, and `src/test/java/songscribe/ui/renderer/GlyphRunTest.java`
builds its spans the same way.

- Evidence: `TrillRenderer.java:57` holds the trill's extent as a `Footprint` and `:87` copies its
  right edge into a `Span`. `ui/renderer/LyricConnectorRenderer.java:47` holds the extent of a
  hyphen run as a `Footprint`. The query on `GlyphRun` gives `TrillRenderer` and `GlyphRunTest` as
  the only users of `Span`.
- Ruled out: keeping `Span`. It is a second type for one concept, and each new caller of
  `GlyphRun` converts a `Footprint` into it by hand.

#### C3. `BeamGroupRenderer.BeamType` dissolves into `dom/Beam.Stub`

**Decision:** `BeamType` is deleted, and no method takes a mode. A private method of `BeamDrawing`
gives the beam `Shape` from the ink `Footprint` of the ends and the `BeamLevel`. `drawRun` computes
`ends.inkFootprint(direction, layoutResult)` and paints the shape. `drawStub` has one `switch` on
`member.stub()`, whose arm computes the footprint of that side's `BeamEnds` and the X of the clip's
left edge (`LEFT`: `footprint.rightXSs() - BEAM_STUB_SS`; `RIGHT`: `footprint.xSs() - CLIP_SLOP_SS`),
and then paints the shape under `ClipScope.narrow`. `case NONE -> throw` stays.

`BeamType.ATTACH_RIGHT` is `Beam.Stub.LEFT`, `ATTACH_LEFT` is `Beam.Stub.RIGHT`, and `FULL` means
that no stub is drawn (`ui/renderer/BeamGroupRenderer.java:172-175`, `:248-252`). The structure:
`BeamDrawing` gets a method that gives the shape of a beam for its ends and its level
(`:181-216`), `drawRun` paints that shape for a run of several members, and `drawStub` paints it
under the clip of the stub, whose left edge it takes in the same `switch` on `member.stub()` that
picks the ends. No method takes a mode.

- Evidence: `BeamType` is private, and `drawBeam` (`:180`) is its one reader.
- Ruled out: keeping `BeamType`. It names the side of a stub a second time, with the opposite word
  for each side, and its third value selects a mode of `drawBeam`.

#### C4. `TrillRenderer.TrillDrawing` and `TupletRenderer.TupletDrawing` dissolve into static methods

Each record is built and used in one expression (`ui/renderer/TrillRenderer.java:59`,
`TupletRenderer.java:55`) and has one method, `draw()`. Each becomes a private static method of its
renderer that takes the invariants, the mark, its layout and the graphics.

- Evidence: `TrillRenderer.java:67-93`, `TupletRenderer.java:63-145`.
- Ruled out: keeping the records. Neither is a concept: its components are the parameters of one
  call, and its Javadoc documents them as parameters (`TrillRenderer.java:63-66`,
  `TupletRenderer.java:59-62`).

#### C5. `EndingRenderer.EndingDrawing` dissolves

`EndingDrawing(g2, armPathYSs, color)` (`ui/renderer/EndingRenderer.java:64`) holds what the two
brackets of one ending share. The structure: for each ending, `render` opens one
`GraphicsState.save` scope, sets the color and the font, and translates by the Y of the arm's path;
a private static method draws one bracket from the `BracketRange`, its `Slot` and the graphics.
The copy of the outline at `:71-72` and the sum at `:98` go, because the outline and the label
origin of a `BracketRange` have the Y of the arm's path as zero (the Javadoc of
`BracketRange.outlineSs` and of `BracketRange.labelOriginSs`).

- Evidence: `EndingRenderer.java:56-60`, `:66-99`. `GraphicsState.save` restores the paint, the
  font, the stroke and the transform (the record's *Findings claimed*, *Paint state*).
- Ruled out: keeping the record. Two of its three components are graphics state, which the scope
  already carries.

#### C6. `BeamGroupRenderer.BeamDrawing` stays

It holds what every level of one beam shares, and `drawRun` (`ui/renderer/BeamGroupRenderer.java:139`)
calls itself for each inner run.

- Ruled out: static methods. Each would take the graphics, the layout result, the Y of the middle
  line, the members, the beam layout and the color, besides its own run and level, which is more
  than the four parameters that `.claude/rules/java.md` allows without a record.

#### C7. `GlyphRun` and `ScaledGlyph` stay one type each, and the renderers get no common type

The query on `ScaledGlyph` gives references in thirteen renderers of `ui/renderer` besides
`GlyphRun`, and the query on `GlyphRun` gives one production caller, `TrillRenderer`.
What varies between the six renderers is the mark and where its layout is stored; nothing calls
through a common type, as the record's *Findings claimed* states.

#### C8. `shape/HairpinShape` stays

`HairpinShape.Tip` is the return type of `Hairpin.Kind.closedTip()` (`dom/Hairpin.java:432`), and
`dom` may not import `layout`. The record's *Findings claimed* keeps `Tip` in `shape`. Which code
calls `HairpinShape.lines` is a placement, for step 3.

#### C9. No dead member

Each member of the eleven types is read in production. The members with one reader, each inside
its own file: `BeamGroupRenderer.getBeamHighlightColor` (reference at `BeamGroupRenderer.java:69`)
and `ScaledGlyph.inkTopYSs` (reference at `ScaledGlyph.java:68`).

#### C10. Defect: the number of a tuplet is drawn off its center by the left bearing of its ink

`ui/renderer/TupletRenderer.java:141` sets the origin X of the number to
`gapCenterXSs - inkBounds.getWidth() / 2.0`, so the ink starts at that X plus `inkBounds.getX()`.
The Y of the same number does subtract the ink's own offset (`:96`, `:138`).
`layout/HitRegionBuilder.java` `tupletNumberRectSs` places the ink from `centerXSs - inkWidthSs / 2`,
and `guides/subsystems/line-layout.md`, last rule, states that a placed X is the left edge of the
ink. The fix: the origin X is `gapCenterXSs - inkBounds.getCenterX()`. Every tuplet number then
moves by that bearing, which the comparison of step 8 shows.

#### C11. The owner of each invariant that no type carries

- A run holds at least one glyph (`ui/renderer/GlyphRun.java:36`): `GlyphRun`. Its canonical
  constructor takes any count; `startingAt` (`:60`) is its one caller.
- A member that is alone in its run has a stub (`ui/renderer/BeamGroupRenderer.java:176`):
  `dom/Beam`. `plans/design-pass-register/carry-forward.md:18-26` holds it for a pass that changes
  `dom/Beam`, and this pass changes nothing there.
- The outline and the closure of an ending bracket agree: `BracketRange`, as D1 states.
- Which end of a tuplet bracket's line is the corner: `BracketFrame`, as D2 states.
