# Design pass 27, step 2: class design of `midi`

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.
`find_references` is `ide_find_references` on the named symbol, with the whole project as scope.

## Decisions

None. Each item below has one structure with no real downside.

## Confirmations

**Decision:** confirmed as written, except the items that carry their own line.

### 1. `MidiSequenceBuilder` is the one type of a build; `LineTrackBuilder` and `PlaybackInputs` dissolve into it

**Structure.** One build of a sequence is one concept. Today three types hold it in pieces, and
the pieces pass each other as parameters. After this step the system has these types:

```
ui.playback.PlaybackController        ui.dialog.PreferencesDialog.ScaleAction
        │  song, PlaybackSettings, start        │
        ▼                                       │
midi.MidiSequenceBuilder ── one build ──────────┼───────────────┐
        │ asks                 │ reads          │ writes        │ writes
        ▼                      ▼                ▼               ▼
dom.PlayOrder           midi.VelocityMap     midi.PlaybackTrack ◄── midi.SlideShape
(item 2)                dom.TempoMap         (item 3)               (item 4)
        │                                       │ writes
        ▼                                       ▼
dom.RepeatSections, dom.Ending          midi.PlayingNoteMarker,
                                        midi.MidiMetaMessageTypes (item 6)

dom.NoteValue  ◄── ticks per quarter note (item 5) ── midi, PreferencesDialog
```

- `MidiSequenceBuilder` holds the state of one build: the song, the `PlaybackSettings`, the
  `TempoMap`, the `VelocityMap`, the `PlaybackTrack`, and the pitch of a grace note that waits for
  the next struck note. It writes the header, asks `PlayOrder` for the elements, writes what each
  element sounds, and writes the end of the track.
- `LineTrackBuilder` dissolves into it. Its rules for one element (the marker, the key, the speed,
  the strike, the release, the slide) become rules of the build.
- `LineTrackBuilder.PlaybackInputs` is deleted. Its two components are state of the build.
- `SlideMidiHelper.pendingGracePitch` moves to the build. It is a fact about the order of the notes,
  not about the channel.

**Evidence.**
- `LineTrackBuilder` holds only `line` and `tempoMap` (`midi/LineTrackBuilder.java:48-49`). Each
  call gets the rest as parameters: `track`, `ticks`, `inputs`, `slideHelper`
  (`:127-133`, `:192-198`, `:255-260`, `:325-332`).
- `PlaybackInputs` has one producer, `midi/MidiSequenceBuilder.java:102-103`. It exists only to
  carry `settings` and the velocity map from one type to the other.
- `MidiSequenceBuilder` makes a new `LineTrackBuilder` for each line (`:121`) and again after each
  jump of a repeat (`:185`).
- `MidiSequenceBuilder` reaches into `LineTrackBuilder.addSpeedEvent` (`:237`, `:306`) and gives
  it the `settings` that `inputs` already holds.
- Each production caller makes a `MidiSequenceBuilder` and builds one time
  (`ui/playback/PlaybackController.java:337`, `:507`). `find_references` on `MidiSequenceBuilder`
  shows no instance that builds two times.
- `find_references` on `LineTrackBuilder` answers: `MidiSequenceBuilder` only, and no test.

**What rules out the other structure.** A separate type for "what one element writes" holds the
same state as the build, and neither type can work without the other. That is one concept in two
types.

### 2. The order of play has no type: add `PlayOrder`

**Decision:** as written, in `dom`, with these rules.
- The walk reads the terminal for its repeat mark. The output omits the terminal.
- The rules that differ between the modes stay: with repeats, a start inside a first ending plays
  that ending; without repeats, it goes to the second ending. A start inside a repeated section
  plays the section again from its start. The repeat mark that ends a second ending starts no
  third pass.
- The bend range and the waiting resets live for the whole build in both modes, because they are
  facts of the channel. The pitch of a grace note that waits keeps the lifetime that it has today:
  without repeats the build forgets it at the start of each line, and with repeats it does not.
  GitHub issue #877 holds how such a grace note sounds, so this pass does not change it.

**Structure.** `PlayOrder` gives the elements of a song in the order in which they sound, from a
start location, with repeats taken or not taken. It also says which elements playback reaches by a
jump: after a repeat goes back, and after a first ending is skipped. It reads only `Song`,
`RepeatSections`, `Ending` and `ElementLocation`, so it is a type of `dom`, beside
`RepeatSections`. `MidiSequenceBuilder` writes the elements in that order. It states the speed at
the first element and at each element that a jump reaches. That is one rule in one place.

The order leaves out the terminal of a line in both modes, as `Line.effectiveElementCount` defines
it. The walk still reads each element for a repeat mark.

