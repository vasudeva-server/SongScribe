# Design Pass — `midi`

Run by `/design-pass 27` — register row `27`, *MIDI*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/dom/PlayOrder.java`, and in
`src/main/java/songscribe/midi/`: `MidiMetaMessageTypes.java`, `MidiSequenceBuilder.java`,
`PlaybackNoteDuration.java`, `PlaybackSettings.java`, `PlaybackTempo.java`,
`PlaybackTrack.java`, `PlayingNoteMarker.java`, `SlideShape.java`, `VelocityMap.java`,
`package-info.java`. Tests, all in `src/test/java/songscribe/midi/`:
`MidiPlaybackSpeedTest.java`, `MidiRepeatTest.java`, `MidiTieTest.java`,
`PlaybackTrackTest.java`, `PlayingNoteMarkerTest.java`, and the helpers
`MidiLetters.java`, `MidiSequences.java`, `package-info.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, MIDI sequence building. The order is trivial, and no state lacks an owner. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ⏳ | ⏳ | — | |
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

- Built in step 2: `NoteValue.TICKS_PER_QUARTER` replaces `MidiSequenceBuilder.PPQ`.
- **→ Step 5.** No test starts playback inside a first ending without repeats. `PlayOrder` goes to
  the second ending there. The other untested branch, a right repeat that ends a second ending, is
  gone: an `Ending` cannot end on a right repeat (`ElementType.isEndingTerminal`).
- A grace note with no glissando is valid. `MidiSequenceBuilder.play` keeps every grace note waiting
  for the next strike, and slides from it. How such a grace note sounds is not decided: the user left
  it for the support of unpaired grace notes, which GitHub issue #877 holds. Do not ask about it, and
  do not change it, without that support.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

- **→ Step 3.** The `masterVelocity` parameter of `VelocityMap.build` has one caller, which passes
  `MAX_VELOCITY`.
- **→ Step 3.** `PlaybackSettings.instrument` is a raw `int` from 0 to 127, and `playWithRepeats` is a
  boolean that selects a mode.
- **→ Step 3.** `MidiSequenceBuilder.elementTicks` is a function of a line and an index only. It
  belongs in `dom`.
- **→ Step 3.** `MidiSequenceBuilder.buildFullSequence` and `buildFromNoteToEnd` are one operation
  with two entry points.
- **→ Step 3.** `PlaybackController` (row 26) holds the four fields of `PlaybackSettings` as separate
  statics.
- **→ Step 5.** No test covers the playback of a slide or of a grace note, the marker of a playing
  note in a sequence, or a nested repeat (`PlayOrder.withRepeats` goes back one time for each right
  repeat, so the walk always ends).

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 8 hands this list to the
review.

`MidiSequenceBuilder`

  Proposing: when a note has a grace note in front of it and also its own glissando or fall, the
  slide from the grace note ends at the latest where the note's own slide starts.

  Today: before this pass, the two slides ran over the same time on a short note, and the note
  played wrong pitches. So the proposal is a change, not a description.

  Also defensible: the slide from the grace note keeps its full length, and the note's own slide
  starts later. That makes the glissando or the fall shorter than on a note with no grace note.

  Not settled: *Settled promises* has only the entry on a grace note with no glissando. No guide
  and no test states it, and no commit about slides in playback names a grace note whose host slides.
