# Design Pass — `dom`: `Tempo`, `TempoResolver`, `SongTempoMark`, `TempoMarking`, `BeatChange`

Run by `/design-pass 11` — register row `11`, *Tempo and beat*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/dom/Tempo.java`,
`src/main/java/songscribe/dom/TempoResolver.java`,
`src/main/java/songscribe/dom/SongTempoMark.java`,
`src/main/java/songscribe/dom/TempoMarking.java`,
`src/main/java/songscribe/dom/BeatChange.java`. Tests:
`src/test/java/songscribe/dom/TempoMarkingTest.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Inventory | ✅ | with 2 | — | |
| 2 Class design | ✅ | ✅ | [step-2-build.md](step-2-build.md) | |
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

None. The register held no carry-forward finding tagged for pass 11.

## Findings raised

- **→ Step 3.** How the model refuses a note that holds both a tempo change and a beat change:
  one attachment slot for both kinds, or a refusal on the put. Decided already, whatever step 3
  chooses: the editor disables the command that adds a beat change on a note that has a tempo
  change, and the command that adds a tempo change on a note that has a beat change; and a file
  that holds both fails to load as corrupt (findings-1-2, item 1).
- **→ Step 3.** How the model refuses a speed in force below the floor, `TempoMap.MIN_QUARTER_NOTES_PER_MINUTE`, which is what MIDI can play at the slowest playback percentage. Every edit that can
  lower the speed is a producer: add or delete a tempo change, add or delete a beat change,
  paste, edit the song's tempo, and load. A file that holds such a speed fails to load as
  corrupt. Check whether the lint flag that blocks Play fits.
- **→ Step 3.** The owner of the rule for what one element defines: `TempoMap`, or `StaffElement`,
  since the rule reads only one element's attachments.
- **→ Step 3.** The class in `songscribe.io` that the tempo-marking conversion lands in (item 10),
  and `hideMetronome`, a `boolean` that selects a shape.
- **→ Step 3.** `BeatChange.fromLegacyName` holds legacy file spellings in `dom`; its one caller
  is `io/StaffElementIO`.
- **→ Step 3.** `Tempo.DEFAULT_BPM`, `DEFAULT_TYPE`, `DEFAULT_MARKING` and `Tempo()` state the
  default tempo twice (`Tempo.java:37-45`).
- **→ Step 3.** `Tempo.haveSameBeat`: with the `beat` component, its one caller can compare two
  beats itself. Its dead `@Nullable`s are a defect, fixed in the build.
- **→ Step 9.** `guides/subsystems/song-tempo.md` lists neither `BeatChange` nor
  `BeatChangeAttachment`, nor `TempoMap` or `BeatsPerMinute`.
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
- **→ Row 27.** `MidiEventFactory.addTempoEvent(Track, int ticks, int quarterNoteBpm)` takes two
  adjacent `int`s, and `PlaybackController.tempoChangePercent` has no range in the model.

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