**Evidence.**
- Two walks give the order today. Without repeats: `midi/MidiSequenceBuilder.java:110-130` and
  `addLineSkippingFirstEndings` (`:260-317`), which computes index spans. With repeats:
  `buildSequenceWithRepeats` (`:163-253`), which goes element by element.
- The rule "state the speed after a jump" is written two times: `:236-240` and `:304-308`. The
  speed at the start is a third write (`:99-100`).
- The lifetime of the slide state is decided in three places: one for each range
  (`midi/LineTrackBuilder.java:116`), one for each line with an ending
  (`midi/MidiSequenceBuilder.java:301`), and one for the song (`:173`).
- `LineTrackBuilder.addToTrack` has three overloads (`midi/LineTrackBuilder.java:100`, `:110`,
  `:127`) only because the two walks give it ranges of different shapes. The repeat walk calls it
  with a range of one element (`midi/MidiSequenceBuilder.java:243`).
- The two walks disagree about the terminal. The plain walk stops at `effectiveElementCount`
  (`:115`). The repeat walk goes to `elementCount` (`:184`), so it writes a marker for the terminal.
  With this item, playback with repeats does not write that marker. No note sounds differently.
- `dom` already computes where a repeat lands: `dom/TempoMap.java:151-191` and
  `dom/Ending.java:186` use `RepeatSections.sectionStart`.

**What rules out the other structures.** Two walks inside `MidiSequenceBuilder` keep each rule
above in two places. A `PlayOrder` in `midi` has no failure today, because `midi` is its only reader.
`dom` fits the code better: `RepeatSections` and `Ending` define the order, and they are there.

### 3. The track that a build writes has no type: add `PlaybackTrack`

**Decision:** as written, and the note on itself writes the resets that wait, so no caller can
omit them. Only the build asks for the bank select, because the scale of `PreferencesDialog`
writes none.

**Structure.** `PlaybackTrack` owns the `javax.sound.midi.Track` of a sequence, its one channel,
and the state that the written events leave on that channel: the pitch bend range, and whether the
pitch bend or the expression waits for a reset. Each event of a sequence is written through it:
bank and program, tempo, key signature, playing-note marker, note on, note off, a slide
(item 4), the resets, and the end of the track. It also makes the `Sequence` at the tick
resolution of item 5.

- `MidiEventFactory` dissolves into it.
- `SlideMidiHelper` is deleted. Its channel state and its message writers go here. Its shape
  calculations go to item 4.
- `PreferencesDialog.ScaleAction.buildScaleSequence` writes its scale through it.

**Evidence.**
- A raw `Track`, a tick and a channel go through each method of four classes. The channel is `0`
  at each call (`midi/LineTrackBuilder.java:119`, `:217`, `:289-298`, `:343-355`;
  `midi/MidiSequenceBuilder.java:96`, `:250`, `:314`).
- Query: text search for `new ShortMessage` in `src/main/**`. The answer has four classes that build
  a track event: `midi/LineTrackBuilder.java:398`, `:404`; `midi/SlideMidiHelper.java:256`, `:263`;
  `midi/MidiSequenceBuilder.java:325`, `:332`, `:336`; `ui/dialog/PreferencesDialog.java:794`,
  `:806`, `:815`. The other hits (`ui/playback/PlayThread.java`, `ui/playback/MidiController.java`)
  send to a live receiver and write no track. They stay with row 26.
- The channel state is in an object apart from the track that it describes
  (`midi/SlideMidiHelper.java:64`, `:69-70`). A caller pairs the two by hand, and a new helper for
  each line (`midi/LineTrackBuilder.java:116`) forgets the bend range that the track already has.
- `SlideMidiHelper` is two concepts in one class: the fields at `:64-70` and the instance methods
  are state of one playback; `:72-98` and `:149-266` are static calculations and writers. This
  settles the second `→ Step 2` fact of the record.
- `MidiEventFactory` has no state and three users: `MidiSequenceBuilder`, `LineTrackBuilder` and
  `PreferencesDialog.java:801` (`find_references` on `MidiEventFactory`).

**What rules out the other structure.** Static writers that take a `Track` keep the channel state
and the track in two objects, and keep four classes that build a `ShortMessage`.

### 4. The three slides are one concept: add `SlideShape`

**Decision:** as written, and `SlideShape` also owns the length of each slide (`SLIDE_RATIO`,
`GRACE_SLIDE_TICKS`) and the pitch bend range that its interval needs.

**Structure.** A slide is a ramp of pitch, with or without a ramp of expression, over a span of
ticks. `SlideShape` holds what differs between the slides: the pitch offset at the start and at
the end (in semitones from the sounding note), the exponent of the curve, and the share of full
expression at the start and at the end, or no expression ramp. There are three shapes: the
glissando into the next note, the fall, and the slide in from a grace note. `PlaybackTrack` writes
a shape over a span with one loop for a ramp. The constants of each shape (the exponents, the fall
of four semitones, the start share of the slide in) belong to `SlideShape`.

