# Design Pass — `midi`

Run by `/design-pass 27` — register row `27`, *MIDI*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/dom/PlayOrder.java`, and in
`src/main/java/songscribe/midi/`: `MidiMetaMessageTypes.java`, `MidiProgram.java`,
`MidiSequenceBuilder.java`, `PlaybackNoteDuration.java`, `PlaybackSettings.java`,
`PlaybackTempo.java`, `PlaybackTrack.java`, `PlayingNoteMarker.java`, `SlideShape.java`,
`Tick.java`, `Velocity.java`, `VelocityMap.java`, `package-info.java`. The pass also added
`Line.performedTicksAt`, `Ending.firstPassRange`, `ElementLocation.SONG_START`,
`ElementSelection.startLocation` and `Prefs.getDefaultInt(PrefsKey)`. Tests, all in `src/test/java/songscribe/midi/`:
`MidiPlaybackSpeedTest.java`, `MidiRepeatTest.java`, `MidiTieTest.java`,
`PlaybackTrackTest.java`, `PlayingNoteMarkerTest.java`, and the helpers
`MidiLetters.java`, `MidiSequences.java`, `package-info.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, MIDI sequence building. The order is trivial, and no state lacks an owner. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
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

- **→ Step 5.** No test covers the playback of a slide or of a grace note, the marker of a playing
  note in a sequence, or a nested repeat (`PlayOrder` goes back one time for each right
  repeat, so the walk always ends).
- **→ Step 5.** No test covers playback where the order of play parts a tie: a pitch whose tied note
  does not sound next releases, and a tied note reached without the note tied to it strikes
  (`MidiSequenceBuilder.build`). The cases are a repeat that goes back, a skipped first ending, and
  a start on a tied note.
- **→ Step 5.** No test covers `VelocityMap.from` (dynamics across lines, accent, a repeat) or the
  tuplet rounding of `Line.performedTicksAt`.
- **→ Step 5.** No test covers a glissando between equal pitches in playback, or a grace slide of 0
  ticks.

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

  Proposing: when playback does not go from a tied note to the note its tie leads to (a repeat goes
  back, or a first ending is skipped), the tied note stops sounding at the end of its own time. A
  note that playback reaches without the note tied to it, also the first note of a playback from a
  selection, is struck.

  Today: before this pass, the tied note sounded on to the end of the playback, and the note reached
  without it was silent. So the proposal is a change, not a description.

  Also defensible: a playback that starts inside a tie chain stays silent until the next struck
  note, or starts from the first note of the chain.

  Not settled: *Settled promises* has no entry on the playback of ties. The start commit's Javadoc
  and tests say only that a tied note starts no new note, for notes that follow one another, and no
  commit about ties in playback names a repeat, an ending or a selection.
