# Design Pass — `ui`: `ViewScale`

Run by `/design-pass 26b` — register row `26b`, *View scale*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/ui/ViewScale.java`. Tests: none; no promise of
`ViewScale` is on the testing floor.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, `ViewScale` with `ViewScaleTest`; no order; no state without an owner. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | No full contract on any member of `ViewScale`; no domain promise to confirm. |
| 5 Tests and test-only surface | ✅ | n/a | — | The one test class of the target is discarded; no test-only surface. |
| 6 Coverage and mutation | ✅ | n/a | — | Not run: the target has no test class. |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | No image differs from the base; the new `ZoomTest` and the affected e2e tests pass. |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

## Findings claimed

None. The register held no item tagged for this pass.

## Findings raised

Each is a claim of a findings agent. The step that acts on it confirms it in the tree. The lines are those
of the tree before step 2.

- **→ Pass 25v.** `ui/component/ScoreView.java:134`: `ValueProperty<ViewScale.ZoomPercent> zoomPercent` duplicates
  `viewScale.getZoomPercent()`, and `:830` keeps the two equal by hand.

## Domain promises decided
