# Design Pass — `ui`: `ViewScale`

Run by `/design-pass 26b` — register row `26b`, *View scale*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/ui/ViewScale.java`. Tests:
`src/test/java/songscribe/ui/ViewScaleTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, `ViewScale` with `ViewScaleTest`; no order; no state without an owner. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | 🔄 | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

None. The register held no item tagged for this pass.

## Findings raised

Each is a claim of a findings agent. The step that acts on it confirms it in the tree. The lines are those
of the tree before step 2.

- **→ Step 3.** `specs/184-pagination.md:256` says that a printed page is painted at document scale
  (`ViewScale.NATURAL`). The two are not the same scale: the factor of `NATURAL` holds the dpi of the main
  display. Decide what a consumer at document scale uses, and correct the spec.
- **→ Step 3.** View pixels per staff space are computed outside `ViewScale` at
  `ui/renderer/LineInvariants.java:161`, `ui/component/score/LineComponent.java:191` and
  `ui/dialog/SongSettingsAttributionTab.java:598`. `ViewScale.java:92` and `:97` repeat the product.
- **→ Step 3.** `ui/ViewScale.java:73`: `withZoomPercent` accepts any `int`, 0 and negatives included. The
  range is only in `ui/ZoomController.java:42-46,134` (row 26f8).
- **→ Step 4.** `ui/ViewScale.java:113-114`: the comment calls a factor of 1 the common path. It occurs only
  when the zoom times the display factor is exactly 1.
- **→ Step 4.** `ui/ViewScale.java:90-106`: the Javadocs of the conversions only restate the signatures.
- **→ Step 5.** `ViewScaleTest`: its Javadoc says "every zoom the user can select", but it covers only
  `ZOOM_LEVEL_PERCENTS`. The wheel, the pinch and the slider reach other percents. Judge also whether a
  round trip of a multiplication and a division meets the testing floor.
- **→ Step 3.** `ui/ViewScale.java:110`: `zoomedFont(Font)` takes and returns a bare `Font`. A font in
  document pixels and a font in view pixels can be transposed, so `zoomedFont(zoomedFont(f))` compiles.
  `DocumentScale.SsFont` is the pattern. The name says "zoomed", but the factor also holds the display.
- **→ Step 3.** `ui/ViewScale.java:92,97`: the `Ss` conversions repeat `PIXELS_PER_STAFF_SPACE *` and do not
  compose `DocumentScale.ssToDocPx` and `toSs(DocPx)`.
- **→ Step 4.** `ui/ViewScale.java:32`: the class Javadoc says "A zoom level", but the factor also holds the
  display factor. `:71`: "never this instance" is a promise that no caller needs.
- **→ Step 4.** `ui/component/ScoreView.java:126-128`: the comment labels the field and restates that
  `ViewScale` is a value.
- **→ Step 5.** `ui/ViewScale.java:87`: the fallback factor of 1 is reached only when headless
  (`util/GraphicUtils.java:82-83`). `ViewScaleTest` depends on the display of the machine through the
  static `DISPLAY_FACTOR`.
- **→ Pass 25v.** `ui/component/ScoreView.java:134`: `ValueProperty<Integer> zoomPercent` duplicates
  `viewScale.getZoomPercent()`, and `:830` keeps the two equal by hand.

## Domain promises decided
