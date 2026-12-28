# Findings — Step 3, Unrepresentable states and placement — pass 26f10

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

**Guards retired: 6**, one `@Nullable` among them: item 1 (one), item 2 (one), item 3 (one), item 4 (one
guard and one `@Nullable`), item 10 (two: a null test and a catch).
**Types introduced to carry an invariant: 1**: item 10 (`SoundingNote`).

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 1. The test for a null sound bank is deleted

`MidiController.loadBundledSoundbank` tests `soundbank == null` (`ui/playback/MidiController.java:223-226`).
`MidiSystem.getSoundbank(File)` never returns null: `jet_brains_find_symbol` with `search_deps` on it shows
that it returns a provider's sound bank only when it is not null, and otherwise throws
`InvalidMidiDataException`, which `:231` catches. The `if` and its log line are deleted, and the method
returns the result of the call.

The test for a null *result of `loadBundledSoundbank`* (`:114`) stays: a damaged installation reaches it.

### 2. `closed` is deleted, and `closeMidi` is private

`closeMidi` returns when `closed` is set (`ui/playback/MidiController.java:263-268`). `ide_find_references`
gives one reference, the method reference that `openMidiAsync` registers with `Shutdown.registerJVMTask`
(`:204`), and `Shutdown` states that a JVM task runs at most once (`lifecycle/Shutdown.java`, the class
Javadoc and `CleanupTask.run`). The field and the test are deleted, and `closeMidi` becomes private. The
test `openDevices != null` (`:271`) stays, because MIDI may not have opened.

### 3. `MidiDevices.open` makes the `InstrumentState.Loaded`

`openMidi` opens the devices and then builds the state from them, and it has to close the devices itself
when the constructor of `Loaded` throws (`ui/playback/MidiController.java:123-131`, the test
`openedDevices != null`). `MidiDevices.open` already closes everything when it fails
(`ui/playback/MidiDevices.java:98-102`).

The structure: `MidiDevices` holds its `InstrumentState.Loaded` in a final field, built inside the `try` of
`open`, and gives it through `loaded()`. `loadedInstruments()` becomes a private step of `open`. The catch of
`openMidi` only reports, and the local `openedDevices`, its test and its `close()` call are deleted.

The other structure, the two steps as they are, is ruled out by the second path that closes the devices,
and by devices that exist for a moment with no instrument to play.

### 4. A synthesizer that refuses the sound bank is logged where it fails

`openSynthesizerWithSoundbank` keeps a `@Nullable`-typed `lastError` and tests it after the loop
(`ui/playback/MidiDevices.java:188`, `:212`, `:220-224`), with a suppression *for NullAway*. The list of
candidates always starts with `MidiSystem.getSynthesizer()` (`:185`), and each turn of the loop either
returns or sets `lastError`, so the test is never false.

The structure: the catch of the loop logs the failure of that synthesizer with its exception, and the
method throws `MidiUnavailableException` with a fixed message. `lastError`, the test and the suppression
are deleted.

### 5. The controllers are set on the playback channel only

`MidiDevices.sendToEveryChannel` builds a Control Change by hand for each of 16 channels
(`ui/playback/MidiDevices.java:175-179`). `ide_find_references` on `PlaybackChannel.NUMBER` shows every
other message of the application on that one channel (`PlaybackTrack.addShort`,
`MidiProgram.selectionMessages`, `NotePreview`, `PlaybackChannel.controlChange`), so nothing sounds on the
other 15.

The structure: `initChannels` and `setVolume` send `PlaybackChannel.controlChange(...)`.
`sendToEveryChannel` and `MIDI_CHANNEL_COUNT` are deleted, and `initChannels` is renamed `resetChannel`.

The other structure, the loop, is ruled out because it is a second builder of the message that
`PlaybackChannel` owns, for channels that no note uses.

### 6. A playback is prepared by one call that takes the volume

`initChannels` sets the volume to `DEFAULT_VOLUME` (`ui/playback/MidiDevices.java:121`), and each of its
two callers then sets the volume of the preference: `SequencePlayer.start`
(`ui/playback/SequencePlayer.java:121-122`) and `openMidi` (`ui/playback/MidiController.java:145`). In
`start` the order of the two calls matters, because the General MIDI System On resets the volume.

The structure: `MidiDevices.prepareForPlayback(PlaybackVolume volume)` resets the channel and then sets the
volume, and `SequencePlayer.start` calls it with the preference. The reset itself is private, called by
`prepareForPlayback` and by `open`. `DEFAULT_VOLUME` and the line that sends it are deleted. `openMidi`
still posts `applyVolumeFromPrefs` to the EDT, because `Prefs` is read on the EDT only and `open` runs on
`midi-init`. `replaceSequence` keeps its call of `applyVolumeFromPrefs`.

The other structure, two calls, is ruled out because no type holds their order, and the wrong order plays
at the synthesizer's own volume.

### 7. The volume as a controller value is on `PlaybackVolume`

