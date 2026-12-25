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
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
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

- **→ Step 4.** The Javadoc of `RecordedInkOverlay` says "the two slide previews", and one subclass for a
  slide exists. The Javadoc of `LineOverlayComponent` says "the slide previews".
- **→ Step 4.** `smufl/BBox.java`: the Javadoc speaks only of glyph ink from a pen origin, and the box is now
  also the type of recorded ink bounds and overlay bounds.
- **→ Step 7.** The suite gate must run the e2e steps that show the preview element, the preview glissando of
  a grace note, the insertion marker and the hit region of a fall. Step 3 changed the code of each.

## Domain promises decided