**Evidence.**
- `calculateBendValue` (`midi/SlideMidiHelper.java:83-90`) and `calculateSlideInBendValue`
  (`:149-155`) are one formula. Each gives `center + (from + t^e × (to − from)) / range × center`.
  The first has `from = 0` and `to = target − source`. The second has `from = grace − note` and
  `to = 0`, because `(1 − t^e) × from` equals `from + t^e × (0 − from)`.
- The two expression ramps are the same formula also: `:216-222` goes from 25% to 100%, and
  `:240` goes from 100% to 0.
- Four loops walk the same span in the same steps and differ only in the value and the message:
  `:163-167`, `:195-199`, `:219-225`, `:237-243`. This settles the rest of the second `→ Step 2`
  fact.
- The kind of slide is a `boolean` today: `linear` at `:83-85` and `:188-189`, `connecting` at
  `midi/LineTrackBuilder.java:265`.

**What rules out the other structure.** One function for each slide kind, as today, keeps the
formula two times and the loop four times. No hierarchy is necessary: the slides differ in values,
not in behavior.

### 5. `NoteValue` owns the ticks of a quarter note

**Structure.** `dom.NoteValue` declares the tick resolution of the model. `midi` reads it for the
resolution of a `Sequence`. `MidiSequenceBuilder.PPQ` is deleted, and `dom` no longer imports
`midi`. This is the first item of *Findings claimed*.

**Evidence.** `find_references` on `MidiSequenceBuilder.PPQ` answers 17 uses:
- `dom/NoteValue.java:28`, `:39-44`: each length of a note value is stated in it.
- `dom/BeatUnit.java:76`, `dom/Dots.java:57`, `src/test/java/songscribe/dom/DotsTest.java:37`:
  Javadoc links from `dom` into `midi`.
- `midi/MidiSequenceBuilder.java:92` and `ui/dialog/PreferencesDialog.java:792`: the resolution of
  a sequence. Item 3 puts both behind `PlaybackTrack`.
- `midi/SlideMidiHelper.java:53`: a sixth of a quarter note. `ui/dialog/PreferencesDialog.java:814`:
  `PPQ / 2`, which is `NoteValue.EIGHTH.ticks()`.
- `src/test/java/songscribe/midi/MidiEventFactoryTest.java:61`.

**What rules out the other structure.** A constant in `midi` makes the document model depend on
the playback package for the unit of its own lengths.

### 6. `MidiMetaMessageTypes` moves to `midi`; `PlayingNoteMarker` owns its own message type

**Decision:** as written, with two constants: `END_OF_TRACK` and `SET_TEMPO`. Step 6 deleted
`KEY_SIGNATURE` and `PlaybackTrack.setKey`: nothing reads the event, and no sequence goes to a file.
`SEQUENCE_NUMBER` moves into `PlayingNoteMarker`, its only reader.

**Structure.** `MidiMetaMessageTypes` moves from `ui.playback` to `midi`, with only the four
constants that have a reader. `PlayingNoteMarker` owns the whole form of its message: the meta type
and the bytes. `PlaybackTrack` writes the marker, and `PlaybackController` asks `PlayingNoteMarker`
to read a message. With item 7, `midi` no longer imports `ui.playback`. This settles the first
`→ Step 2` fact of the record.

**Evidence.**
- `find_references` on `MidiMetaMessageTypes` answers: three writers in `midi`
  (`midi/MidiEventFactory.java:73`, `:88`; `midi/LineTrackBuilder.java:188`;
  `midi/MidiSequenceBuilder.java:138`), and readers in
  `ui/playback/PlaybackController.java:172`, `:182`, `ui/dialog/PreferencesDialog.java:772` and
  `src/test/java/songscribe/midi/MidiSequences.java:108`.
- The same query shows uses of `SEQUENCE_NUMBER`, `END_OF_TRACK`, `SET_TEMPO` and `KEY_SIGNATURE`
  only. The other eleven constants (`ui/playback/MidiMetaMessageTypes.java:26-33`, `:36-37`, `:39`)
  have no reader. They are deleted.
- The form of the marker is in three places: the bytes in `midi/PlayingNoteMarker.java:45-62`, the
  type on the write in `midi/LineTrackBuilder.java:188`, and the type on the read in
  `ui/playback/PlaybackController.java:172`.

**What rules out the other structure.** The class in `ui.playback` makes `midi` import the UI
package for a fact of the MIDI file format.

### 7. `VelocityMap` is the only owner of the velocity of a played note

