# Design Pass — `util`: `StringUtils`

Run by `/design-pass 28b` — register row `28b`, *Text*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/util/StringUtils.java`. Tests:
`src/test/java/songscribe/util/StringUtilsTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system: the class `StringUtils`. `findings-1.md` holds the member sets. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | 🔄 | ⏳ | — | `StringUtils` still holds `INDEX_NOT_FOUND`, `capitalizeSentence`, `toKebabCase`, `stripDiacritics` and `stripLinefeeds`; this step places each and deletes the class. `BalancedWrap` is in `util` until this step decides its package. |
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

- `util/StringUtilsTest` was changed by pass 12b and is untriaged. Pass 18g changed it too, for
  `StringUtils.hasVisibleText`, `visibleLines` and `cleanText`. **→ Step 5.**

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

All in `src/main/java/songscribe/util/StringUtils.java`, from the map of step 1:

- **→ Step 3.** `DIACRITICS_PATTERN`, `MULTIPLE_SPACES_PATTERN`, `LINE_BREAK_PATTERN` and `LF_PATTERN`
  are public `Pattern`s. The map saw no outside user of the first two. The other two let a caller
  apply the rule itself (`dom/Annotation.java:86`, `dom/SongTitle.java:61`).
- **→ Step 3.** Placement: `wrapText` serves only `ui/component/score/TitleText.java:200`.
  `INDEX_NOT_FOUND` is a JDK sentinel that `util/FileUtils.java:47,61` and `io/LineIO.java:86,165`
  read. `capitalizeSentence` (`StatusBar`), `toKebabCase` (`ActionPresentation`), `stripDiacritics`
  and `stripLinefeeds` (`ScoreView`), and `normalizeLineEndings` (`InputUtils`) each have one caller.
  The map saw no outside caller of `toTypographic`, `collapseMultipleSpaces` and
  `removeUnstorableCharacters`.
- **→ Step 3.** `ui/component/ScoreView.java:662-663` uses `stripLinefeeds` and `stripDiacritics` to
  build a suggested file name, which is the subject of row `28c`.
- **→ Step 3.** `dom/SongTitle.java:64` `.filter(line -> !line.isEmpty())` looks unreachable: the
  fold yields only visible lines, and the split drops the trailing empty one.
- **→ Step 3.** Redundant guards in `util/StringUtils.java`: `toKebabCase` `:129`, `toTypographic`
  `:210` (its one caller returns first at `:490`), the `SHORT_A_PATTERN.find()` pre-check `:496`.
- **→ Step 3.** `util/StringUtils.java:134`: the `PLUS_MINUS_PATTERN` pass (`:44`, misnamed) can match
  nothing, since `:133` already turns each run that holds a hyphen into one `-`.
- **→ Step 3.** Not fixed: `capitalizeSentence` `:123-124` and `toKebabCase` `:134` change case in the
  default locale; `toKebabCase` builds an action command (`ui/action/ActionPresentation.java:59`).
- **→ Step 3.** `wrapText` takes `int maxWidth`; `ui/component/score/TitleText.java:191,200` unwraps
  a `ViewPx`.
- **→ Step 3.** Check-then-convert pairs on raw text: `Annotation.hasText` then `of`
  (`ui/dialog/AnnotationDialog.java:121`), `TempoMarking.TextOnly.accepts` (`dom/TempoMarking.java:79`).
- **→ Step 4.** `util/StringUtils.java:208` Javadoc "Does not trim. Idempotent."; label comments on
  constants `:87-92`.
- **→ Step 5.** `StringUtilsTest.java:88-89` uses production `collapseMultipleSpaces` and
  `stripLinefeeds` as the oracle of a `wrapText` test.
- **→ Step 3.** `TextRule.removeUnstorableCharacters` is package-private, and its callers outside
  `TextRule` are `TextRuleTest` and Javadoc links in `dom/Annotation.java` and `dom/TempoMarking.java`.
- **→ Step 3.** `SongTitle` and `SongSubtitle` each hold `MAX_LINES` (an `int`, for `{@value}` and for
  `ui/component/score/TitleKind.java:42,52` and `ui/dialog/SongSettingsTitleTab.java:83`) beside a
  `LineBudget` built from it.
- **→ Step 5.** `BalancedWrapTest` has no case table check that the lines hold every word in order;
  the test that did it used production code as its oracle and step 2 removed it.
- **→ Step 7.** `e2e/SongSettingsDialogTest.testOkCommitsTheTitleTheNumberTheSubtitleThePlaceAndTheDateOfBothTabsAndTheScoreShowsTheTitle`
  changed in step 2 (`Attribution.PLACE_RULE`), and no run covers it yet.
- **→ Step 4.** `capitalizeSentence`, `toKebabCase`, `stripDiacritics`, `stripLinefeeds`,
  `normalizeLineEndings` and `collapseMultipleSpaces` have no Javadoc.
- **→ Step 5.** None of those six has a test, and `toTypographic` has none.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.
