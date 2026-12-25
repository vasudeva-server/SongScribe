# Design Pass — Tie curve

Run by `/design-pass 18i1` — register row `18i1`, *Tie curve*. The branch is `design-pass-18i`.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/layout/TieLayout.java`,
`src/main/java/songscribe/shape/BezierBow.java`, and the readers of a tie layout:
`seedTieBounds` and `seedTieArcIntoExtents` in
`src/main/java/songscribe/layout/stacking/NoteAttachedStacker.java`, `addTies` in
`src/main/java/songscribe/layout/HitRegionBuilder.java`, and
`src/main/java/songscribe/ui/renderer/TieRenderer.java`. Tests, under `src/test/java/songscribe/`:
`layout/TieLayoutTest.java` and `shape/BezierBowTest.java`.

Step 3 also changed these members, and they belong to the target. Production, under
`src/main/java/songscribe/`: `dom/NoteOffsetLimits.java`, `layout/OpeningNoteOffsetLimits.java`,
`layout/HorizontalNudges.java`, `dom/Tie.java`, and the members that commits `482752e6d`, `bea0a7ab6` and
`6af4409a6` changed in `dom/Direction.java`, `dom/ChangeReason.java`, `dom/RecordedChange.java`,
`dom/SongLoad.java`, `layout/LayoutEngine.java`, `layout/LayoutResult.java` and
`layout/LineCrossingLimits.java`. Tests, under `src/test/java/songscribe/`:
`io/musicxml/TiedNoteOffsetReadTest.java`, `io/musicxml/BeamedNoteOffsetReadTest.java`, `dom/TieTest.java`,
`layout/HorizontalNudgesTest.java`, and the tie cases of `layout/LineCrossingLimitsTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | mutation is opportunistic |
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

- **→ Step 7.** The unit test classes of the target are `TieLayoutTest`, `BezierBowTest`, `HorizontalNudgesTest`,
  `LineCrossingLimitsTest`, `TieTest`, `TiedNoteOffsetReadTest` and `BeamedNoteOffsetReadTest`.
- **→ Step 9.** For pass 18n, which owns `NoteAttachedStacker`: no contract or settled promise states that a
  mark stacked over a tie clears its curve, and no test asserts it (`NoteAttachedStacker.seedTieArcIntoExtents`).
- **→ Step 7.** The e2e method that reads a tie is
  `LyricEditorTest.testAnUnderscoreOnTheLastNoteCrossesTheBreakAndIsDrawnFromWhereTheContinuedTieStarts`. It
  compiles and was not run.
- **→ Step 7.** Question of how a tie looks: `TieLayout.SHAPE` has a height limit of 1.1 staff spaces, and
  LilyPond's `Tie` has 1.0 (`scm/define-grobs.scm`), so a wide tie rises 5 to 10 percent more than LilyPond's.
  No decision names the value (it came with `49d180e93`). No test asserts the height or the staff-line avoidance,
  which have no corpus while the two differ.
- **→ Step 7.** Question of how a tie looks: with a forced stem, a tie from an outer staff line that arcs into
  the staff sits 0.75 staff space from the note. LilyPond 2.26 puts it at 0.225, as on an inner line. The corpus
  of `TieLayoutTest` leaves this case out.
- **→ Step 9.** `guides/subsystems/line-layout.md` does not list `TieLayout` in its membership, and
  `guides/subsystems/ties.md` does not name `BezierBow`, although `CLAUDE.md` sends a reader there for it. The
  *Reviewed* list of the register does not name `TieLayout`.

## Domain promises decided
