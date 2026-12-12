# Design Pass — `dom`: `Tempo`, `BeatsPerMinute`, `QuarterNotesPerMinute`, `TempoMarking`, `BeatChange`, `TempoMap`, `MetronomeMarks`, `StartingMark`

Run by `/design-pass 11` — register row `11`, *Tempo and beat*.

**Status:** 🔄 in progress

**Target.** Production, under `src/main/java/songscribe/`:

- `dom/`: `Tempo.java`, `BeatsPerMinute.java`, `QuarterNotesPerMinute.java`, `TempoMarking.java`,
  `BeatChange.java`, `TempoMap.java`, `MetronomeMarks.java`, `StartingMark.java`,
  `AttachmentLoadPass.java`, `EditSession.java`, `EditOutcome.java`, `EditAnswer.java`,
  `MutationReplayer.java`, `RefusedSongException.java`, `SpeedOutOfRangeException.java`
- `io/`: `MetronomePrint.java`
- `midi/`: `PlaybackTempo.java`, `PlaybackNoteDuration.java`
- `ui/component/`: `NumericSpinner.java`, `StartingMarkPrompt.java`
- `ui/dialog/`: `MetronomeDialogController.java`, `SongTempoController.java`, `TempoDialog.java`,
  `MarkDialog.java`, `AfterCommit.java`

Tests, under `src/test/java/songscribe/`:

- `dom/`: `BeatsPerMinuteTest.java`, `QuarterNotesPerMinuteTest.java`, `BeatChangeTest.java`,
  `TempoMapTest.java`, `MetronomeMarksTest.java`, `EditRefusalTest.java`, `SongLoadTest.java`
  (fixture `TempoSongs.java`)
- `io/`: `MetronomePrintTest.java`, `TempoIOTest.java`, `musicxml/MusicXmlTempoReadTest.java`
- `midi/`: `MidiPlaybackSpeedTest.java`, `MidiEventFactoryTest.java` (fixture `MidiSequences.java`)
- `ui/dialog/`: `AttachmentDialogControllerTest.java`
- `e2e/`: `SpeedRangeTest.java`, `MetronomeCommandsTest.java`, `SongTempoDialogTest.java`,
  `RedundantTempoChangeTest.java`, `NumericSpinnerRangeTest.java`, `PreferencesDialogTest.java`,
  `StartingMarkPromptTest.java`, `AttachmentNotHeldReportTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Inventory | ✅ | with 2 | — | |
| 2 Class design | ✅ | ✅ | [step-2-build.md](step-2-build.md) | |
| 3 Unrepresentable states and placement | ✅ | ✅ | [step-3-build.md](step-3-build.md) | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | `e2e` classes untouched, none run |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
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

None. The register held no carry-forward finding tagged for pass 11.

## Findings raised

- **→ Row 23.** `TempoSectionTest` (checkbox enablement, the none row) tests a widget's wiring in a unit test; the dialog guide puts that in the controller's tests or an e2e path.
- **→ Step 9.** `src/test/manual/songscribe/ui/dialog/Preferences.md` line 3 does not list
  `PlaybackTempo` and `SliderStep`.
- **→ Row 7, the user decides.** No edit that adds, changes or removes a tempo change or a beat
  change judges the tuplets after it again: `Tuplet.outcomeForModification` keeps a tuplet on that
  field, no `ModificationRule` judges tuplets, and `TupletValidator.sitesFrom` serves the load
  only. `TupletLoadPass` states that the beat barrier constrains creation, not a document that
  exists. Whether an edit of a mark must judge later tuplets again is open.
- **→ Row 12.** `Attribution.getUserXOffsetSs` answers `0.0` while the inherited setter still
  stores a value.
- **→ Row 13.** `MetadataChange` holds untyped `@Nullable Object` values
  (`message/mutation/MetadataChange.java:24`), so `ScoreViewController.redefinesBeat` casts them
  to `Tempo` (`ui/component/ScoreViewController.java:596`).
- **→ Row 27.** `MidiSequenceBuilder` has no test for an unbalanced `:|` that plays as an ordinary
  bar (`buildSequenceWithRepeats`, `sectionStart == null`, a promise its Javadoc states), nor for an
  ending that closes a repeat or a first ending that starts before the line start
  (`addLineSkippingFirstEndings` span branches). None touches speed or the end of the sequence.
- **→ Row 27.** `dom` imports `midi` for `MidiSequenceBuilder.PPQ` (`NoteValue.java:28`). The
  tick resolution is a fact about note values, so `dom` owns it and `midi` reads it.

## Decisions at the visual gate

The user decided these at step 7b. They bind where an earlier findings document disagrees.

1. One Enter in a `NumericSpinner` commits a value in range and presses the default button.
   Built; `NumericSpinnerRangeTest` passes.
2. Song Settings loses its Music tab. A double-click on the song tempo mark opens the tempo
   dialog on the song's tempo, so one dialog edits every tempo. The mark is never selected, as the
   attribution is not, and in edit mode the note preview wins over it. `Tempo Change…` stays
   disabled on the song's first element. Built, and `SongTempoDialogTest` passes: `SongTempoController`,
   `TempoDialog`, `MarkDialog` and `HitTarget.SongTempo`. With the Music tab
   went `TempoDidChangeNotification`, whose only sender it was, so `Song.setTempo` is the one
   route that writes the song's tempo.
3. No edit removes a beat change that it takes out of the speed range; every such edit is refused
   with an alert and changes nothing: the tempo dialog, the Beat Change dialog, their Remove
   buttons, delete, cut and paste. This replaces findings-3 item 3, where `SpeedRangeRule` removes
   and reports.
   Built: the check runs in `EditSession.endModification`, at the close of the outermost bracket and
   after the modification rules, because `SamePitchRule` deletes a grace note there, and a grace
   note can hold a metronome mark. A barline holds no mark (`ElementType.canHold`). A refused edit is
   reversed and leaves nothing; `Song.edit` answers `EditOutcome`, `Song.whenAccepted` takes the
   changes an edit makes outside the song, and `ScoreViewController.editWasRefused` shows the one
   alert, with the user's text. `MetronomeDialogController.validate` refuses an out-of-range beat
   change with its own title and text.
4. A tempo change or beat change is redundant when the beat and the speed in force at its element
   equal those in force before it, unless it is a repeat restatement: a tempo change at the start of
   a repeated section that repeats the tempo before it, in a section whose tempo at the closing
   repeat is different. The user writes a restatement; the song never adds one. An edit that makes a
   mark redundant is accepted, and `MetronomeMarks.settle` removes and reports the mark in the same
   edit; a load removes and reports it likewise. The tempo dialog and the Beat Change dialog refuse a
   mark that is redundant or that makes another mark redundant. See
   [tempo-reconciliation.md](../tempo-reconciliation.md).

After a fix in a later step, run only the classes that cover it, never a whole suite, as the user
decided. Any e2e run needs the user's approval. Say "eighth note" and "quarter note" to the user,
not "quaver" and "crotchet".

## Domain promises decided

### `MidiSequenceBuilder`

Speed of the element that playback lands on after a repeat jumps back or an ending is skipped

  Confirmed by the user: after a repeat, each note plays at the speed written at its own place in
  the score, not at the speed that was in force where playback left off. The code does this.

End of the sequence

  Confirmed by the user: playback ends where the written length of the last note or rest ends, not
  where its sound releases. The code does this.
