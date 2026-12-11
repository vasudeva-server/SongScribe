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

None. The register held no carry-forward finding tagged for pass 11.

## Findings raised

- **→ Step 4.** The Javadoc of `AttachmentDialogController.dataWasModified` says that a write of a
  beat-defining attachment checks every later tuplet again. No code does: a tuplet keeps itself on
  that change (`Tuplet.outcomeForModification`), and the beat barrier is judged only when a tuplet
  is made.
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

### `TempoMap`

`TempoMap` speed at a location reached by a repeat

  Proposing: when playback jumps back to the start of a repeated section, the section plays
  from the speed in force at that location in the score, not the speed in force where the jump
  was made.

  Today: `MidiSequenceBuilder.buildSequenceWithRepeats` carries `currentTempo` across the jump
  and sends no tempo event, so a tempo change inside the section makes the repeat start at the
  changed speed. So the proposal is a change. It follows from shape E (item 2), which answers
  the speed by score position; the user chose E but did not confirm this consequence.

  Also defensible: the repeat continues at the speed in force at the jump, as a performer who
  carries the later tempo into the repeat would play it.
