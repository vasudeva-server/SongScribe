# Design Pass — `SlideLayout`

Run by `/design-pass 18c3` — register row 18c3, *Slide geometry*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/layout/SlideLayout.java`; the glissando queries
`pitchedNoteAfter`, `glissandoTargetAt`, `hasGlissandoWithoutSecondNote` and `isSamePitchAsFollower` of
`src/main/java/songscribe/dom/StaffElementRun.java`; `src/main/java/songscribe/ui/renderer/SlideRenderer.java`.
Tests: `src/test/java/songscribe/layout/SlideLayoutTest.java`; `src/test/java/songscribe/dom/StaffElementRunTest.java`
for the queries; the glissando case of `src/test/java/songscribe/layout/LayoutEngineTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Slide geometry*; no ownership question. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | 🔄 | n/a | — | The affected e2e tests and the user's visual checklist pass, except the fall: its gap is now 0.25 staff space, and the user has not yet seen it. |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

## Findings raised

- **→ Pass 18f.** The reservation for a fall takes the advance width of the glyph
  (`SlideLayout.Fall.reservedWidthSs`), but the drawn extent of a fall is its bbox
  (`SlideLayout.Fall.inkBoundsSs`).

## Domain promises decided