**Decision:** `int PlaybackVolume.controllerValue()` returns
`(int) Math.round((double) percent / PERCENT_100.percent * ControlChange.MAX_VALUE)`. Add
`public static final int MAX_VALUE = 127` to `ControlChange`, and name it in the `@param value` of
`PlaybackChannel.controlChange` as `{@value ControlChange#MAX_VALUE}`. Delete `MidiDevices.MIDI_DATA_MAX`
and `PlaybackVolume.fraction()`. `Velocity.MAX` and `MidiProgram.MAX_NUMBER` stay.

`MidiDevices.setVolume` computes `Math.round(volume.fraction() * MIDI_DATA_MAX)`
(`ui/playback/MidiDevices.java:132`), a function of the volume alone, and `setVolume` sends
`controllerValue()`. With item 8, `fraction()` has no reader (`ide_find_references`: `MidiDevices.java:132`
and `NotePreview.java:43`).

One shared constant for the three ranges is ruled out: each range is named in the Javadoc of its own type
(`{@value #MAX}` in `Velocity`, `{@value #MAX_NUMBER}` in `MidiProgram`), which is the form of the
surrounding code.

### 8. The velocity of a preview is a `Velocity` of its own

`NotePreview` makes its velocity as `NOTE_VELOCITY * PlaybackVolume.PERCENT_75.fraction()`, an `int`
(`ui/playback/NotePreview.java:42-44`). The velocity of a note has nothing to do with a step of the volume
preference, and a change of that step's percentage would change the loudness of a preview.

The structure: `private static final Velocity PREVIEW_VELOCITY = new Velocity(75)`, the value that the
expression gives now. `NOTE_VELOCITY` and `PREVIEW_VOLUME_FRACTION` are deleted. `ScalePlayer` holds its
velocity in the same way (`ui/playback/ScalePlayer.java:50`).

The other structure, the product, is ruled out by that coupling.

### 9. `PlaybackChannel` builds the start and the end of a note

`PlaybackTrack.strike` and `release` (`midi/PlaybackTrack.java:111-118`, through `addShort` at `:222`) and
`NotePreview.play` and `stop` (`ui/playback/NotePreview.java:77`, `:100`) each build `NOTE_ON` and
`NOTE_OFF` on `PlaybackChannel.NUMBER`, with the release velocity 0 stated twice.

The structure: `PlaybackChannel.noteOn(int pitch, Velocity velocity)` and
`PlaybackChannel.noteOff(int pitch)`, beside `controlChange`. The four places call them. Both declare
`InvalidMidiDataException`, because the pitch is an `int` that no type bounds.

### 10. The sounding preview is one value: the devices and its note-off

`NotePreview` holds `@Nullable Integer soundingPitch`, and `stop` reads the devices again and tests them for
null (`ui/playback/NotePreview.java:48`, `:90-95`). A pitch is stored only after devices took the note
(`:65-83`), and `MidiController.devices` never returns to null (its one assignment is
`MidiController.java:141`), so that test cannot be true with a pitch. `stop` also catches
`InvalidMidiDataException` for a note-off of a pitch that the note-on accepted (`:99-103`).

The structure: `private record SoundingNote(MidiDevices devices, ShortMessage noteOff)`, held as
`@Nullable SoundingNote`. `play` builds both messages before it sends, inside its one `try`. `stop` sends
`noteOff` to `devices`, with no test of the devices and no catch. The test of `play` for no devices (`:65`)
and its catch stay: MIDI may not have opened, and the pitch is unproven.

The other structure, the pitch and a second read of the devices, is ruled out by the test and the catch
that nothing can reach.

### 11. A run of the sequencer holds the devices it plays on

`SequencePlayer.requireDevices` throws when there are no devices, and three methods call it
(`ui/playback/SequencePlayer.java:113`, `:145`, `:199`). In `replaceSequence` and `endCurrentRun` a use
already holds the sequencer, so `start` has had the devices.

The structure: `Run` holds the `MidiDevices` beside its `Use`. `replaceSequence` and `endCurrentRun` take
them from the run. `requireDevices` has one caller, `start`, where it stays as the check of its
precondition.

The other structure, the three calls, is ruled out by two throwing paths that no caller can reach.

### 12. The choice of a playable instrument is on `InstrumentState`

`MidiController.programFor` is a function of the `InstrumentState`, the chosen program and the constant
default of the preference (`ui/playback/MidiController.java:171-177`), and `Loaded.has` (`:96-98`) exists
for it alone (`ide_find_references`: one use, `:172`).

The structure: `InstrumentState` declares `default MidiProgram programFor(MidiProgram chosen)`, which
returns `chosen`; `Loaded` overrides it to return the default of the preference when its instruments do
not include `chosen`. `has` and the static `MidiController.programFor` are deleted.
`chosenProgram`, `PlaybackController.CHOSEN_SETTINGS` (`ui/playback/PlaybackController.java:114`) call it on
`instruments().get()`. `PreferencesDialog.InstrumentsTab.showLoaded` (`ui/dialog/PreferencesDialog.java:562`)
takes the `Loaded` and calls it on that. The rule in `guides/subsystems/playback.md` names the new method.

