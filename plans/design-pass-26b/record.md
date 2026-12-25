# Design Pass — `ui`: `ViewScale`

Run by `/design-pass 26b` — register row `26b`, *View scale*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/ui/ViewScale.java`. Tests:
`src/test/java/songscribe/ui/ViewScaleTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, `ViewScale` with `ViewScaleTest`; no order; no state without an owner. |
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

None. The register held no item tagged for this pass.

## Findings raised

Each is a claim of a findings agent. The step that acts on it confirms it in the tree. The lines are those
of the tree before step 2.

- **→ Step 4.** The Javadoc of `ViewScale.NATURAL` must limit it to a consumer that draws on the screen, as
  C10 of `findings-3.md` states for the guide. Output that is not on the screen uses `DocumentScale`.
- **→ Step 4.** `ui/ViewScale.java:90-106`: the Javadocs of the conversions only restate the signatures.
- **→ Step 5.** `ViewScaleTest`: its Javadoc says "every zoom the user can select", but it covers only
  `ZOOM_LEVEL_PERCENTS`. The wheel, the pinch and the slider reach other percents. Judge also whether a
  round trip of a multiplication and a division meets the testing floor.
- **→ Step 4.** `ui/ViewScale.java:32`: the class Javadoc says "A zoom level", but the factor also holds the
  display factor. `:71`: "never this instance" is a promise that no caller needs.
- **→ Step 4.** `ui/component/ScoreView.java:126-128`: the comment labels the field and restates that
  `ViewScale` is a value.
- **→ Step 5.** `ui/ViewScale.java:87`: the fallback factor of 1 is reached only when headless
  (`util/GraphicUtils.java:82-83`). `ViewScaleTest` depends on the display of the machine through the
  static `DISPLAY_FACTOR`.
- **→ Step 4.** `specs/184-pagination.md:305` names `PageModel.getPageWidthPx()` and `getPageHeightPx()`. The
  code has `PageModel.getSize().pageWidth()` and `pageHeight()`.
- **→ Pass 25v.** `ui/component/ScoreView.java:134`: `ValueProperty<Integer> zoomPercent` duplicates
  `viewScale.getZoomPercent()`, and `:830` keeps the two equal by hand.

## Domain promises decided
