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
| 4 Contracts | ✅ | n/a | — | No full contract on any member of `ViewScale`; no domain promise to confirm. |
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

- **→ Step 5.** `ViewScaleTest`: its Javadoc says "every zoom the user can select", but it covers only
  `ZOOM_LEVEL_PERCENTS`. The wheel, the pinch and the slider reach other percents. Judge also whether a
  round trip of a multiplication and a division meets the testing floor.
- **→ Step 5.** `ui/ViewScale.java:87`: the fallback factor of 1 is reached only when headless
  (`util/GraphicUtils.java:82-83`). `ViewScaleTest` depends on the display of the machine through the
  static `DISPLAY_FACTOR`.
- **→ Pass 25v.** `ui/component/ScoreView.java:134`: `ValueProperty<Integer> zoomPercent` duplicates
  `viewScale.getZoomPercent()`, and `:830` keeps the two equal by hand.

## Domain promises decided
