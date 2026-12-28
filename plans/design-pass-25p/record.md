# Design Pass — `LyricEditor`

Run by `/design-pass 25p` — register row `25p`, *Lyric editor*.

**Status:** ⏳ not started · 🔄 in progress · ✅ complete

**Target.** Production: `src/main/java/songscribe/ui/component/LyricEditor.java`. Tests:
`src/test/java/songscribe/e2e/LyricEditorTest.java`, `src/test/java/songscribe/e2e/LyricEditorDriver.java`,
and one method of each of `src/test/java/songscribe/e2e/ZoomTest.java`
(`testAZoomWhileALyricIsEditedKeepsTheEditorOpenOnItsNote`) and
`src/test/java/songscribe/e2e/ThemeChangeTest.java`
(`testTheOpenLyricFieldLooksTheSameAfterAThemeChange`).

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | Result of `/check --pass 25p`: `ScoreView.openLyricEditor` is the one way to open the editor. The Javadoc of `LyricEditor` now promises the accented letters, the paste rule, the length limit and Escape on an element with no lyric. Decision of the advisor: the score view tests its own state, because the focus can be elsewhere while the editor is open. Declined: a precondition on `editLyricOnSelection`, which that structure makes pointless. No finding is left open. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | No drawing package reached, no comparison. A press off the score and the Messages panel no longer ends the lyric edit, so that the zoom controls keep it (*Settled promises*). E2e revisions: `testEscapeOnANoteWithNoLyricEndsTheWordThatTheSyllableBeforeLeftOpen` 1; `testALoneHyphenContinuesTheWordBeforeOntoTheNoteAndMovesOn` 1; `testAClickOnAnotherNoteWithASyllableTheLineCannotHoldShowsOneAlertDropsItAndSelectsThatNote` 1 (the user's rule for this click is in `settled-promises.md`); `testAClickInTheMessagesPanelWithASyllableTheLineCannotHoldShowsOneAlertAndDropsIt` 1. |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed.

- Pass 26f8 added `testAZoomWhileALyricIsEditedKeepsTheEditorOpenOnItsNote` to `e2e/ZoomTest`, which is untriaged.
  No test covers the guard of `LyricEditor` on a character typed with the menu shortcut key
  (`ui/component/LyricEditor.java:592`), which only Windows and Linux can send.
- The name of an undo step is an `OpName` (`dom/OpName.java`), made only from a `Strings` key. A key is turned into
  an `OpName` where the edit is named. `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so a pass that
  moves one of these keeps the type. The producer of this row is `LyricEditor.java:825`.
- These e2e tests were promoted from manual checks and are untriaged against the design regime: `LyricEditorDriver`
  (the driver) and `LyricEditorTest` test the lyric editor. Of `LyricEditorTest`, pass 9 triaged only the five
  methods that cross a line break:
  `testAMelismaExtendedBackAcrossALineBreakRedrawsTheLineBefore`,
  `testAHyphenOnALinesLastNoteOpensTheNextLineAndScrollsItIntoView`,
  `testAWordTypedAcrossTheBreakDrawsItsHyphenToTheLineEndAndInFrontOfTheNextSyllable`,
  `testAnUnderscoreOnTheLastNoteDrawsAMelismaOnTheNextLine` and
  `testBothLinesHighlightEachNoteOfAMelismaAcrossTheBreakWhilePlaying`.
- Pass 25a changed how `LyricEditor` builds on its base class, `BaseTextField`. The field calls two protected
  methods when the focus changes, and the editor overrides both (`ui/component/LyricEditor.java:477`, `:483`).
  `editingFocusLost` calls `finish()` and not `super`, so the editor posts
  `TextEditingDidChangeNotification(TextEditing.ENDED)` itself in `dismiss` (`:1115`). Whether that post stays there
  is this row's decision. The rule for typed text is `LyricEditor.FirstWordFilter` (`:514`), which extends the
  shared `EditFilter`. It cuts a paste to its first word with no beep, and it beeps when it refuses an edit.
- Pass 26a added `e2e/ThemeChangeTest`. `testTheOpenLyricFieldLooksTheSameAfterAThemeChange` is untriaged.
- Pass 18k changed `LyricEditorDriver.openLyricEditorOn`, which now asserts that the click selected a note and that
  Edit Lyric is enabled. It is untriaged. Pass 19c added
  `testTheHyphenThatEntersALineLightsWithTheSyllableOnTheLineAbove` and
  `testTheSyllableStaysLitWhileATiedNoteOnTheNextLinePlaysAndItsFirstNoteDoesNot` to `e2e/LyricEditorTest`, and
  changed the playback helpers of that class. The class and its lyric fixtures are the subject of this pass. What
  stays lit during playback, which the two cases and the helpers test, stays with pass 26f11, which owns that
  finding in the carry-forward file.
- `LineInvariants.editedLyricElement()` (`ui/renderer/LineInvariants.java`) is the one answer to which syllable the
  open lyric editor hides. It is `null` also when the editor holds another script than the one shown. The two scripts
  cannot differ now, because `ScoreView.setActiveScript` has no caller. The pass that gives it one must decide what an
  open editor does when the shown script changes, because `setActiveScript` does not close it. Pass 25v holds this
  finding also.
- Pass 19h moved the helper `readWhilePlaying` from `e2e/LyricEditorTest` to `e2e/PlaybackDriver`, which pass 26f11
  triages.
- `LyricFitCalculator` (`layout/LyricFitCalculator.java`), which `LyricEditor` reads, also holds the rule for a new
  lyrics font, `fontFits`. `LyricMeasurement` has a factory from a font and one from a song. `LyricEditor` and
  `ScoreView` use neither, because each holds cached font metrics.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 8.** New or changed methods of `e2e/LyricEditorTest`, compiled and never run:
  `testAPasteKeepsOnlyItsFirstWord`, `testTabKeepsTheWordAndTheMelismaOfEachNote`,
  `testEscapeWritesNothingThatWasTyped`,
  `testEscapeOnANoteWithNoLyricEndsTheWordThatTheSyllableBeforeLeftOpen`,
  `testADoubleClickOnANoteOpensTheLyricEditorOnIt`,
  `testAnUnderscoreThatWouldOverfillTheLineBeforeShowsTheAlertAndChangesNothing`,
  `testAClickOnAnotherNoteWithASyllableTheLineCannotHoldShowsOneAlertDropsItAndSelectsThatNote`,
  `testAClickInTheMessagesPanelWithASyllableTheLineCannotHoldShowsOneAlertAndDropsIt`,
  `ZoomTest.testAZoomWhileALyricIsEditedKeepsTheEditorOpenOnItsNote`,
  `testALoneHyphenContinuesTheWordBeforeOntoTheNoteAndMovesOn`,
  `testSpaceOverAMelismaStandInErasesTheCarrierAndMovesOn`,
  `testAltWithAOrNInsertsTheAccentedLetterAndShiftMakesItACapital` and
  `testLeavingTheEditorWritesTheSyllableAndTheScoreKeysWork`.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
