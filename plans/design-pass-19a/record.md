# Design Pass — `util`: `GraphicsState`

Run by `/design-pass 19a` — register row 19a, *Paint state*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/util/GraphicsState.java`,
`src/main/java/songscribe/util/ClipScope.java`.
Tests: none exists (`src/test/java/songscribe/util/` holds no test of them).

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Paint state*: `GraphicsState`. No order to state, and no ownership question. |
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

None. *Carry-forward findings* held no item for row 19a.

## Findings raised

- **→ Step 4.** The compiler now refuses a scope outside a try-with-resources (`MustBeClosedChecker`), so
  these sentences state what the code holds: `dom/ProvisionalStamps.java`, "Use it only in a
  try-with-resources statement", and the class Javadoc of `src/test/java/songscribe/undo/SongUndo.java`.
- **→ Step 7b.** The paint of the partial beams changed: `BeamGroupRenderer` narrows the clip for a stub
  and does not replace it. Every renderer paints in the new scope.
- **→ Pass 19b.** `RecordingGraphics2D.recordFill` (`:162-164`) ignores the clip, so a partial beam can
  record the whole beam shape as ink. Not verified.
- **→ Pass 19c.** `SlideRenderer.java:159` passes `g2.getColor()` to `drawGlissando`, which saves and
  sets that same color. Its other callers are not read.
- **→ The score view rows.** `ScoreComponent.contentXViewPx` is null only while no text section has
  content, because `TextPanel.paintComponent` sets it before it paints its children. The centering
  branch of `ScoreComponent.resolveContentX` then centers nothing. The x of the block can be a
  value that `TextPanel` owns, with no `@Nullable` field on every `ScoreComponent`.
- **→ The score view rows.** `ScoreComponent.java:263`, `TitlePreview.java:67` and
  `SongSettingsAttributionTab.java:603` set hints on Swing's own graphics and do not restore them,
  where `LineOverlayComponent` paints on a copy.

## Domain promises decided

None.
