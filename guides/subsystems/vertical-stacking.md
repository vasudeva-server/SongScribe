# Vertical Stacking

Read `VerticalStackingCalculator` first.

## Membership

- `songscribe.layout.stacking`
- `StaffExtents`
- `ShapeProfile`
- `SupportPadding`
- `Chord`
- `Footprint`
- `CollisionRegion`
- `MarkRegions`
- `IntrinsicHeight`
- `DecorationLayouts`
- `AttributionMetrics`

## Rules

- Write every reservation a mark makes into the `StaffExtents` layer of the tier that places it, because a later tier clears only what an earlier one wrote.
- Describe the space a composite mark reserves above the staff as `MarkRegions`, offset from the top-left corner of the mark's box, and place it with `StackingLayer.reserveAbove`.
- Move content drawn in the frame of a mark's regions by the same `MarkRegions.Aligned.topYSs` as the regions, because a shift of only one separates the reservation from the ink.
- Never store a `Footprint` in a `CollisionRegion`, or a `CollisionRegion` in a `Footprint`.
