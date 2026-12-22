# Design Pass — `SlideLayout`

Run by `/design-pass 18c3` — register row 18c3, *Slide geometry*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/layout/SlideLayout.java`; the glissando queries
`pitchedNoteAfter`, `glissandoTargetAt`, `hasGlissandoWithoutSecondNote` and `isSamePitchAsFollower` of
`src/main/java/songscribe/dom/StaffElementRun.java`; `src/main/java/songscribe/ui/renderer/SlideRenderer.java`.
Tests: none for `SlideLayout`; `src/test/java/songscribe/dom/StaffElementRunTest.java` for the queries.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Slide geometry*; no ownership question. |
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

- **→ Step 5.** `SlideLayout`, which replaced `SlideGeometry`, has no test.

## Findings raised

- **→ Pass 18f.** The reservation for a fall takes the advance width of the glyph
  (`SlideLayout.Fall.reservedWidthSs`), but the drawn extent of a fall is its bbox
  (`SlideLayout.Fall.inkBoundsSs`).
- **→ Step 4.** The Javadoc of `StaffElementRun.isSamePitchAsFollower` says that it covers every caller that
  draws a glissando. The preview of a drag from a grace note (`SlideRenderer.renderPreviewGlissando`) and the
  preview toward its host draw glissandos between notes at one pitch.
- **→ Step 5.** Step 3 added `StaffElementRun.pitchedNoteAfter` and `glissandoTargetAt`, which have no test.
  `StaffElementRunTest.java:721-739` pins `hasGlissandoWithoutSecondNote`, which reads the first of them.
- **→ Step 5.** `glissandoTargetAt` hides the glissando of the note in front of a grace note that waits for its
  host. The user chose this, and *Settled promises* in the register states it.

## Domain promises decided
