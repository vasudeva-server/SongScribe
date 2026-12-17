# Design Pass — `lint`

Run by `/design-pass 31` — register row `31`, *Lint*.

**Status:** 🔄 in progress

**Target.** Production, all under `src/main/java/songscribe/lint/`:
`BalancedRepeatsCheck.java`, `LintCheck.java`, `LintFinding.java`, `LintHeading.java`,
`LintMark.java`, `LintReason.java`, `LintReport.java`, `LintRule.java`, `Linter.java`,
`MissingLyricCheck.java`, `UnbalancedFineCheck.java`, `package-info.java`.

Tests, under `src/test/java/songscribe/lint/`: `BalancedRepeatsCheckTest.java`,
`LintReportTest.java`, `LintSongs.java`, `LinterTest.java`, `MissingLyricCheckTest.java`,
`UnbalancedFineCheckTest.java`; and under `src/test/java/songscribe/e2e/`:
`PlayBlockedByLintTest.java`, `SaveBlockedByLintTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, the whole target, and nothing without a clear owner. The types that show findings belong to rows 14, 18 and 25. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | An incremental compile can fail with a NullAway error at `ScoreViewController.java:1056`, where the parameter is `@Nullable`. `./scripts/compile.sh clean --test` passes. This holds for each later step. |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
| 8 Adversarial review | 🔄 | n/a | — | The user must run the review. Complete only when the user says it passed. The pass closed 7b with no check by eye: it changed no measurement and no geometry, and e2e tests cover the "?" that it re-pointed. |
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

- `MissingLyricCheckTest`, `LintSongs` and `e2e/PlayBlockedByLintTest` are untriaged: their
  subject is the linter. **→ Step 5.** Triaged: all three kept. `MissingLyricCheckTest` is one
  parameterized table of 17 contract cases; `LintSongs` is the shared notation helper of the
  check tests; `PlayBlockedByLintTest` is the one wiring path of play-blocking (e2e). Added to
  `LintReportTest`: one mark for two findings on one element, and which rule blocks playback
  (rows asserted to cover `LintRule.values()`). Test-only surface, kind "genuinely
  test-only" (a visibility relaxed for tests): `LintReport.of` was `public`, and its only callers
  outside the package were `MessagesPanelMarksTest`, `ReportStatusTest` and `ReportRowsTest`. It is
  now package-private and those tests read the report through `new Linter(song).getReport(...)`.
  `LintFinding.rule()`, `LintReason.rule()`, `heading()` and `description()` had no caller outside
  the package, tests included, and are now package-private. Every other public member of the
  target has a production caller outside the package.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

Each is a report of the map's read, and the step that takes it confirms it in the tree.

- **→ Pass 24.** `TrillAction.lintInputsDidChange` (`ui/action/TrillAction.java:89`) and the override
  in `TupletAction.java:108` refresh action state from the lint message.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

None. Every domain promise of `UnbalancedFineCheck` and `MissingLyricCheck` stood in their Javadoc at
`6581b2ea`, the start commit, and so is settled.
