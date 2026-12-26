# Design Pass — `Glyph run and span renderers`

Run by `/design-pass 19d` — register row `19d + 19g`, *Glyph run and span renderers*.

**Status:** 🔄 in progress

**Target.** Production, under `src/main/java/songscribe/`: `ui/renderer/GlyphRun.java`,
`ui/renderer/ScaledGlyph.java`, `ui/renderer/BeamGroupRenderer.java`, `ui/renderer/TieRenderer.java`,
`ui/renderer/HairpinRenderer.java`, `ui/renderer/TrillRenderer.java`, `ui/renderer/TupletRenderer.java`,
`ui/renderer/EndingRenderer.java`, `shape/HairpinShape.java`, `layout/BracketRange.java`,
`layout/TupletGeometry.java` (`BracketFrame`). Tests: `src/test/java/songscribe/layout/TrillGeometryTest.java`,
`src/test/java/songscribe/layout/BracketRangeTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only: its items dissolve types, so step 3 runs on its own |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

## Findings claimed

- **Span ink.** The ink of a span mark has one owner in `layout`, and the renderer and the hit region both
  read it: `TupletGeometry.BracketExtent.inkFootprint`, `BracketFrame.armPathsSs`, `numberOriginSs` and
  `inkOutlineSs`; `BracketRange.pathSs` and `labelOriginSs`; `BracketRange.Pair.inkFootprint`; and
  `BeamEnds`, which gives the extent of a beam from the outer edge of its first stem to that of its last.
  Add no half stroke, arm depth or stem offset in a reader.
- **Paint state** has two scopes in `util`, by decision of pass 19a. `GraphicsState.save(g2)` restores the
  paint, font, stroke and transform; it takes no list of properties and gets none.
  `ClipScope.narrow(g2, shape)` narrows the clip for a block, never replaces it, and restores clip and
  transform. A scope that hands its block a `g2.create()` child was refused: add none. Neither restores
  rendering hints or composite; a block that must hand those back paints on a copy of the graphics.
- **Stemless notes.** `StemGeometry.computeBaseStem`, `unbeamedStemLengthSs` and `stemCenterXSs` require a
  note whose type has a stem (`NoteElement.stemmedNotehead()`). The beam code of `LayoutEngine` and
  `BeamEnds` passes only members of a beam. Add no `StemmedNoteElement` subtype.
- **`hit/HitTarget`** is the one name of a thing on a staff line. The five span kinds (`Hairpin`, `Ending`,
  `Beam`, `Trill`, `Tuplet`) have no common supertype below `Selectable`, so that a new kind does not
  compile until each consumer decides what to do with it. `hit` imports no UI type.
- `HairpinShape.Tip` stays in `shape`, apart from `layout`'s `SpanEnd`: `shape` imports no project
  package. `Hairpin.Kind.closedTip()` returns it.
- `src/test/resources/fixtures/hairpins.musicxml` is the only fixture with a hairpin, so
  `scripts/compare-rendering.sh` sees a hairpin only there. It is written by hand. Its last two lines show a
  wedge shorter than the minimum only while their notes fill a line of the fixture's page width.
- A renderer draws `LineInvariants.layoutResult()`, which in the grace-note preview is the displaced one.
  So no renderer moves a mark for the preview: add no shift to `ElementFrame` (sealed: `InLine`,
  `Preview`), which also answers the stem and the joining beam of the drawn note (`stemLayoutOf`,
  `joiningBeamLayout`).
- `ui/renderer/LineHighlights` owns every highlight: `null` means none, and each caller has its own
  fallback. `decorationColor` takes the index of the owner element or none. Every ink color of the score is
  in `ScoreColors`. By decision, the beam and the slide decide their own fact and ask
  `LineHighlights.colorOf` for its color: do not move their rules there.
- `ui/renderer/ScaledGlyph` holds the drawing of a glyph at a scale (`draw`) and the two origin conversions
  (`originXSs`, `originYSs`); `BravuraFont.fontAt` caches the scaled font. `RenderingUtils` is deleted: add
  no static bag again. `layout/TrillGeometryTest` holds cases that pass 19c changed, and is untriaged.
- The renderers of this row are stateless singletons with a public `getInstance()`, a form that
  `guides/conventions/singletons.md` forbids. Give each renderer that the class design keeps the form of
  pass 19e: a class of static methods with a private constructor. The renderers get no common interface. An
  entry takes its parameters in the order invariants, frame, subject, graphics. The rule on color is stated
  once, in `ui/renderer/package-info.java`, and the rule on recording once, on `ElementFrame.Preview`: do
  not repeat either on a renderer.
- `LineInvariants.staffPositionToComponentYSs(StaffPosition)` is the one conversion of a staff position to
  a Y of the component; a renderer adds no position to `middleLineYSs` by hand. `ElementFrame.setPartColor`
  sets the color of a part of an element and does nothing in the preview: write no `instanceof` on the
  frame.

## Findings raised

Line numbers are those of the tree before step 2 is built.

- **→ Step 4.** `HairpinShape.lines` promises an order of its two segments (`shape/HairpinShape.java:41`),
  and its one caller draws both. `GlyphRun.draw` and `ScaledGlyph.draw` each state what they leave on the
  graphics.

## Domain promises decided
