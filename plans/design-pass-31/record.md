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
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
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
  subject is the linter. **→ Step 5.**

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

Each is a report of the map's read, and the step that takes it confirms it in the tree.

- **→ Step 3.** Each `LintReason` gives one kind of `LintMark`, and `LintFinding` accepts any pair.
- **→ Step 3.** The order promise of `LintReport.findings()` (findings on one element in the
  declaration order of their rules) holds only while each check returns reasons of its own rule, and
  nothing enforces that. The owner is `LintReport.of`.
- **→ Step 3.** `LintRule.blocksPlaybackWithRepeats()` is a method that one constant overrides. Decide
  whether that is the right form.
- **→ Step 3.** `LintCheck` takes `activeScript`, which `BalancedRepeatsCheck` and
  `UnbalancedFineCheck` ignore.
- **→ Step 3.** Every `LintMark.MissingLyric` of one report carries the script that the report was
  linted for, and only an `@invariant` of `MissingLyricCheck` says so (`MissingLyricCheck.java:72`,
  `LintMark.java:48`). `ui/renderer/LineInvariants.java:257` holds a guard on it. Find out whether a
  caller can reach that guard.
- **→ Step 3.** `Linter` takes `activeScript` in its constructor and again in `getReport`.
- **→ Step 4.** The Javadoc of `UnbalancedFineCheck` describes its mechanism, and the Javadoc of
  `BalancedRepeatsCheck.check` and `UnbalancedFineCheck.check` restates the method.
- **→ Step 4.** The Javadoc of `LintMark` says that every consumer switches over the kinds with no
  default. `LintReport.java:68` and `ui/component/score/LineSelectionHandler.java:166` use
  `instanceof`.
- **→ Pass 24.** `TrillAction.lintInputsDidChange` (`ui/action/TrillAction.java:89`) and the override
  in `TupletAction.java:108` refresh action state from the lint message.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.
