# Design Pass — `report`

Run by `/design-pass 32` — register row `32`, *Report*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/report/` (`ReportRow.java`, `ReportRows.java`,
`package-info.java`). Tests: `src/test/java/songscribe/report/` (`ReportRowsTest.java`).

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, the report rows: `ReportRow` (`ChangeRow`, `LintRow`), `ReportRows`; test `ReportRowsTest`. After `lint` and `dom`, before `ui/component/ReportPanel` and `ReportStatus`. No ownership question. Findings agent a202c410f1b9a9920. |
| 2 Class design | ✅ | ✅ | — | Findings agent a3948dbff041dcc71. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | Findings agent a15509b81928c4f93. |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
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

- `report/ReportRowsTest`: all five tests kept (order, lint order, change location cases, lint location); casts
  and `isInstance` classification replaced. `ReportStatusTest` kept; its cases already pin the urgency order
  (a change row alone is `CHANGES`, a lint row with a change row is `FINDINGS`), so no case was added.
- What `report` takes from `lint`, which pass 31 finished. `LintFinding` is the
  public record `(LintReason reason, StaffElement element)`. Its public members are `reason()`,
  `element()`, `mark()`, `heading()` (a `LintHeading`, text from `text()`) and `description()`
  (plain text, a line break is `\n`); `rule()` is package-private. A finding holds no heading,
  string or mark of its own: the reason holds its rule, heading, string key and the kind of mark.
  `mark()` builds a new record on each call, so compare marks with `equals`, never by identity.
  `LintMark` is a sealed interface of three kinds, `Flagged`, `FlaggedAnnotation` and
  `MissingLyric`, each holding only its `element()`. `LintReport.findings()` is in song order,
  findings on one element in `LintRule` order, and findings of one rule in `LintReason` order
  (`lint/LintReport.java`); `report/ReportRows.java:72-74` relies on it. `LintReport` has no empty
  constant: a test takes an empty report from `new Linter(song).getReport(script)`. A finding may
  name an element that an edit removed.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 7a.** Steps 2 and 5 changed e2e tests that have not run since:
  `AttachmentNotHeldReportTest.testANoteThatBecomesABarlineLosesItsMarksAndOneUndoRestoresThem` and
  `.testOpeningAnOldFileListsTheMarksThatTheLoadTook` (rows compared by heading, location and description),
  `MessagesPanelMarksTest.testOpeningAFileWithFindingsShowsTheHiddenPanel` (after opening, the panel lists more
  rows than change rows, so it lists a finding; it no longer computes the status), and the helpers `MessagesPanelDriver.changeRows` and
  `.findingOfRow` (no casts; `findingOfRow` throws `AssertionError` for a non-lint row).

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.

None. Every promise written in step 4 is about the order and the text of the rows, which the
code and the earlier decisions state; none asserts a fact about music.
