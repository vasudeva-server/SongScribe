# Design pass 27, step 3: types and placement of `midi`

**Guards retired: 3, one of them a `@Nullable`.** The bounds check of the glissando target and its
`@Nullable` return (item 1), and the clamp of the program number (item 4).

**Types introduced to carry an invariant that the code checks at run time: 1.** `MidiProgram`
(item 4). Items 5, 6 and 7 add `Velocity`, `Tick` and `Repeats`. Each of these stops a wrong call
and retires no guard.

Paths are relative to `src/main/java/songscribe/`. `find_references` is `ide_find_references` on
the named symbol, with the whole project as scope.

## Decisions

None. Each item below has one structure with no real downside.

## Confirmations

**Decision:** confirmed as written, except the items that carry their own line.

### 1. Defect: playback finds the glissando target by its own rule; use `Line.glissandoTargetAt`

**Structure.** `MidiSequenceBuilder.glissandoTarget` is deleted. `releaseOf` asks
`line.glissandoTargetAt(elementIndex)`, which `StaffElementRun` owns. A glissando that leads
nowhere is then the same thing for the score and for the sound.

**Evidence.**
- `midi/MidiSequenceBuilder.java:222-231` takes the next pitched note, also one of the same pitch.
- `dom/StaffElementRun.java`, `glissandoTargetAt`, gives no target for a note of the same pitch.
  `layout/SlideLayout.java:50` draws no glissando then.
