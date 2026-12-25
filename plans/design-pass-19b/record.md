# Design Pass — `RecordingGraphics2D`, `DisplayList`

Run by `/design-pass 19b` — register row `19b`, *Ink recording*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/ui/renderer/RecordingGraphics2D.java`,
`src/main/java/songscribe/ui/renderer/DisplayList.java`. Tests: none exist. The test package is
`src/test/java/songscribe/ui/renderer/`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Ink recording*: both types, no tests. Nothing to order. No unclear owner. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

- Paint state has two scopes in `util`, by decision of pass 19a. `GraphicsState.save(g2)`
  (`util/GraphicsState.java:53`) restores the paint, font, stroke and transform. It takes no list of
  properties, and gets none. `ClipScope.narrow(g2, shape)` (`util/ClipScope.java:51`) narrows the clip for a
  block, never replaces it, and restores the clip and the transform. A scope that hands its block a
  `g2.create()` child was refused, because a call on the parent still compiles: add none. Neither scope
  restores rendering hints or the composite. A block that must hand those back paints on a copy of the
  graphics, as `LineOverlayComponent.paintComponent` does.
- `RecordingGraphics2D` passes a clip to its delegate
  (`ui/renderer/RecordingGraphics2D.java:666-681`) but records the unclipped shape (`recordFill`,
  `:161-163`). No caller clips a recorder: `ClipScope.narrow` has one caller,
  `ui/renderer/BeamGroupRenderer.java:278`, on the graphics of the line. Decide whether a recorder refuses a
  clip or records the clipped ink.

## Findings raised

- **→ Step 3.** The canonical constructor of `DisplayList` (`:44`) does not copy its list.
- **→ Step 3.** `PreviewElementOverlay.renderOverlay` (`:115`) repeats the color and replay logic of
  `RecordedInkOverlay` (`:106`), and adds a translate.
- **→ Step 3.** `PreviewElementOverlay` applies `elementXSs` by hand two times: to the bounds (`:110-111`)
  and to the paint (`:120`). A positioned view of the list is missing.
- **→ Step 3.** `RecordingGraphics2D.GLYPHS_BY_STRING` and `glyphsByString()` (`:105`, `:136-144`) are a
  function of `SMuFLGlyph`. The construction of glyph ink (`glyphVector`, `metadataBoundsSs`,
  `fallbackBoundsSs` and the cache, `:178-220`) is a function of `GlyphInk`.
- **→ Step 3.** `GlyphInk` (`DisplayList.java:64`) takes `boundsSs` as a free component of a public record,
  so it can disagree with `placement`.
- **→ Step 3, Step 5.** `Drawable`, `GlyphInk`, `ShapeInk` and the accessor `drawables` are public, and only
  `RecordingGraphics2D` and `DisplayList` use them.
- **→ Step 4.** The Javadoc claim "the renderers set no color" is false (`DisplayList.java:53-54`,
  `RecordedInkOverlay.java:108-109`, `PreviewElementOverlay.java:117-118`): `StaffElementRenderer:308`,
  `ArticulationRenderer:75` and `SlideRenderer:215,238` set one.
- **→ Step 4.** The Javadoc of `RecordedInkOverlay` (`:34-35`) says "the two slide previews", and one
  subclass exists. The comment at `RecordingGraphics2D.java:531` restates its Javadoc.

## Domain promises decided
