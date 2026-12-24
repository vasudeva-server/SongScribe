# Design Pass — `util`: `StringUtils`

Run by `/design-pass 28b` — register row `28b`, *Text*.

**Status:** 🔄 in progress

**Target.** The row named `src/main/java/songscribe/util/StringUtils.java` and
`src/test/java/songscribe/util/StringUtilsTest.java`. Steps 2 and 3 dissolved both. Production now:
`src/main/java/songscribe/dom/TextRule.java`, `src/main/java/songscribe/dom/LineBudget.java`,
`src/main/java/songscribe/ui/component/score/BalancedWrap.java`, and
`suggestedFileName()` of `src/main/java/songscribe/dom/SongMetadata.java`. Tests now:
`src/test/java/songscribe/dom/TextRuleTest.java`, `src/test/java/songscribe/dom/LineBudgetTest.java`,
`src/test/java/songscribe/dom/SongMetadataTest.java`,
`src/test/java/songscribe/ui/component/score/BalancedWrapTest.java`,
`src/test/java/songscribe/ui/component/MaxLinesDocumentFilterTest.java`,
`src/test/java/songscribe/ui/OutputTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system: the class `StringUtils`. `findings-1.md` holds the member sets. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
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

None open.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

Paths are under `src/main/java/songscribe/` unless stated.

- **→ Step 7.** `e2e/SongSettingsDialogTest.testOkCommitsTheTitleTheNumberTheSubtitleThePlaceAndTheDateOfBothTabsAndTheScoreShowsTheTitle`
  changed in step 2 (`Attribution.PLACE_RULE`), and no run covers it yet.
- **→ Step 7.** Step 3 changed what these do, and no e2e run covers them yet: the file name that Save
  suggests (`SongMetadata.suggestedFileName`, read at `ui/component/MainFrame.java:1046`); the action
  commands `"about"`, `"settings"` and `"song-settings"`; the duration text of the status bar
  (`ui/component/StatusBar.getDurationText`); the title field filter
  (`ui/component/InputUtils.MaxLinesDocumentFilter`), which now takes each Unicode line terminator as a
  line break.
- **→ Step 7.** `e2e/SaveBlockedByLintTest.testSaveOfASongWithNoTitleWarnsBeforeAnyQuestionAndWritesNothing`
  is new and has not run.
- **→ Step 9.** The line on the suggested file name in *Settled promises* of the register says "a space
  in place of each character"; the decision in `findings-3.md` and the code give one space for each run.
- **→ Step 9.** Behavior that changed, for the report: a line terminator other than `\n`, `\r\n` and
  `\r` in a song text (U+0085, U+2028, U+2029, a form feed, a vertical tab) is now a line break in every
  text; a form feed and a vertical tab were removed before. The suggested file name of a numbered song
  with an empty title is the number alone, with no space at its end. The suggested name has one space
  for each run of white space and of `/ \ : * ? " < > |`. The action commands of About, Settings and
  Song Settings no longer change with the language of the interface. A straight quote after a
  no-break space now opens.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.

None.