The other structure, the static method, is ruled out because the rule about the loaded instruments then
sits outside the type that holds them, which has to expose `has` for it.

### 13. The text of a marked or unmarked notch is stated once

**Decision:** `interface KeyedLabelStep extends SliderStep` in `prefs`, with `@Nullable String labelKey()`
(null for an unmarked notch) and `@Override default @Nullable String label()`, which returns null for a null
key and otherwise `Strings.get(labelKey())`. `PlaybackVolume` and `PlaybackNoteDuration` each declare
`implements PercentStep, KeyedLabelStep`, with a `labelKey()` accessor and no `label()`. `PlaybackTempo` is
a `PercentStep` only.

`PlaybackVolume.label` (`ui/playback/PlaybackVolume.java:64-66`) and `PlaybackNoteDuration.label`
(`midi/PlaybackNoteDuration.java:59-61`) have the same body, `labelKey == null ? null : Strings.get(labelKey)`,
and `ide_search_text` for it in the project gives these two.

Where the text of a label comes from has nothing to do with a percentage, so `KeyedLabelStep` is not a
`PercentStep`. The label of a `PlaybackTempo` is its percentage. The `@Nullable` of the key and of `label()`
stays: two notches are unmarked.

A static method that takes a nullable key is the other structure. It is ruled out because an interface with
a default method is the form that `PercentStep` has for `storedValue()` (`prefs/PercentStep.java`).

### 14. A MIDI message that cannot be built is a defect, and it throws

**Decision:** the catches of `resetChannel` and `setVolume` throw `IllegalStateException` with the cause.
`MidiProgram.selectionMessages()` catches `InvalidMidiDataException`, throws `IllegalStateException` with
the cause, and no longer declares the checked exception, so `MidiDevices.selectProgram` has no `try`.
`MidiDevices` has no logger use for these three. `PlaybackChannel.controlChange` keeps its checked
exception.

`MidiDevices` catches `InvalidMidiDataException` three times, logs a warning and goes on
(`ui/playback/MidiDevices.java:126-128`, `:136-138`, `:146-148`). Each message comes from constants, a
`PlaybackVolume` or a `MidiProgram`, so no input reaches a catch.

For the program selection, the type that proves the messages valid is `MidiProgram`: its constructor
validates the number, and `GENERAL_MIDI_BANK` is a constant (`midi/MidiProgram.java`). The two callers of
`selectionMessages()` (`ide_find_references`: `PlaybackTrack.java:73`, `MidiDevices.java:143`) lose nothing:
the constructor of `PlaybackTrack` still declares the exception for `addExpression`. An
`IllegalStateException` from the reset inside `open` reaches the `catch (Exception)` of `openMidi`
(`ui/playback/MidiController.java:126`), which logs it with its stack and reports the failed open.

Two other structures are ruled out. The warning lets a wrong constant play with the wrong sound and only a
log line to show it. A `PlaybackChannel` that throws an unchecked exception for every caller would send a
bad value of `PlaybackTrack` past the catch with which playback shows its error alert
(`ui/playback/PlaybackController.java:262-269`).

### 15. What stays: a controller value is an `int`

**Decision:** the value of `PlaybackChannel.controlChange` stays an `int`.

`PlaybackChannel.controlChange(ControlChange controller, int value)` has an enum and one `int`, so a call
cannot transpose them, and the constructor of `ShortMessage` rejects a value out of range. A validated
value type would let `controlChange` drop its checked exception. It is ruled out because
`PlaybackTrack.setBendRange` and `addExpression` compute their values from a `SlideShape`
(`midi/PlaybackTrack.java`), so a value out of range would become an unchecked exception from the
constructor of the type and pass the alert catch at `ui/playback/PlaybackController.java:262-269`.

### 16. What stays: the guards and `@Nullable`s of the open devices

- `MidiController.devices` and its accessor are `@Nullable`: MIDI may still be opening, or may not open.
  The tests in `applyVolumeFromPrefs` (`:258`), reached by the observer of the preference, and in
  `NotePreview.play` follow from that.
- The three `@Nullable` parameters of `MidiDevices.closeDevices` (`ui/playback/MidiDevices.java:243-259`)
  and the three tests: `open` closes what it opened before it failed.
- `synth.getDefaultSoundbank()` is tested for null (`:197`), and the catches around the unload, the close
  and the look-up of a device (`:200`, `:216`, `:237`): a synthesizer of the system can have no default
  bank and can fail at each.
- `loadBundledSoundbank` returns `@Nullable` and catches its two failures, and `openMidi` catches
  `Exception`: a damaged installation or an unusable audio system reaches them.

### 17. What stays: the check in the constructor of `InstrumentState.Loaded`

An empty list comes from a sound file with no instrument in the General MIDI bank, which is file input. No
closed type holds a non-empty list here. That no two instruments have one program is a fact of the bundled
sound file (nine instruments in bank 0, nine programs, read with `MidiSystem.getSoundbank`), and no code
checks it.
