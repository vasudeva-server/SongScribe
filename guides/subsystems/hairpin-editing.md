# Hairpin Editing

Read `Hairpin` first.

## Membership

- `Hairpin`
- `PendingHairpin`
- `HairpinAction`
- `AddHairpinCommand`
- `HairpinEndpoints`
- `HairpinMetrics`
- `HairpinShape`
- `HairpinRenderer`
- `WedgeTypeMapping`

## Rules

- Recompute `RangeQueries.resolveHairpin` on every ask, because a hairpin added or undone
  without moving the selection makes a cached answer wrong.
