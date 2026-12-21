# Design Pass — `layout`: `PageModel`

Run by `/design-pass 18a` — register row `18a`, *Page model*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/layout/PageModel.java`. Tests: none.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | Made as pass 18; `findings-1.md` split row 18 into 18a–18q. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. A map of step 1 that names one system and asks
nothing has no document, and its *Gate* goes straight to ✅. A gated step whose *Gate* is not ✅ has made no code change, so
a resume reads the document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. It never records a decision,
because the step's findings document holds the decision and the tree holds the
result. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Carry-forward items taken from the register at step 0, and what each turned out
to be. Deleted from the register when claimed.

- `PageModel.fitsEveryPageSize(Ss)` (`layout/PageModel.java:110`) is the one
  statement of whether a line is too wide for every page size; `MAX_LINE_WIDTH_INCHES` (`:44`) is private to
  `PageModel`. Its one production caller is `ScoreView.openFile` (`ui/component/ScoreView.java:328`). Pass 16e
  put the test here so that `ScoreView` neither converts units nor compares with a `layout` constant; keep the
  limit behind the predicate when the page model is reviewed.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 3.** `PageModel.java:99`: `Math.max(0, …)` in `getHorizontalMargin` is a guard. Every line
  width comes from `getDefaultLineWidth` or passes the check at `ScoreView.java:328`; check whether a
  caller reaches it.
- **→ Step 3.** `PageModel.java:82-88,102-105`: the page width, the page height and the default line
  width are functions of a `Size` value, but they sit on `PageModel`.
- **→ Step 3.** `PageModel.java:110`: `fitsEveryPageSize(Ss)` takes an unwrapped `Ss`, not a
  `LineWidth`; `:111` unwraps `lineWidth.value()` to cross into `DocumentScale.ssToInches(double)`.
- **→ Step 3.** `DocumentScale.inchesToSs(double)` and `ssToInches(double)` (`dom/DocumentScale.java`)
  have only `PageModel` as caller (`PageModel.java:103,111,115`).
- **→ Step 3.** `DocumentScale.ssToDocPx(double)` takes a bare `double`, so `PageModel.inchesToDocPx`
  unwraps the `Ss` that `inchesToSs` now returns, and `ssToInches(Ss)` unwraps inside
  `DocumentScale`. Its other callers are `GraceModeManager.java:653,665` and
  `SongSettingsAttributionTab.java:605-606`. Decide whether it takes an `Ss`.
- **→ Step 3.** Visibility is wider than use: `getSize()` (`PageModel.java:78`),
  `Size.widthInches()` and `heightInches()` (`:62,66`) are public, and
  `DEFAULT_HORIZONTAL_MARGIN_INCHES` (`:40`) is package-private. Only `PageModel.java` reads them.
- **→ Step 3.** `ScoreView.pageHeightForContent` (`ui/component/ScoreView.java:858-862`) takes four
  adjacent `double` parameters.
- **→ Step 4.** The class Javadoc of `PageModel` (`:32-35`) lists what the class holds. The `@return` at
  `:107-109` does not say "every page size", nor why the limit is over every size: the preference can
  change after a file opens.
- **→ Step 4.** The Javadoc of `ScoreView.relayoutPage` names its callers.
- **→ Step 4.** The class Javadoc of `PageModel`, "All page geometry", is wrong once the geometry moves
  onto `Size`. `fitsEveryPageSize` states no precondition.
- **→ Step 4.** `ScoreView.openFile` carries two `@effects` clauses that overlap
  (`ui/component/ScoreView.java:315-320`).
- **→ Step 5.** `ScoreDriver.newDocument` (`ScoreDriver.java:137`) builds a song with
  `SongFactory.TEST_LINE_WIDTH`, 90 Ss. That is wider than a Letter page when the physical dpi is below
  about 85, and it reaches `ScoreView.layoutPage` with no check.
- **→ Step 5.** `PageModel` has no test. The invariant that the default line width fits every page size
  is the candidate, if step 3 cannot make it structural.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
