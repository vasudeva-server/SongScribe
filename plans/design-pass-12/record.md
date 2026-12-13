# Design Pass — Song

Run by `/design-pass 12` — register row `12`, *Song*.

**Status:** 🔄 in progress

**Target.**

Production:

- `src/main/java/songscribe/dom/Song.java`
- `src/main/java/songscribe/dom/SongMetadata.java`
- `src/main/java/songscribe/dom/Attribution.java`
- `src/main/java/songscribe/dom/AttributionFormatter.java`
- `src/main/java/songscribe/dom/AttributionLine.java`
- `src/main/java/songscribe/dom/ModificationSession.java`
- `src/main/java/songscribe/dom/TerminalMaintainer.java`
- `src/main/java/songscribe/dom/PartialDate.java`
- `src/main/java/songscribe/dom/IndexedList.java`
- `src/main/java/songscribe/dom/LineDraft.java`
- `src/main/java/songscribe/dom/ProvisionalInsertion.java`
- `src/main/java/songscribe/dom/SamePitchRule.java`
- `src/main/java/songscribe/dom/KeyInheritance.java`
- `src/main/java/songscribe/dom/EditSession.java`
- `src/main/java/songscribe/dom/LoadSession.java`
- `src/main/java/songscribe/dom/NestingCounter.java`
- `src/main/java/songscribe/dom/SongStart.java`
- `src/main/java/songscribe/dom/SongStartRule.java`
- `src/main/java/songscribe/dom/RepeatSections.java`
- `src/main/java/songscribe/dom/ChangeHeading.java`
- `src/main/java/songscribe/dom/RecordedChange.java`
- `src/main/java/songscribe/dom/ChangeLines.java`
- `src/main/java/songscribe/dom/LineRange.java`
- `src/main/java/songscribe/dom/EditOutcome.java`
- `src/main/java/songscribe/dom/EditAnswer.java`
- `src/main/java/songscribe/dom/MutationReplayer.java`
- `src/main/java/songscribe/dom/DeliveredEdit.java`
- `src/main/java/songscribe/dom/TerminalType.java`
- `src/main/java/songscribe/dom/PersonYears.java`
- `src/main/java/songscribe/dom/MonthNames.java`
- `src/main/java/songscribe/dom/LyricsSource.java`
- `src/main/java/songscribe/dom/Script.java`

Tests:

- `src/test/java/songscribe/dom/EditRefusalTest.java`
- `src/test/java/songscribe/dom/ModificationSessionTest.java`
- `src/test/java/songscribe/dom/ProvisionalInsertionTest.java`
- `src/test/java/songscribe/dom/RepeatSectionsTest.java`
- `src/test/java/songscribe/dom/SamePitchRuleTest.java`
- `src/test/java/songscribe/dom/SongAccidentalWalkTest.java`
- `src/test/java/songscribe/dom/AttributionTest.java`
- `src/test/java/songscribe/dom/PartialDateTest.java`
- `src/test/java/songscribe/dom/PersonYearsTest.java`
- `src/test/java/songscribe/dom/SongMetadataTest.java`
- `src/test/java/songscribe/dom/SongStartRuleTest.java`
- `src/test/java/songscribe/dom/SongStartTest.java`
- `src/test/java/songscribe/dom/InheritanceChainTest.java`
- `src/test/java/songscribe/dom/InheritedKeyPropagationTest.java`

Tests of other rows that also test members of the target:

- `src/test/java/songscribe/dom/LineDeletionTest.java`
- `src/test/java/songscribe/dom/LineTest.java`
- `src/test/java/songscribe/dom/ChangeReportResolutionTest.java`
- `src/test/java/songscribe/dom/ChangeReportDeliveryTest.java`
- `src/test/java/songscribe/dom/SongLoadTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Inventory | ✅ | with 2 | — | |
| 2 Class design | ✅ | ✅ | [step-2-build.md](step-2-build.md) | `.idea/inspectionProfiles/Project_Default.xml` is changed and is not the pass's work: keep it out of every commit. |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7a Suite gate | ⏳ | n/a | — | |
| 7b Visual gate | ⏳ | n/a | — | |
| 8 Adversarial review | ⏳ | n/a | — | complete only when the user says it passed |
| 9 Close out | ⏳ | ⏳ | — | |

*Gate* is the state of the step's findings document: ⏳ not written · 📖 open for
review · ✅ resolved · n/a the step has no findings document. A gated step whose
*Gate* is not ✅ has made no code change, so a resume that finds one 📖 reads the
marked-up document rather than the tree.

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

- `Line` holds a concrete `Song` (`dom/Line.java:75`) and calls ten of its
  members: `lineCount`, `applyChange`, `getLine`, `indexOfLine`, `keyInheritance`,
  `checkTerminalPolicyForInsertion`, `checkTerminalPolicyForReplacement`,
  `checkTerminalPolicyForRemoval`, `isTerminal` and `isReplaying`; `LineSpans` also calls
  `isReplaying`. `UnitTest.minimalSongMock()` therefore mocks the whole `Song` class. Row 12
  decides the narrow interface a line needs from its song. `Line.nextRun` and `previousRun`,
  which carry lyric chains across a line break, reach the neighboring lines through
  `indexOfLine`, `lineCount` and `getLine`, so the narrow interface must give a line its
  neighbors.
- `ModificationSessionTest` (`dom`) holds the four tests of the gate that
  `EditSession.endModification` puts on every rule, through the tie rule. Row 12
  owns `ModificationSession` and may rewrite them.
- One of those four, `testOneUndoRestoresTheEditAndWhatARuleRemovedForIt`, is
  a promise of every rule: what a rule changes joins the edit's batch. Three tests pin the same
  promise again for one rule each: `EndingSectionRuleTest.testUndoRestoresTheEndingAndRedoRemovesItAgain`,
  `SongStartRuleTest.testDeletingTheFirstNoteBeforeABarlineRemovesTheBarlineMovesItsKeyAndUndoRestoresBoth`
  and `HairpinTest.testAnEditThatBringsAStructuralBarInsideAHairpinRemovesItReportedAndUndoRestoresIt`.
  Triage the undo half of each as a duplicate.
- `Song` builds and exposes the one `Linter` of the song
  (`dom/Song.java:209`, `:414`), so `dom` imports `lint` while every `lint` check walks a
  `Song` (`getLines`, `elementAt`, `locationOf`, `getActiveScript`). Row 12 decides who owns
  the linter. If `Song` keeps it, row 31 is reviewed against a `Song` that depends on it.
- `Attribution.getUserXOffsetSs` (`dom/Attribution.java`) always answers `0.0`, but
  the setter that it inherits from `LineElement` still stores a value. So `Attribution` is a
  `LineElement` that refuses part of what a `LineElement` promises. Pass 11 removed the same fault
  from the song's tempo mark: it deleted the element type, and `DecorationLayouts` holds the mark
  outside the table that user offsets shift.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 3.** The load reports an unreadable date on two routes. `SongIO.DocumentReader.parseLyricsDate`
  gives a `LoadWarning` of type `INVALID_LYRICS_DATE` for the words date, and item 13 of
  `findings-1-2.md` adds a `ChangeHeading` for the music date. One fact needs one route.
- **→ Step 7b.** The user checks the year range of the song settings dialog: the warning and the
  cleared date after a change of composer or lyricist, with Tab, Enter and a click on OK, and the
  list of days.

## Domain promises decided

Every domain promise step 4 wrote without confirmation, grouped by class, in the
four-line form of `reference/classification.md`. Step 8 hands this list to the
adversarial review.
