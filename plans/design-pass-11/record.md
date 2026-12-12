# Design Pass — `dom`: `Tempo`, `TempoResolver`, `SongTempoMark`, `TempoMarking`, `BeatChange`

Run by `/design-pass 11` — register row `11`, *Tempo and beat*.

**Status:** 🔄 in progress

**Target.** Production: `Tempo.java`, `BeatsPerMinute.java`, `TempoMarking.java`,
`BeatChange.java`, `TempoMap.java`, and, from step 3, `QuarterNotesPerMinute.java` and
`SpeedRangeRule.java`, all in `src/main/java/songscribe/dom/`;
`src/main/java/songscribe/io/MetronomePrint.java` and
`src/main/java/songscribe/midi/PlaybackTempo.java`, also from step 3. Tests:
`src/test/java/songscribe/dom/TempoMarkingTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Inventory | ✅ | with 2 | — | |
| 2 Class design | ✅ | ✅ | [step-2-build.md](step-2-build.md) | |
| 3 Unrepresentable states and placement | ✅ | ✅ | [step-3-build.md](step-3-build.md) | |
| 4 Contracts | ✅ | n/a | — | |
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

None. The register held no carry-forward finding tagged for pass 11.

## Findings raised

- **→ Step 5.** Contracts a test derives from, with the callers that rely on each: `BeatsPerMinute.of`
  and the constructor range; `QuarterNotesPerMinute.isInRange` (tolerance at both ends of `MIN` and
  `MAX`); `BeatChange.applyTo`; `TempoMap` (`isBarrier`, `speedChangesAt`, `firstOutOfRange`); the
  speed after a repeat jump or a skipped ending, and the end of the sequence, which are clauses of
  `MidiSequenceBuilder`; `SpeedRangeRule.apply` (every speed in
  range afterwards, one report entry per removed beat change); `MetronomePrint.marking` (the table of
  shown, hidden with text, hidden without text, and whitespace-only text).
- **→ Step 5.** `src/test/java/songscribe/prefs/PrefsTest.java` uses
  `PrefsKey.TEMPO_CHANGE_PERCENT` as an arbitrary `int` preference. The key now holds a
  `PlaybackTempo`, so the test needs a key that holds an `int`.
- **→ Step 9.** `src/test/manual/songscribe/ui/dialog/Preferences.md` line 3 does not list
  `PlaybackTempo` and `SliderStep`.
- **→ Step 9.** `guides/subsystems/song-tempo.md` lists the deleted `TempoResolver` and
  `SongTempoMark`, and lacks `BeatChange`, `BeatChangeAttachment` and the types step 3 adds. Its
  one rule must also cover the beat-change command on the song's first element.
- **→ Row 7, the user decides.** No edit that adds, changes or removes a tempo change or a beat
  change judges the tuplets after it again: `Tuplet.outcomeForModification` keeps a tuplet on that
  field, no `ModificationRule` judges tuplets, and `TupletValidator.sitesFrom` serves the load
  only. `TupletLoadPass` states that the beat barrier constrains creation, not a document that
  exists. Whether an edit of a mark must judge later tuplets again is open.
- **→ Row 12.** The song's tempo has two write routes, `Song.setTempo` (`Song.java:540`) and
  `Song.tempoDidChange` (`Song.java:1029`), and the equality check is made twice, once more in
  `SongSettingsController.applyTempo`.
- **→ Row 12.** `Attribution.getUserXOffsetSs` answers `0.0` while the inherited setter still
  stores a value.
- **→ Row 13.** `MetadataChange` holds untyped `@Nullable Object` values
  (`message/mutation/MetadataChange.java:24`), so `ScoreViewController.redefinesBeat` casts them
  to `Tempo` (`ui/component/ScoreViewController.java:596`).
- **→ Row 27.** `dom` imports `midi` for `MidiSequenceBuilder.PPQ` (`NoteValue.java:28`). The
  tick resolution is a fact about note values, so `dom` owns it and `midi` reads it.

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