- Thus a note with such a glissando shows none, but it sounds for its whole written length and not
  for its articulated length. A file cannot bring this state in, because the load removes such a
  glissando (*Settled promises*, "a glissando between two ordinary notes that sound the same
  pitch is removed").
- `find_references` on `glissandoTargetAt`: `layout/SlideLayout.java:50` and one test.

### 2. The end of a struck note is decided one time, in `releaseOf`

**Structure.** `Release` holds the tick at which the note releases, apart from the tick at which
its closing slide ends. `releaseOf` sets both. A glissando releases one tick before its slide ends,
and that rule, with its comment, moves there. `release` writes what `Release` says and does not
read `note.getSlide()`.

**Evidence.** `releaseOf` reads the kind of the slide (`midi/MidiSequenceBuilder.java:209-219`).
`release` reads it again, to shorten the note (`:242-246`). `Release` does not carry the answer.

### 3. The length of an element in performed ticks moves to `dom.Line`

**Structure.** `MidiSequenceBuilder.elementTicks(line, elementIndex)` moves to `Line`, as
`performedTicksAt(elementIndex)`. `Line` owns the two facts that it reads: its elements, and the
tuplet that covers an index.

**Evidence.** `midi/MidiSequenceBuilder.java:263-281` reads `Line.getElement`,
`Line.spanRegistry().findTupletAt`, `StaffElement.playedDuration` and `Tuplet.performedTicks`, and
nothing of the build.

**What rules out the other structure.** On `Tuplet`, the method has no answer for an element that
no tuplet covers.

### 4. The instrument is a `MidiProgram`

**Decision:** as written. The one conversion is a static factory of `MidiProgram` that reads
`PrefsKey.INSTRUMENT`. `getPlaybackSettings` and the two reads of `PreferencesDialog` use it.

**Structure.** `record MidiProgram(int number)` in `midi` refuses a number outside 0 to 127.
`PlaybackSettings.instrument`, `PlaybackTrack.selectInstrument`,
`MidiController.Instrument.program` and `MidiController.setPlaybackInstrument` take it. The
preference stays a number. One typed read of it converts it, and the instrument list of
`PreferencesDialog` uses the same conversion. A stored number outside the range reads as the
default of the key, which is what `Prefs.getChoice` does with a value that it does not know.
The `Math.clamp` of `setPlaybackInstrument` is deleted.

**Evidence.**
- `midi/PlaybackSettings.java:33` is an `int`. `ui/component/ScoreView.java:389` passes the stored
  number with no check.
- `ui/playback/MidiController.java`, `setPlaybackInstrument`, clamps it.
  `midi/PlaybackTrack.java:102-104` does not, so `ShortMessage` throws there and Play shows the
  playback error.

### 5. A velocity is a `Velocity`

**Decision:** as written, with the arithmetic of today: a dynamic rounds, an accent adds and then
stops at the maximum, and the strike after a grace note truncates, after the accent.
`SCALE_VELOCITY` of `PreferencesDialog` is a `Velocity`. The velocities that `MidiController` and
`PlayThread` send live stay numbers, because no call there can swap them.

**Structure.** `record Velocity(int value)` in `midi`, from 0 to 127. It owns the share of the
maximum that a dynamic gives, the boost of an accent with its limit, and the softer strike after a
grace note. `VelocityMap` gives a `Velocity`, and `PlaybackTrack.strike` takes one. The
`masterVelocity` parameter of `VelocityMap.build` is deleted. `getVelocity` takes an
`ElementLocation` in place of two indexes.

**Evidence.**
- `strike(int tick, int pitch, int velocity)` (`midi/PlaybackTrack.java:141`) accepts a pitch and
  a velocity in each other's place. Both are 0 to 127, so nothing fails, and a wrong note plays.
- The arithmetic of a velocity is in two types: `midi/VelocityMap.java:68-72` and
  `midi/MidiSequenceBuilder.java:185`.
- `find_references` on `VelocityMap.build`: one call, `midi/MidiSequenceBuilder.java:94`, with
  `MAX_VELOCITY`.
- `find_references` on `VelocityMap.getVelocity`: one call, `midi/MidiSequenceBuilder.java:177`,
  which takes the two indexes from an `ElementLocation`.

### 6. A position in a sequence is a `Tick`

**Structure.** `record Tick(int value)` in `midi`, with addition and subtraction of a length in
ticks. Each `tick` parameter of `PlaybackTrack` takes it, and the build holds its position in it.
A length stays an `int`, the unit that `dom` gives.

**Evidence.** `release(int tick, int pitch)` (`midi/PlaybackTrack.java:146`), `strike(tick, pitch,
…)` (`:141`) and `slide(int tick, int lengthTicks, …)` (`:154`) each accept their two numbers in
the wrong order. The callers are `midi/MidiSequenceBuilder.java:181`, `:188`, `:240`, `:249` and
`ui/dialog/PreferencesDialog.java`, `buildScaleSequence`.

**What rules out the other structure.** A type for the pitch also stops the swap, but the pitch is
an `int` in all of `dom`, and with items 5 and 6 no call can swap it.

### 7. The repeat mode is an enum

**Decision:** as written, with the constants `TAKEN` and `NOT_TAKEN`. `IGNORED` is not true: without
repeats, the first ending is skipped.

**Structure.** `PlayOrder.Repeats { PLAYED, IGNORED }`. `PlayOrder.from(song, start, repeats)`
replaces `withRepeats` and `withoutRepeats`. `PlaybackSettings` holds a `Repeats` in place of
`playWithRepeats`. The preference stays a boolean, and the typed read of item 9 converts it.

**Evidence.**
- `midi/PlaybackSettings.java:36` selects a mode with a boolean, against
  `.claude/rules/java.md`, *Boolean "type" parameters*.
- `midi/MidiSequenceBuilder.java:111-113` turns the boolean into one of two factories, and `:197`
  reads it again.

**What rules out the other structure.** An enum in `midi` makes `PlayOrder` in `dom` import `midi`.

### 8. A build has one entry point

**Structure.** `MidiSequenceBuilder.build(song, settings, start)` replaces `buildFullSequence` and
`buildFromNoteToEnd`. `ElementLocation.SONG_START` names the first element of a song.
`PlaybackController.buildSequence` is deleted.

**Evidence.** `midi/MidiSequenceBuilder.java:97-105`: the first calls the second with
`(0, 0)`. `find_references` on `PlaybackController.buildSequence`: one call,
`ui/playback/PlaybackController.java:495`.

### 9. `PlaybackController` keeps no copy of the playback preferences

**Decision:** as written, and `PlayThread` reads the `MidiProgram` when it is made, on the thread of its
creator, and not when it runs: `Prefs` keeps the preferences in a plain `HashMap`.

**Structure.** The four statics and their four setters are deleted. `getPlaybackSettings()` reads
the four preferences each time, and converts them as items 4 and 7 state.
`ScoreView.syncPlaybackPrefs` then only applies the volume and rebuilds a running playback. The
preview of an instrument sets nothing before it plays.

**Evidence.**
- `ui/playback/PlaybackController.java:93-96` copies four preferences. The start values differ from
  nothing that the user chose, and stand until `ScoreView.java:385-397` writes them.
- `ui/dialog/PreferencesDialog.java:601` must call `setInstrument` before `PlayThread`, because the
  copy is updated after the views.
- `find_references` on the setters: `ScoreView.java:389-393` and `PreferencesDialog.java:601`.

**What rules out the other structure.** One static `PlaybackSettings` in place of four stays a copy
that a reader can see before it is written.

### 10. A selection gives its start as an `ElementLocation`

**Structure.** `ElementSelection.startLocation()` gives the location of its first element, with
`Line.index()`. `PlaybackController` passes it to the build.

**Evidence.** `ui/playback/PlaybackController.java:498-501` computes it with
`song.getLines().indexOf(selection.line())`, which gives -1 for a line that is not of the song.
`ElementSelection` owns the line and the range.

### 11. `Ending` gives the elements that a second pass skips

**Structure.** The range from the first bracket to the right repeat that ends it becomes a method
of `Ending`. `PlayOrder` asks each ending for it.

**Evidence.** `dom/PlayOrder.java:151-155` builds the range from `Ending.firstBracket()` and
`Ending.getSplitIndex()`, two values of one `Ending`.

### 12. What stays in `MidiSequenceBuilder`

- `Release.slide` stays `@Nullable`: a note without a closing slide has none. The `release` of
  `playNote` stays null for a note that is tied to the next one: it releases nothing.
- `waitingGraceNote` and the result of `takeWaitingGraceNote` stay `@Nullable`: there is often no
  grace note. The check of the line in `takeWaitingGraceNote` stays, as step 2 decided (#877).
- The check of `line.getKey()` (`midi/MidiSequenceBuilder.java:132`) stays: a key is written only
  where a line states one. A null `note.getSlide()`, `findMidiDurationOverride()` and
  `findTupletAt` are honest lookups. The last one moves with item 3.

### 13. What stays in `PlaybackTrack` and `SlideShape`

- `slide` returns for a length of 0 (`midi/PlaybackTrack.java:155-157`). A caller can give it: a
  staccato note with a fall, in a septuplet of thirty-second notes, sounds 1 tick, so a grace note
  before it gets a slide of 0 ticks.
- The range of at least 1 semitone (`:160`) stays: a grace note with no glissando can sound the
  pitch of its host. The clamp of the bend value (`:226-227`) stays: a full bend up is one step past
  the largest value.
- `BEND_RANGE_UNSET`, `isBent` and `isSoftened` stay. They are the state of the channel.
- The range of the speed of `setTempo` stays a precondition. `TempoMap` must also hold a speed out
  of range, to report it, so no type of its own removes a check here.
- `SlideShape` keeps two `Ramp` components. Only its own factories call its constructor
  (`find_references` on `Ramp`).

### 14. What stays in `PlayOrder`, `VelocityMap`, `PlayingNoteMarker` and the preference enums

- `PlayOrder`: the result of `firstEndingAt` stays `@Nullable`, because most elements are in no
  ending. The checks of `sectionStart` (a right repeat can close no section) and of
  `effectiveElementCount` (the terminal is no step) stay. `Step.startsPassage` is a fact, not a mode.
- `VelocityMap`: the check of a dynamic on an element stays, and the limit of the accent moves to
  `Velocity` (item 5).
- `PlayingNoteMarker.from` stays `@Nullable`: a meta message can be other than a marker. The record
  stays two indexes, as step 2 decided.
- `PlaybackNoteDuration.labelKey` and `label()` stay `@Nullable`: two notches have no label.
