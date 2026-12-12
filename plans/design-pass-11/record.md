# Design Pass — `dom`: `Tempo`, `TempoResolver`, `SongTempoMark`, `TempoMarking`, `BeatChange`

Run by `/design-pass 11` — register row `11`, *Tempo and beat*.

**Status:** 🔄 in progress

**Target.** Production: `Tempo.java`, `BeatsPerMinute.java`, `TempoMarking.java`,
`BeatChange.java`, `TempoMap.java`, and, from step 3, `QuarterNotesPerMinute.java`,
and from step 7b `EditOutcome.java`, `EditSession.java` and `MutationReplayer.java`, all in `src/main/java/songscribe/dom/`;
`src/main/java/songscribe/io/MetronomePrint.java` and
`src/main/java/songscribe/midi/PlaybackTempo.java`, also from step 3. From step 7b, in
`src/main/java/songscribe/ui/dialog/`: `SongTempoController.java`, `TempoDialog.java` and
`MarkDialog.java`; and `NumericSpinner.java` in `src/main/java/songscribe/ui/component/`. Tests, all under
`src/test/java/songscribe/`: `dom/BeatsPerMinuteTest.java`, `dom/QuarterNotesPerMinuteTest.java`,
`dom/BeatChangeTest.java`, `dom/TempoMapTest.java`, `dom/EditRefusalTest.java` (fixture
`dom/TempoSongs.java`), `io/MetronomePrintTest.java`, `midi/MidiPlaybackSpeedTest.java`,
`midi/MidiEventFactoryTest.java` (helpers added to `midi/MidiSequences.java`); kept from other rows: `io/TempoIOTest.java` (trimmed),
`io/musicxml/MusicXmlTempoReadTest.java`, `e2e/SpeedRangeTest.java`,
`e2e/MetronomeCommandsTest.java`, `e2e/SongTempoDialogTest.java`, `e2e/RepeatMergeKeepsTempoChangeTest.java`, `e2e/NumericSpinnerRangeTest.java`, `e2e/PreferencesDialogTest.java`.
From the redundant-mark work, production in `src/main/java/songscribe/dom/`: `RedundantMarks.java` and `RedundantMarkRule.java`; in `src/main/java/songscribe/ui/dialog/`: `MetronomeDialogController.java`. Its test files are those that [the plan](../tempo-reconciliation.md) lists in Phase 4.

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

- **→ Step 8.** `DirectionBuilder.setSoundTempo` writes the speed without rounding. After a chain
  of four or more beat changes, the division can write text such as `83.00000000000001`; chains of
  one to three write exact text. The reader ignores `<sound tempo>`, so only another program reads
  it. Whether the writer rounds, and to how many places, is open.
- **→ The user decides.** `StaffElement.applyConversionFrom` (`dom/StaffElement.java`) copies every
  attachment, whatever the new type is. A click that replaces a note with a barline so leaves the
  note's metronome mark on the barline, although `Tempo Change…` and `Beat Change…` are disabled on
  a barline. A fermata and a dynamic are copied the same way. Its Javadoc promises only the
  attributes that still apply under the new type.
- **→ Step 8.** `SizePane.FONT_SIZE_RANGE` holds the unnamed literals 6 and 128.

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
   after the modification rules, because `SamePitchRule` and `SongStartRule` delete elements there
   and a grace note or a barline can hold a metronome mark. A refused edit is reversed and leaves
   nothing; `Song.withModification` answers `EditOutcome`, `Song.whenAccepted` takes the changes an
   edit makes outside the song, and `ScoreViewController.editWasRefused` shows the one alert, with
   the user's text. `MetronomeDialogController.validate` refuses an out-of-range beat change with its own title and text.
   `MutationReplayer` and `FontTarget` moved from `undo` to `dom`. `EditModeManager.elementWasModified`
   dropped the marks of a repeat barline it merged; it keeps them now. `EditRefusalTest` and
   `e2e/SpeedRangeTest` pass.
4. A tempo change or beat change is redundant when the beat and the speed in force at its element
   equal those in force before it, unless it is a repeat restatement: a tempo change at the start of
   a repeated section that repeats the tempo before it, in a section whose tempo at the closing
   repeat is different. The user writes a restatement; the song never adds one. An edit that makes a
   mark redundant is accepted, and `RedundantMarkRule` removes and reports the mark in the same
   edit; a load removes and reports it likewise. The tempo dialog and the Beat Change dialog refuse a
   mark that is redundant or that makes another mark redundant. See
   [tempo-reconciliation.md](../tempo-reconciliation.md).

After a fix in a later step, run only the classes that cover it, never a whole suite, as the user
decided. Any e2e run needs the user's approval. Say "eighth note" and "quarter note" to the user,
not "quaver" and "crotchet".

## Domain promises decided

### `MidiSequenceBuilder`

Speed of the element that playback lands on after a repeat jumps back or an ending is skipped

  Proposing: that element plays at the speed in force at its location in the score, not at the
  speed that was in force where playback left off.

  Today: the proposal and the code agree. `MidiSequenceBuilder.buildSequenceWithRepeats` and
  `addLineSkippingFirstEndings` send a speed event, from `TempoMap.quarterNotesPerMinuteAt`, at the
  element they land on. Before step 2 the repeat carried the speed across the jump and sent no
  event, so step 2 changed the behavior; the user chose shape E but did not confirm this
  consequence.

  Also defensible: the repeat continues at the speed in force at the jump, as a performer who
  carries the later tempo into the repeat would play it.

End of the sequence

  Proposing: the sequence, and so the playback, ends where the last played element's written
  duration ends, not where its sound releases.

  Today: the proposal and the code agree. `MidiSequenceBuilder.buildSequence` places
  `END_OF_TRACK` at that tick, and `PlaybackController` stops on it. The promise comes from a
  reading of the method body and its comment.

  Also defensible: playback ends when the last sound releases, because a listener hears nothing
  after that.
