# Design Pass — `midi`

Run by `/design-pass 27` — register row `27`, *MIDI*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/dom/PlayOrder.java`, and in
`src/main/java/songscribe/midi/`: `ControlChange.java`, `MidiMetaMessageTypes.java`,
`MidiProgram.java`, `MidiSequenceBuilder.java`, `PlaybackChannel.java`, `PlaybackNoteDuration.java`,
`PlaybackSettings.java`, `PlaybackTempo.java`, `PlaybackTrack.java`, `ReachedElementMarker.java`,
`SlideShape.java`, `Tick.java`, `Velocity.java`, `VelocityMap.java`, `package-info.java`; and, in
`src/main/java/songscribe/ui/playback/`: `NotePreview.java`, `SequencePlayer.java`. The pass also added
`Line.performedTicksAt`, `Ending.firstPassRange`, `ElementLocation.SONG_START`,
`ElementSelection.startLocation` and `Prefs.getDefaultInt(PrefsKey)`. Tests, in `src/test/java/songscribe/midi/`:
`MidiMarkerTest.java`, `MidiPlaybackSpeedTest.java`, `MidiSlideTest.java`, `MidiTieTest.java`,
`MidiVelocityTest.java`, `PlaybackTrackTest.java`, `ReachedElementMarkerTest.java`, and the helpers
`MidiLetters.java`, `MidiSequences.java`, `package-info.java`; in `src/test/java/songscribe/dom/`:
`LineTest.java`, for `Line.performedTicksAt`, `PlayOrderTest.java`, the helper `NotatedSong.java`,
which `PlayOrderTest.java` and `RepeatSectionsTest.java` use, and the helper `NoteDurationCase.java`,
which `DotsTest.java` and `src/test/java/songscribe/io/musicxml/TicksTest.java` use; and, in
`src/test/java/songscribe/ui/playback/`: `InstrumentStateTest.java`, the helper `SequencerReader.java`,
and `package-info.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | One system, MIDI sequence building. The order is trivial, and no state lacks an owner. |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7a Suite gate | ✅ | n/a | — | |
| 7b Visual gate | ✅ | n/a | — | |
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
- A grace note with no glissando is valid. `MidiSequenceBuilder.play` keeps a grace note waiting for the
  next strike, and slides from it, only inside its line and only while playback goes to the next element
  of the score. How a grace note with no glissando sounds inside its line is not decided: the user left
  it for the support of unpaired grace notes, which GitHub issue #877 holds. Do not ask about it, and
  do not change it, without that support.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested to the
register at step 9, before this file is deleted.

None.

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

  Proposing: no slide from a grace note crosses the end of a line, or a place where playback does not
  go to the next element of the score (a repeat goes back, or a first ending is skipped).

  Today: before this pass, with repeats taken, the first note of a line slid in from a grace note at
  the end of the line before it, and the first note of a repeated section slid in from a grace note at
  the end of the section. With repeats not taken, no slide crossed a line. So the proposal is a change,
  not a description.

  Also defensible: nothing for the end of a line, because the app lets no slide cross a line. At a
  repeat, the note that playback goes back to slides in from the grace note that sounded before it.

  Not settled: *Settled promises* has only the entry on a grace note with no glissando, which names
  neither a line nor a repeat. No guide states it.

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

`PlayOrder`

  Proposing: playback reaches a bar line, or any other element that is not a note or a rest, each time
  that it goes past it. A right repeat that goes back is not reached at that time; it is reached when
  playback goes past it.

  Today: the same. The proposal is a description, not a change.

  Also defensible: a right repeat is also reached when it goes back. Nothing sounds different.

  Not settled: the contract of `PlayOrder.from` named only notes, rests, grace notes and the terminal.

`Line`

  Proposing: each element of a tuplet takes its own played duration at the ratio of the tuplet, to
  within one tick.

  Today: the same. The proposal is a description, not a change.

  Also defensible: nothing. Any other share would play a triplet of a quarter and an eighth as
  something other than what is printed.

  Not settled: the contract of `Line.performedTicksAt` promised only that the times of a tuplet add
  up to the performed time of the whole, which a tuplet that gives all the time to its first note
  also keeps.
