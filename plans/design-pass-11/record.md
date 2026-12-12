# Design Pass — `dom`: `Tempo`, `TempoResolver`, `SongTempoMark`, `TempoMarking`, `BeatChange`

Run by `/design-pass 11` — register row `11`, *Tempo and beat*.

**Status:** 🔄 in progress

**Target.** Production: `Tempo.java`, `BeatsPerMinute.java`, `TempoMarking.java`,
`BeatChange.java`, `TempoMap.java`, and, from step 3, `QuarterNotesPerMinute.java` and
`SpeedRangeRule.java`, all in `src/main/java/songscribe/dom/`;
`src/main/java/songscribe/io/MetronomePrint.java` and
`src/main/java/songscribe/midi/PlaybackTempo.java`, also from step 3. From step 7b, in
`src/main/java/songscribe/ui/dialog/`: `SongTempoController.java`, `TempoDialog.java` and
`MarkDialog.java`; and `NumericSpinner.java` in `src/main/java/songscribe/ui/component/`. Tests, all under
`src/test/java/songscribe/`: `dom/BeatsPerMinuteTest.java`, `dom/QuarterNotesPerMinuteTest.java`,
`dom/BeatChangeTest.java`, `dom/TempoMapTest.java`, `dom/SpeedRangeRuleTest.java` (fixture
`dom/TempoSongs.java`), `io/MetronomePrintTest.java`, `midi/MidiPlaybackSpeedTest.java`,
`midi/MidiEventFactoryTest.java` (helpers added to `midi/MidiSequences.java`); kept from other rows: `io/TempoIOTest.java` (trimmed),
`io/musicxml/MusicXmlTempoReadTest.java`, `e2e/SpeedRangeTest.java`,
`e2e/MetronomeCommandsTest.java`, `e2e/SongTempoDialogTest.java`, `e2e/NumericSpinnerRangeTest.java`, `e2e/PreferencesDialogTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Inventory | ✅ | with 2 | — | |
| 2 Class design | ✅ | ✅ | [step-2-build.md](step-2-build.md) | |
| 3 Unrepresentable states and placement | ✅ | ✅ | [step-3-build.md](step-3-build.md) | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | `e2e` classes untouched, none run |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | 🔄 | n/a | — | Passed once, at `6178008c`. Runs again after the work at the visual gate |
| 7b Visual gate | 🔄 | n/a | — | Resume at *Decisions at the visual gate*, item 3 |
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
   and reports. Not started.

### Item 3: what is left

**The user has not chosen the structure.** Ask before you build; both were put to the user:

- **A. At the close of the outermost bracket** (`EditSession.endModification`): one place sees
  every edit, and takes back one that leaves a speed out of range. `ScoreViewController.editSelection`
  clears the selection inside the bracket, and `handleCut` fills the clipboard before it, so neither
  is in the batch that is taken back. The dialogs need their own test as well, because
  `StandardDialog.commitOnOk` closes after a commit. `EditSession` cannot invert a batch today:
  `MutationReplayer.undoBatch` is in `undo`, takes a `FontTarget`, and records a batch of its own.
- **B. In each command, before its bracket opens:** nothing is taken back, and the dialogs ask the
  same question in `validate`. The compiler does not make a new command ask, and one that does not
  leaves a song whose saved file `DocumentValidation.requireSpeedsInRange` refuses as corrupt.

With either one:

- `SpeedRangeRule` goes, and with it `ChangeHeading.BEAT_CHANGES_REMOVED`,
  `RecordedChange.beatChangeRemoved`, the strings `report.beat.changes.removed` and
  `report.reason.beat.change.out.of.range`, `SpeedRangeRuleTest`, and the second case of
  `SpeedRangeTest`, which pins the removal. `guides/subsystems/song-tempo.md` lists the rule.
- `BeatChangeController.validate` tests only the result of its own beat change. It must also test
  the beat changes after it.
- The alert text proposed to the user, who has not answered: "This tempo would make the music slower
  or faster than any tempo can be at a later beat change."
- A dialog's Remove runs with no validation (`StandardDialog`, the `remove` listener).
- Look for other edits that change a metronome mark, such as a click that replaces a note
  (`PreviewElementInserter.handleClick`).

### After item 3

1. Run both suites again. Ask the user first. A flag before `e2e`, as in
   `./scripts/test.sh --keep-going e2e`, does not match the user's approval rule, so use
   `./scripts/test.sh e2e`. Run it in the foreground.
2. Give the user a new list of visual checks, derived from the call sites. The user has reported
   only the alert of a refused beat change, which passed. Not yet reported: the song tempo mark, a
   tempo change, a beat change, a hidden metronome, the spinner's layout, the Font dialog, the
   Preferences sliders, and playback at 50% and 150%. New since then: the double-click on the song
   tempo mark, in edit mode too, where the note preview must win; no test covers that. Say "eighth
   note" and "quarter note" to the user, not "quaver" and "crotchet".
3. Mark 7a and 7b ✅.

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
