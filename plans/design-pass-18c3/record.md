# Design Pass — `SlideGeometry`

Run by `/design-pass 18c3` — register row 18c3, *Slide geometry*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/layout/SlideGeometry.java`,
`src/main/java/songscribe/layout/SlideLayout.java`. Tests: none exist.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, *Slide geometry*; no ownership question. |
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

- **→ Step 5.** `SlideGeometry` has no test.
- **→ Steps 2, 3.** `Beaming` is an enum that is passed beside its `NoteElement`. Do not add a type
  that pairs the two, and do not pass `@Nullable Beam` in its place. Callers that hold a note in no line
  state the answer themselves (`layout/LayoutHitTester.java:232`, `ui/renderer/SlideRenderer.java:206`, and
  `ElementColumnBuilder.buildOffLineColumn`, which has no beam), so a pair would have to accept any
  `Beaming` for any note, and a wrong pairing would still compile. The register keeps this item for pass 18f.

## Findings raised

- **→ Step 3.** The rule "a glissando connects to the next element only if it is a note" is written twice:
  `LayoutEngine.slideTargetAnchors` and `SlideRenderer.targetAnchors`. The builders that pair
  `noteAnchorsAt` with `Beaming.of` are too: `LayoutEngine.slideNoteAnchors` and `SlideRenderer.noteAnchors`.
  The check of `Line.isSamePitchAsFollower` is in `LayoutEngine.calculateSlides` and in
  `SlideRenderer.renderSlide`.
- **→ Step 3.** `SlideGeometry.MIN_RECT_LENGTH_SS` and `GLISSANDO_DRAWN_GAP_SS` are public with no reader
  outside the class. `MIN_RECT_LENGTH_SS` names a rectangle, and it is the length of a line.
- **→ Step 3.** `computeGlissando(source, @Nullable target)` passes a null target through as a null result. A
  caller can transpose its two parameters, which have the same type.
- **→ Step 3.** `noteAnchorsAt`, `computeGlissando` and `computeFall` can be factories on the types that they
  return.
- **→ Pass 18f.** The reservation for a fall takes the advance width of the glyph
  (`ElementColumnBuilder.calculateRightExtentInternal`), but the drawn extent of a fall is its bbox
  (`SlideLayout.Fall.inkBoundsSs`).
- **→ Step 4.** The Javadoc of `FALL_GAP_SS` (`:42-45`) names its callers.
- **→ Step 4.** The comment at `LayoutEngine.java:724-727` says that the MusicXML writer agrees with the
  stored geometry, but `getSlideLayout` has no reader in `io`. Not verified.

## Domain promises decided