**Structure.** `midi` reads no velocity from `PlaybackController`. `VelocityMap` gives the
velocity of each note of a build. `PlaybackController.ACCENTED_NOTE_VELOCITY` is deleted.
`PlaybackController.NOTE_VELOCITY` stays, because the sound of a selected note uses it.

**Evidence.**
- The second velocity model, 100 and 127 with an accent, is read only in the fallback at
  `midi/LineTrackBuilder.java:391-393`. *Findings raised* already holds the fact that the fallback
  is dead, for step 3. The only maker of a `PlaybackInputs` gives a map
  (`midi/MidiSequenceBuilder.java:102-103`), and `VelocityMap.build` never returns null
  (`midi/VelocityMap.java:49-79`).
- `find_references` on `PlaybackController.ACCENTED_NOTE_VELOCITY`, production scope: one use,
  `midi/LineTrackBuilder.java:392`.
- `find_references` on `PlaybackController.NOTE_VELOCITY`: `midi/LineTrackBuilder.java:393` and
  `ui/playback/PlaybackController.java:79`. The record says that the fallback is the only use of
  both constants. That is not correct for `NOTE_VELOCITY`.

### 8. Defect: a slide on the host of a grace note changes the pitch of the slide in

**Decision:** not one range for each struck note. The slide in ends no later than the tick at which
the note's own slide starts, and each slide sets its own range at its own start tick. The bend is at
the center there, so the change of range makes no sound. One range for both slides leaves a second
fault: the slide in lasts 16 ticks (`midi/LineTrackBuilder.java:340`, `:354-355`), and the own slide
of a sixteenth note starts at tick 12 (`:291`), so the two write different bends over the same ticks.

**Structure.** A struck note sets the pitch bend range one time, to the largest interval that a
slide of that note reaches: the slide in from its grace note, and its own glissando or fall.
`PlaybackTrack` owns the range, and each `SlideShape` of the note is written against it.

**Evidence.**
- The slide in sets the range to the interval between the grace note and the host at the tick of
  the strike, and computes each bend value for that range (`midi/LineTrackBuilder.java:341-346`).
- When the same note releases with a slide, `addSlideMessages` sets the range again at the same
  tick, to the interval of that slide (`midi/LineTrackBuilder.java:233`, `:287-289`;
  `midi/SlideMidiHelper.java:170-178`).
- `Track.add` puts an event after the events that the track already holds at the same tick. Thus
  the second range is in force for each bend of the slide in after the first.
- Example: a grace note two semitones below a host that has a fall. The range becomes 4, and the
  slide in starts four semitones below the host.
- Nothing in `midi/LineTrackBuilder.java:206-237` excludes a host that has a slide.

**What rules out the other structure.** A fixed range for the whole track cannot play a glissando
wider than that range: `midi/SlideMidiHelper.java:89` clamps the bend.

This item does not change how a grace note with no glissando sounds.

### 9. Dead members

- `SlideMidiHelper.SUSTAIN_RATIO` (`midi/SlideMidiHelper.java:35`). `find_references` answers 0
  uses. `calculateSustainTicks` (`:96-98`) subtracts the slide ticks and does not read it. Deleted.
- `PlaybackController.applySettings` (`ui/playback/PlaybackController.java:328-333`).
  `find_references` answers 0 uses. Deleted.
- The eleven constants of item 6, and `ACCENTED_NOTE_VELOCITY` of item 7.

### 10. What stays

- **`PlaybackSettings`, `PlaybackTempo` and `PlaybackNoteDuration` stay in `midi` as they are.**
  Each is one concept with one type. The two enums are closed sets, and `PreferencesDialog` and
  `ScoreView` read them only as choices (`ui/dialog/PreferencesDialog.java:333-377`,
  `ui/component/ScoreView.java:390-392`). A label key on an enum of the domain is the pattern of
  `NoteValue.labelKey` (`dom/NoteValue.java:58`).
- **`VelocityMap` stays a type of its own.** It is computed one time for a song, in the order of
  the score and not in the order of play (`midi/VelocityMap.java:52-66`), so a repeat does not
  change the velocity of a note.
- **`PlayingNoteMarker` stays a record of two indexes.** It gets only the meta type of item 6.
- **The marker keeps the sequence-number meta type.** No sequence is written to a file: a text
  search for `MidiSystem.write` in all Java files answers 0 hits. So no reader of a file can take
  the marker for a sequence number.
- **No interface over the kinds of event, and no type for a channel or for more than one track.**
  Nothing varies there: a sequence has one track (`midi/MidiSequenceBuilder.java:93`) and one
  channel.
- **`PlayOrder` does not replace `RepeatSections`.** `RepeatSections` says where a section starts.
  `PlayOrder` says what sounds after what. `TempoMap` and `Ending` read the first and not the
  second.
