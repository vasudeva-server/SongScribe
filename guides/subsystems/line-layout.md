# Line Layout

Read `LayoutEngine` first.

## Membership

- `LayoutEngine`
- `LayoutResult`
- `StaffHeader`
- `LineCrossingLimits`
- `LineEndAnchor`
- `StaffFit`
- `BeamScoring`
- `BeamLayout`
- `HorizontalNudges`
- `HorizontalPlacement`
- `ColumnDisplacement`
- `Beaming`
- `NoteGeometry`
- `DrawnLedgerLine`
- `AccidentalGeometry`
- `StemGeometry`
- `BeamEnds`
- `DotGeometry`
- `DotRow`
- `SlideLayout`
- `TrillGeometry`
- `TupletGeometry`
- `EndingBracketGeometry`
- `BracketRange`
- `SpanEnd`
- `DynamicGeometry`
- `DecorationContent`
- `TypesetItem`
- `LineStack`
- `TieLayout`
- `RoundPen`
- `StaffSpacing`
- `MeasuredText`
- `ScoreTextBlock`

## Rules

- Draw in the renderer only geometry that layout measured, because the hit region and the collision reservation derive from the same numbers and a second measurement cannot be noticed when it differs.
- Where a `LayoutResult` of the line is in hand, read the staff header and the placed cautionary from it, because a value derived again differs from the painted one between a key edit and the next layout.
- Show a preview that moves elements by drawing the result of `LayoutEngine.displaced`, and move no mark in a renderer, because the end of a mark can be placed from more than one element.
- Turn a placed X and Y into the origin of the ink by subtracting the left and the top of the ink's box, with `ScaledGlyph.originXSs` and `ScaledGlyph.originYSs` for a glyph on its own, except that the sign of a trill takes its X from `TrillGeometry.signOriginXSs`, and with the box from `ArticulationInk.boundsSs` for an articulation, because a placed X is the left edge of the ink and a placed Y is its top.
