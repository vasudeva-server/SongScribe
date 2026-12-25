# Design Pass — `util`: `GraphicsState`

Run by `/design-pass 19a` — register row 19a, *Paint state*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/util/GraphicsState.java`,
`src/main/java/songscribe/util/ClipScope.java`.
Tests: `src/test/java/songscribe/util/GraphicsStateTest.java`,
`src/test/java/songscribe/util/ClipScopeTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Paint state*: `GraphicsState`. No order to state, and no ownership question. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

None. *Carry-forward findings* held no item for row 19a.

## Findings raised

- **→ The score view rows.** Spatial names in the rest of `ui/component/score`, such as `width` and
  `height` in `MainPanel.getPreferredSize`, lack a unit suffix. Waits for the pass that reads every
  member of the package.
- **→ Pass 19b.** `RecordingGraphics2D.recordFill` (`:162-164`) ignores the clip, so a partial beam can
  record the whole beam shape as ink. Not verified.
- **→ Pass 19c.** `SlideRenderer.java:159` passes `g2.getColor()` to `drawGlissando`, which saves and
  sets that same color. Its other callers are not read.
- **→ The score view rows.** `ScoreComponent.initGraphics`, `TitlePreview.java:67` and
  `SongSettingsAttributionTab.java:603` set hints on Swing's own graphics and do not restore them,
  where `LineOverlayComponent` paints on a copy.

## Domain promises decided

None.
