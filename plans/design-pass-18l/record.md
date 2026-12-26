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

Tests, the target's test classes:

- `src/test/java/songscribe/layout/StaffExtentsTest.java`
- `src/test/java/songscribe/layout/ShapeProfileTest.java`

`src/test/java/songscribe/layout/TupletGeometryTest.java` reads `Chord` (`:408`), and is a test of
`TupletGeometry`, not of this target.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: it creates and dissolves types |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | `findings-3.md` |
| 4 Contracts | ✅ | n/a | — | No domain promise: every new clause is geometry, or stated at the start commit |
| 5 Tests and test-only surface | ✅ | n/a | — | `StaffExtentsTest`, `ShapeProfileTest`; `TupletGeometryTest` takes a chord's slope from its ends |
| 6 Coverage and mutation | ✅ | n/a | — | Coverage run once; mutation not run. `Chord.slopeSs()`, which `findings-2.md` D1 names, had no caller after step 3 and is deleted |
| 7 Review | ✅ | n/a | — | 45 findings fixed, no workaround. The skyline holds no line width, so on a line too long for the staff, marks past the end no longer push each other or a visible mark, and the line gets no extra height. Every mark made of boxes is placed by `StackingLayer.reserve`; the lowest point below the staff is read from the skyline. A chord of no width is valid. The user decided: the lyrics ignore accidentals; hairpins and similar marks keep their wider look over a slope. The advisor declined three findings: test tolerances differ on purpose, `ShapeProfileTest` reads through the skyline, the zero margin of the trill is right |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | No e2e method is affected. The comparison ran on 520 images; only the made song with a line too long for the staff differs, and the user accepted it. Not covered: the preview of an accented black note can shift by about 0.02 staff space, by reading and not measured |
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

## Domain promises decided
