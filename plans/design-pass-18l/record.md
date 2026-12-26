# Design Pass — Skyline

Run by `/design-pass 18l` — register row `18l`, *Skyline*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production:

- `src/main/java/songscribe/layout/StaffExtents.java`
- `src/main/java/songscribe/layout/ShapeProfile.java`
- `src/main/java/songscribe/layout/SupportPadding.java`
- `src/main/java/songscribe/layout/Chord.java`
- `src/main/java/songscribe/layout/LinearRun.java`
- `src/main/java/songscribe/layout/stacking/AlignedSide.java`
- `src/main/java/songscribe/layout/stacking/InnerEdge.java`
- `src/main/java/songscribe/layout/stacking/Outline.java`
- `src/main/java/songscribe/layout/stacking/StaffAnchor.java`

Tests: no test class carries the name of a type of the target.
`src/test/java/songscribe/layout/TupletGeometryTest.java` reads `Chord` (`:408`), and is a test of
`TupletGeometry`, not of this target.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: it creates and dissolves types |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | `findings-3.md` |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- `Footprint` (`layout/Footprint.java:28`) is absolute on the line; `StaffExtents.ySet` and `yGet` clamp it
  to the line as it is. `CollisionRegion` (`layout/CollisionRegion.java:27`) is an offset from its mark's
  top-left corner; `CollisionRegion.footprintAt(markXSs)` converts. `CollisionRegion` holds no `Footprint`,
  because a relative X would then sit in a type that every reader takes as absolute. Do not merge them, and
  do not make `CollisionRegion` a `BBox`: `BBox` is glyph ink about a glyph origin, and a region is a
  reservation that need not be ink, such as a text line box. Settled at pass 18c1. Pass 18n keeps a copy.
- The components of `Footprint` and `CollisionRegion` stay bare `double`s with the `Ss` suffix. Operations
  that build one from another value are on the records: `Footprint.spanning(leftXSs, rightXSs)`, `expandedBy`
  and `rightXSs`; `CollisionRegion.footprintAt`, `bottomYSs`, `rightXSs` and `translateYSs`. The sites that
  remain construct from named locals or constants (for example `NoteAttachedStacker.java:232,303`,
  `StackingLayer.java:79`, `VerticalStackingCalculator.java:100,149`, `DynamicGeometry.java:93`). A role type
  for each component was refused because each construction site would wrap a bare `double` in place, so a
  transposed argument still compiles. Do not reopen it for a call site that transposes two arguments. Pass
  18n keeps a copy.

## Findings raised

- **→ Step 5.** `TupletGeometryTest.yAtSs` (`TupletGeometryTest.java:408`) interpolates a `Chord` by hand, from
  a slope that the test passes in.
- **→ Step 5.** No test covers a sloped reservation that crosses an end of the line:
  `StaffExtents.ySetSloped` (`StaffExtents.java:144`) stores the chord's own Y at each clamped end.
- **→ Step 7.** `HitRegionBuilder.java:366`, `StemGeometry.java:69` and `StemGeometry.java:80` negate a
  distance by hand on `direction.isUp()`, which `Direction.ySign()` expresses.

## Domain promises decided
