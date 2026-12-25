# Design Pass — Tie curve

Run by `/design-pass 18i1` — register row `18i1`, *Tie curve*. The branch is `design-pass-18i`.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: the tie computation and the `TIE_*` constants of
`src/main/java/songscribe/layout/LayoutEngine.java`, `TieLayout` in
`src/main/java/songscribe/layout/LayoutResult.java`, the Bezier evaluation of
`src/main/java/songscribe/layout/stacking/NoteAttachedStacker.java`, and
`src/main/java/songscribe/shape/BezierBow.java`. Tests: the tie cases of
`src/test/java/songscribe/layout/LayoutEngineTest.java` (`TiedPair`, `tieSeatSs` and the three
`testATie…` methods).

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ⏳ | ⏳ | — | |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

- The tie curve gets a geometry type beside `SlideLayout` and `TrillGeometry`. The
  computation and the `TIE_*` constants (`LayoutEngine.calculateTies` `:478`, `tieLayout` `:486`,
  constants from `:76`) and the Bezier evaluation (`NoteAttachedStacker.java:336-368`) move into it.
  `ui/renderer/TieRenderer.java:51` reads `LayoutEngine.TIE_OUTLINE_THICKNESS_SS` and then reads the
  new type. `shape/BezierBow.java` exists; step 2 decides whether the evaluation lands on it. Step 2
  also decides whether `LayoutResult.TieLayout` stays a stored result apart from that type, or whether
  one type is both, as `SlideLayout` is.
- `SlideLayout` is the precedent: it is a top-level type, and it is both the computed geometry of a slide
  and the result that `LayoutResult` stores. Do not nest it in `LayoutResult`: the two would then depend
  on each other. Do not move its computation to a class of its own: the constructor of
  `SlideLayout.Glissando` is private, and only the factory beside it stops a glissando that is too short
  to draw.
- The tie geometry type takes a `LineCrossingLimits` (`layout/LineCrossingLimits.java`)
  for the two open ends of a tie, and defines no pair of its own. `LineCrossingLimits.forTies` reads
  `LayoutEngine.NOTE_HEAD_GAP_SS` (`LayoutEngine.java:83`), so the two types depend on each other. Move the
  constant with the tie geometry, and let `forTies` read it there.
- `LayoutEngine.tieLayout` (`LayoutEngine.java:486`) takes the `Line.TiePlacement`, the
  `LineColumns` and the `LineCrossingLimits`, and reads the column of an end only where
  `placement.holdsAnchor()` or `holdsEnd()` says that the line holds it (`:548`). Add no type for the
  columns of a tie's two ends when the computation moves: it
  would state the three values of `TiePlacement.openEdge` a second time. `LineColumns.spanColumns` is the one
  resolution of the two columns of a span.
- Pass 18f added the tie cases of `layout/LayoutEngineTest` (`TiedPair`, `tieSeatSs` and the
  three `testATie…` methods), for the two lines of *Settled promises → Ties*. Their subject is the tie curve, so
  they move to the test of the tie geometry type.
- `LayoutResult.TieLayout` (`LayoutResult.java:493`) has twelve adjacent `double`s and needs
  a point type. Also `LayoutEngine.tieLineAvoidedHeightSs` (`LayoutEngine.java:731`; its two `double`s can
  be swapped past the `int` between them), `tieOuterEdgeDistSs` (`:770`) and
  `tieHeightForOuterEdgeDistSs` (`:774`).

## Findings raised

## Domain promises decided
