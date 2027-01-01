# Vertical Stacking

Read `VerticalStackingCalculator` first.

## Membership

- `songscribe.layout.stacking`
- `StaffExtents`
- `ContentSkyline`
- `ShapeProfile`
- `SupportPadding`
- `Chord`
- `LinearRun`
- `Footprint`
- `CollisionRegion`
- `MarkRegions`
- `IntrinsicHeight`
- `DecorationLayouts`
- `DecorationLayout`
- `AttributionMetrics`

## Rules

- Write every reservation a mark makes into the `StaffExtents` layer of the tier that places it, because a later tier clears only what an earlier one wrote.
- Describe the space a composite mark reserves as `MarkRegions`, offset from the top-left corner of the mark's box, and place it with `StackingLayer.reserveTypeset` when it is a `DecorationContent` and with `StackingLayer.reserve` when it is not.
- Move content drawn in the frame of a mark's regions by the same `MarkRegions.Aligned.topYSs` as the regions, because a shift of only one separates the reservation from the ink.
- Ask for the place of a mark only through its `StackingLayer`, never through a `StaffExtents`, because the `StackingLayer` is what makes the mark clear the key signs.
- Never store a `Footprint` in a `CollisionRegion`, or a `CollisionRegion` in a `Footprint`.
