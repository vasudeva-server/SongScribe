# Check Findings

**Status:** Fixed

**Scope:** `/check` with no arguments: the commits of branch `design-pass-27` since it forked from
`develop` (`develop...HEAD`, HEAD `dd35c7429`). The working tree was clean.

**Diagnosis agent:** a16b86687bd442bee

**Confirming agent:** af6718c007c62f88d

Production paths are relative to `src/main/java/songscribe/`, and test paths to
`src/test/java/songscribe/`. The fixes are in the order to make them. A fix that uses the result of
another one says so. Compile and run tests only in the final check. Before a change to a test, read
`guides/conventions/testing-common.md` and `guides/conventions/testing-unit.md`. Before a change to a
Javadoc, read `.claude/rules/contracts.md`.

## ✅ Fix 5: Read "play inserted notes" when a note is inserted

**Agent:** sonnet, medium

**Place:** `ui/edit/EditModeManager.java`, the field `playInsertedNote`, its setter
`setPlayInsertedNote`, and `renewPreviewElement`.

**Wrong:** the field starts as `true`, and only a change of a playback preference updates it. After a
restart, a user who turned the preference off hears each inserted note.

**Change:**

- In `renewPreviewElement`, read `Prefs.getBoolean(PrefsKey.PLAY_INSERTED_NOTE)`, as
  `LineSelectionHandler.playNoteIfPitched` does with its own preference.
- Delete the field and the setter, and the call of the setter in `ScoreView.syncPlaybackPrefs`.
- Remove `PrefsKey.PLAY_INSERTED_NOTE` from `ScoreActions.PLAYBACK_SYNC_PREFS_KEYS`.

**Tests:** no automated test. Add one manual check to
`src/test/manual/songscribe/ui/dialog/Preferences.md`, under *Play tab*: with "play inserted notes"
off, an inserted note is silent after a restart of the application. Give it a number that the file has
never used.

**Guides:** `guides/conventions/prefs.md`, `guides/conventions/testing-manual.md`.

**Result:** Before, the app kept its own copy of "play inserted notes". The copy started as on and
changed only when a playback preference changed, so after a restart a user who had turned the
preference off still heard each inserted note. Now the app reads the preference each time a note is
inserted, and the copy is gone. With the preference off, an inserted note is silent, including right
after a restart. Manual check 16 under *Play tab* in `Preferences.md` covers this. No automated test
was added, and nothing was compiled or run.

## ✅ Fix 11: Make the class that sounds one short note say what it is

**Agent:** opus, medium

**Place:** `ui/playback/PlayThread.java`; `ui/component/score/PitchShifter.java`, `shiftPitch` and
`scheduleAnchorNoteOff`; `ui/component/score/NoteDragHandler.java`, `handleRelease`.

**Wrong:** the class is not a thread; it uses one. Its true/false argument exists only because two
callers start the note with `sendNoteOn` and then create a second object that only silences it. The
normal form does both. MIDI errors are dropped with no log entry.

**Change:**

- Rename the class `NotePreview`. Rename with the IDE tool, and restore the old name in
  `plans/design-pass-27/findings-2.md` and `findings-3.md`, which record history.
- Delete the argument `playNoteOn` and the constructor that takes it. Do not replace it with an enum.
- `shiftPitch` and `handleRelease` create and start one `NotePreview` with the pitch of the anchor
  note, after the commit of the move, when the preference `PLAY_SELECTED_NOTE` is on. Keep in
  `shiftPitch` the reason that the note sounds only after the commit.
- Delete `PitchShifter.scheduleAnchorNoteOff`, `join` and `isAlive`.
- Make the methods that start and stop the note private, and delete the overload of `sendNoteOn`
  that nothing then calls.
- Log an `InvalidMidiDataException` as a warning, as `MidiController` does.
- The class Javadoc says: "Sounds one note of the chosen instrument for a moment, apart from any
  playback. Make it on the EDT, because it reads the chosen instrument."

**Tests:** none.

**Guides:** `guides/conventions/logging.md`.

**Result:** Before, the class that sounds one short note was named as if it were a thread. After a
note was moved by an arrow key or by a drag, the app started the sound itself, then made a second
object that only stopped it. Now the class is `NotePreview`, and one object starts the note and stops
it 0.7 seconds later, in all six places that play such a note. The user hears the same note as before.
The start of the note after a move now happens in the background, as it already did in the other
places. If the note cannot be sent because its MIDI data is not valid, the log now holds a warning,
where before nothing showed it.

Two things go further than the section says. The class no longer offers its background work as a
public method (`run`), because a caller could use that to block the app for the length of the note.
Two comments in the test support classes `UnitTest` and `UncaughtExceptionTestHelper` named the old
class, and now name the new one. The rename did not change the two history files, so there was nothing
to restore. Nothing was compiled or run.

## ✅ Fix 19: Move the loudness of a selected note into the class that sounds it

**Agent:** sonnet, low

**Place:** `ui/playback/PlaybackController.java`, the constants `NOTE_VELOCITY`,
`SELECTED_NOTE_VOLUME_FRACTION` and `SELECTED_NOTE_VELOCITY`.

**Wrong:** two of them are public, and the only reader is `NotePreview`, the class that Fix 11 renamed
from `PlayThread`.

**Change:** move the three constants, and the comment on the share, to `NotePreview`, and make them
private.

**Tests:** none.

**Result:** Before, the playback controller held the loudness of a selected note, and offered two of
its three numbers to the whole app, although only the class that sounds one short note used them. Now
the three numbers and their comment are private to that class, `NotePreview`. A selected note sounds
as loud as before. Nothing was compiled or run.

## ✅ Fix 1: State the facts of the sound channel once, and keep one normal loudness

**Agent:** opus, medium

This fix joins findings 1 and 6.

**Place:** `midi/PlaybackTrack.java`; `midi/MidiProgram.java`; `midi/SlideShape.java`;
`midi/MidiSequenceBuilder.java`, `buildFrom`; `ui/playback/MidiController.java`, its enum
`ControlChange`, `initChannel` and `setPlaybackInstrument`; `ui/playback/NotePreview.java`, which
Fix 11 renamed from `PlayThread`; `ui/dialog/PreferencesDialog.java`, `buildScaleSequence`.

**Wrong:** "expression" is a MIDI loudness control, 0 to 127, for a whole channel. `MidiController`
sets it to 110 before Play. `PlaybackTrack` sets it to 127 after a slide, so every note after the
first fall or grace-note slide is louder than the notes before it. The controller numbers and the
selection of the bank are also written in three places.

**The rule:** the normal expression is 110. The change of loudness of a fall or a slide never affects
the notes after it.

**Change:**

- Move the enum `ControlChange` from `MidiController` to `midi`, and make it public. Add the four
  numbers that `PlaybackTrack` declares: the two bytes of the parameter number (101 and 100) and the
  two bytes of the data entry (6 and 38). `PlaybackTrack`, `NotePreview` and `MidiController` use it, and
  the helper `PlaybackTrack.addControlChange` takes it in place of an integer.
- Add a type `PlaybackChannel` in `midi` that holds the number of the one channel (0) and the normal
  expression (110). Every use of these two values reads them there.
- `MidiProgram` holds the number of the General MIDI bank, and gives the messages that select the
  program, in order: the two bytes of the bank, then the program change. Delete
  `MidiController.GENERAL_MIDI_BANK` and use the constant of `MidiProgram`.
- The constructor of `PlaybackTrack` takes a `MidiProgram`. At `Tick.START` it writes the messages of
  the program and the normal expression. Delete `selectMelodicBank` and `selectInstrument`.
- In a slide, the value of the controller is the share that `SlideShape` gives, times the normal
  expression. `restoreAfterSlide` goes back to the normal expression.
- `NotePreview` and `MidiController.setPlaybackInstrument` send the messages of the `MidiProgram`.
- `NotePreview` also sends the normal expression before the note, because the Java sequencer sets the
  controller to 127 each time it stops. State that reason in a comment there.

**Contracts:**

- `PlaybackTrack.end`: "@effects the channel is left with no pitch bend and at its normal expression,
  so a sequence that loops starts each pass in the same state".
- `PlaybackTrack.slide`: replace "the full loudness" with "the normal expression".

**Tests:**

- `midi/MidiSlideTest`: delete its constant `FULL_EXPRESSION` and use the normal expression of
  `PlaybackChannel`. The case of a sequence that ends in a slide also shows that the first expression
  value of the sequence equals the last one. Add a case: the note after a fall strikes at the normal
  expression. Add a case: the slide from a grace note ends at the normal expression.
- `midi/MidiSequences`: use `ControlChange` in place of its constants for the data entry and the
  expression. Keep its other MIDI numbers and its tempo formula, because a test that shares them with
  production cannot find a wrong one.
- `midi/PlaybackTrackTest`: give the constructor a program, and find the tempo event by its type,
  because it is no longer the first event.

**Result:** Before, a song started at one loudness, and every note after the first fall, or after the
first note that slides in from a grace note, played louder at the same dynamic. A looped song also
started its second pass louder. Now every note has the lower, normal loudness. A fall still fades, and
a note still slides in softly from a grace note, but the notes after them are not affected. Because
each sequence now states its loudness at its start, three other sounds change from the louder level to
the normal one: a song that continues after a playback preference changed, the scale in Preferences,
and the short note that sounds when a note is selected or moved, each after an earlier playback
stopped. The scale also always selects the standard instrument bank now, as a song does.

The controller numbers, the channel, the normal loudness and the messages that select an instrument
are each written in one place. Beyond the section: `SlideShape.FULL_EXPRESSION` is now
`NORMAL_EXPRESSION_SHARE`, because it is a share of the normal loudness and not the full one, and
`MidiPlaybackSpeedTest` uses the piano that the test helper `MidiSequences` declares, in place of its
own copy. Two new tests check the note after a fall and the slide from a grace note. The IDE
inspections show no errors. Nothing was compiled or run.

## ✅ Fix 3: Convert the stored instrument where the loaded instruments are known

**Agent:** opus, medium

This fix joins findings 3 and 8.

**Place:** `midi/MidiProgram.java`, `chosen`; `ui/playback/MidiController.java` and its record
`InstrumentState.Loaded`; `ui/dialog/PreferencesDialog.java`, `showLoaded`, `programToIndex` and
`ScaleAction.play`; `ui/playback/PlaybackController.java`, `chosenSettings` and
`reloadSequenceDuringPlayback`; `ui/playback/NotePreview.java` and its callers.

**Wrong:** `MidiProgram.chosen` accepts each stored number from 0 to 127, but the sound file holds
only nine instruments. For a user with another number stored, `programToIndex` throws, and the
Instruments tab of Preferences does not work.

**Change:**

- Add to `Loaded` a method `programFor(int storedNumber, MidiProgram defaultProgram)`. It gives the
  program of the loaded instrument with that number, or `defaultProgram` when none has it.
- Add to `MidiController` a method `programFor(int storedNumber)`, which applies this to the current
  state with the default of `PrefsKey.INSTRUMENT`. Before the instruments are loaded, or when MIDI is
  not available, a number from 0 to `MidiProgram.MAX_NUMBER` gives itself, and any other gives the
  default.
- Add to `MidiController` a method `chosenProgram()`, which applies `programFor` to the stored
  preference. `PlaybackController`, the scale and the callers of `NotePreview` use it.
- `NotePreview` takes its `MidiProgram` in its constructor and reads no preference. Remove from its
  Javadoc the sentence about the EDT.
- In `showLoaded`, the binding uses the number that it receives, through `MidiController.programFor`,
  and finds the row of the result. Delete `programToIndex` and its Javadoc. Do not fall back to the
  first row.
- Delete `MidiProgram.chosen` and the imports of `prefs` there. `MidiProgram` keeps its check of the
  range.

**Contracts:**

- `Loaded.programFor`: "@return the program of a loaded instrument: {@code defaultProgram} when no
  loaded instrument has {@code storedNumber}, as when a preference was stored with another sound file
  or is damaged. {@code defaultProgram} must be loaded."
- `MidiController.programFor` and `chosenProgram`: "Call it on the EDT."

**Tests:** a new unit test for `Loaded.programFor`, in
`ui/playback/InstrumentStateTest.java`. Each number of a loaded instrument gives itself. A number in
range that is not loaded, -1, and `MidiProgram.MAX_NUMBER + 1` each give the default.

**Guides:** `guides/conventions/prefs.md`, `guides/conventions/bindings.md`,
`guides/conventions/dialogs.md`.

**Result:** Before, the app accepted any stored instrument number from 0 to 127, although the sound
file holds only nine instruments. For a user with another number stored, the Instruments tab of
Preferences failed with an error. Now the app compares the stored number with the instruments that are
loaded. When none has that number, the tab selects the default instrument, the piano, and playback,
the scale and the short note that sounds on a click or an edit all use the piano too. The stored
number stays as it is until the user selects another instrument. Until the instruments are loaded, or
when sound is not available, any number from 0 to 127 is still accepted.

The new unit test `InstrumentStateTest` states that a loaded number gives its own instrument, and that
a number that is not loaded, -1 and 128 each give the default. One thing goes further than the section
says: the range check of `MidiProgram` is now public, because `MidiController` needs it and a copy
would repeat the rule. The guides needed no change. The IDE shows no errors in the changed files, but
nothing was compiled or run.

## ✅ Fix 29: Stop the playback e2e test from racing the end of the song

**Agent:** sonnet, low

**Place:** `e2e/PlaybackTest.java`, `testATempoChosenInThePreferencesAppliesToTheSongThatPlays` and the
`@AfterEach` method.

**Wrong:** the song lasts 7.5 seconds. When the machine or the slow mode of the suite needs longer for
the steps in Preferences, the song ends first, and the test fails although the app is right.

**Change:** set `PrefsKey.LOOP_PLAYBACK` to true on the event thread before the click on Play. Reset
that preference in the `@AfterEach` method, and rename the method to match.

**Guides:** `guides/conventions/testing-e2e.md`.

**Result:** Before, the test played the 7.5-second song once, so a slow run of the steps in Preferences
could outlast the song and fail the test although the app was right. Now the test turns on looped
playback before it clicks Play, so the song does not end while the test works. After each test method,
the cleanup method, renamed to `stopAndRestoreThePreferences`, resets the loop preference and the
tempo preference. The app is unchanged. The e2e method was not run.

## ✅ Fix 2: Give the sequencer one owner

**Agent:** opus, medium

This fix joins findings 2 and 7.

**Place:** `ui/playback/MidiController.java`, the public fields `sequencer` and `midiReceiver`;
`ui/playback/PlaybackController.java`; `ui/dialog/PreferencesDialog.java`, the inner class
`ScaleAction`; `e2e/PlaybackDriver.java`.

**Wrong:** the score and the instrument scale of Preferences each drive the one sequencer, and each
keeps its own flag. After the scale is started, Play on the score can repeat without end while the
app shows "stopped". A close of Preferences can silence the score while the button shows Stop. A
listener of the scale can stay on the sequencer for the rest of the process.

**Change:**

- Add a type `SequencePlayer` in `ui.playback`. No other class loads, starts, stops or listens to the
  sequencer. `MidiController` still opens and closes it.
- Each use of the player gives a callback object. The player knows which use holds the sequencer. It
  offers: start a sequence for a use, one time or repeating; stop, which does nothing when another use
  holds the sequencer; and put a new sequence in place of the one that plays, at the same position.
- A start for one use first stops the use that holds the sequencer, tells it that it ended, and waits
  for the asynchronous stop. Move `awaitSequencerStopped` and its reason here from
  `PlaybackController`.
- The callback receives the meta messages of its own sequence and one report that its use ended:
  because the sequence ended, or because another use started. The player adds one listener to the
  sequencer, passes each event to the EDT, and drops an event of a start that is over.
- `PlaybackController` is one use. It keeps the state of the buttons, the selection and the
  highlight. On the report of the end, it does what `stop()` does now. Play on the score ends the scale.
- `ScaleAction` is the other use. It starts its sequence repeating. Delete its listener and its flag:
  whether the scale plays is what the player answers for its use, and the color of the button follows
  the start and the report of the end. The button stops the scale when the scale plays, and otherwise
  starts it.
- In `reloadSequenceDuringPlayback`, keep the reason that `reinitChannels` is not called.
- Make the two fields of `MidiController` visible only in their package. Keep
  `MidiController.isPlaying`, because three mouse handlers ask it whether anything sounds.
- Do not give the scale to `PlaybackController`, which is about the score.

**Contracts:** the Javadoc of `SequencePlayer` states its purpose, that it is used on the EDT only, and
these facts: one use at a time holds the sequencer; a start ends the use that holds it; each use that
started gets exactly one report of its end, also when it stops itself.

**Tests:**

- Add a public test helper in the test package `songscribe.ui.playback` that reads the sequence of
  the sequencer and whether it runs. `PlaybackDriver` uses it in place of the field. Widen no
  production member.
- Add an e2e test to `e2e/PlaybackTest.java`: start the scale in Preferences, click Play on the score,
  and close Preferences. The score still plays, and the scale does not hold the sequencer. Set
  `PrefsKey.LOOP_PLAYBACK` first, so that the song cannot end; the `@AfterEach` method resets it since
  Fix 29. Do not run it: only the main session runs e2e tests.

**Guides:** `guides/conventions/singletons.md`, `guides/conventions/lifecycle.md`,
`guides/conventions/dialogs.md`, `guides/conventions/testing-e2e.md`.

**Result:** Before, the score and the instrument scale of Preferences each drove the one sequencer
directly, and neither knew when the other took it. Now both go through a new class, `SequencePlayer`,
which knows which of them holds the sequencer. Play on the score ends the scale, and the scale button
goes back to its normal color. A start of the scale ends the score, and the Play button shows Play. A
close of Preferences stops the scale only when the scale is what plays. No listener stays behind.

Five points are different from the section, or go further than it:

- The player adds a new listener for each start and removes it at the end, so one listener at a time is
  on the sequencer. With one permanent listener, a late event of the old sequence could count as an
  event of the new one, and end it.
- The player itself resets the channels and applies the volume at each start, because both must wait
  until the earlier playback has stopped. The scale did not reset the channels before, so it now always
  starts from the same sound settings as the score. `applyVolumeFromPrefs` moved from
  `PlaybackController` to `MidiController` for this, and the text of Fix 4 names the new place.
- The sequencer repeats the scale itself. Before, the app started it again after each pass.
- `setState`, `getActiveSelection` and `setActiveSelection` of `PlaybackController` are deleted. Nothing
  called them, and the two setters could make the state of the buttons disagree with the player.
- A failure to start the score is now also written to the log. Before, only the alert showed it.

The new e2e method is `PlaybackTest.testPlayTakesTheSequencerFromTheScaleOfThePreferences`. It moves
Preferences below the Play button first, because the dialog can cover the button. It was not run.

## ✅ Fix 4: Rebuild a playback only for the preferences that it is built from

**Agent:** opus, medium

This fix joins findings 4 and 9.

**Place:** `ui/edit/ScoreActions.java`, `PLAYBACK_SYNC_PREFS_KEYS` and `syncPlaybackPrefs`;
`ui/component/ScoreView.java`, `syncPlaybackPrefs`; `ui/component/ScoreViewController.java`,
`prefsDidChange`; `ui/playback/PlaybackController.java`, `chosenSettings` and
`applyPrefsDuringPlayback`; `ui/playback/MidiController.java`, `applyVolumeFromPrefs`, which Fix 2
moved there; `ui/dialog/PreferencesDialog.java`, the last statement of `PlayTab.initContents`.

**Wrong:** a change of the volume during playback stops and rebuilds the playback, although the volume
is not in it. Each step of the slider silences the sounding notes until the next note. The list of
preferences that a playback is built from is also in two classes.

**Change:**

- `PlaybackController` holds the set of the preferences that `chosenSettings` reads, beside that
  method: instrument, tempo, note duration and repeats.
- It listens for `PrefsDidChangeNotification` itself, through a listener that `initialize` registers
  for the life of the process. For a key of the set, it rebuilds a running playback. For
  `PrefsKey.PLAYBACK_VOLUME`, it applies the volume and does nothing else. `PrefsKey.ALL` does both.
- Delete `PLAYBACK_SYNC_PREFS_KEYS` and `syncPlaybackPrefs` from `ScoreActions`, `ScoreView` and
  `ScoreViewController`. The rest of `ScoreViewController.prefsDidChange` stays.
- Delete the statement in `PlayTab.initContents` that applies the volume, and its comment.
- Make `applyPrefsDuringPlayback` private.

**Tests:** no new automated test. Add one manual check to
`src/test/manual/songscribe/ui/dialog/Preferences.md`, under *Play tab*: a move of the volume slider
while the song plays changes the loudness and makes no gap in the sounding note. Give it a number that
the file has never used.

**Guides:** `guides/conventions/prefs.md`, `guides/subsystems/messages.md`,
`guides/conventions/messages.md`, `guides/conventions/lifecycle.md`,
`guides/conventions/testing-manual.md`.

**Result:** Before, a move of the volume slider while the song played stopped the playback, built it
again and started it, so the sounding note fell silent. Now the volume only changes the loudness, and
the note should sound on. A change of the instrument, the tempo, the note duration or the repeats
still builds the playback again. `PlaybackController` listens for the change itself, and its set
`CHOSEN_SETTINGS_KEYS` is the only list of the preferences that a playback is built from. The manual
check is number 17 in `Preferences.md`. No one has listened to the result yet.

Two points go further than the section:

- `ScoreView.showDocument` also called `syncPlaybackPrefs`, each time a song opened. That call set the
  volume for the single notes that the app sounds before the first playback. With only the call
  deleted, those notes would ignore the chosen volume after a start of the app.
  `MidiController.openMidi` now applies the volume when the sound is ready. A song that opens needs
  nothing else, because playback stops before a song opens, and each start applies the volume.
- `MidiController.setPlaybackVolume` had one caller left, so it is now a part of
  `applyVolumeFromPrefs`, which is visible only in its package.

## ✅ Fix 32: Add the missing limit to the marker test

**Agent:** sonnet, low

**Place:** `midi/PlayingNoteMarkerTest.java`, the list `INDEXES`.

**Wrong:** the Javadoc says that the values are on both sides of each sign bit. An index uses two bytes,
and no value is on either side of the sign bit of the second byte.

**Change:** add `Short.MAX_VALUE` and `Short.MAX_VALUE + 1` to the list, in order.

**Result:** The test writes a pair of numbers (the line and the element that playback reaches) into a
sound message, reads it back, and compares. It tried no value at the point where a two-byte number
turns negative if it is read as signed, which is between 32767 and 32768. It now tries both values,
in order, for the line and for the element. A read that treats either number as signed is now tested
at exactly that limit. The code of the app did not change.

## ✅ Fix 10: Use one type for the place of an element

**Agent:** sonnet, medium

**Place:** `midi/PlayingNoteMarker.java`; `midi/PlaybackTrack.java`, `mark`;
`midi/MidiSequenceBuilder.java`, `play`; `ui/playback/PlaybackController.java`, the code that reads a
marker, and `updatePlayingNote`.

**Wrong:** the marker is a record of a line index and an element index, which `dom.ElementLocation`
already is. The builder and the controller take the one apart to make the other. The name says "playing
note", but a marker is also written for a rest and a bar line.

**Change:**

- Rename the class `ReachedElementMarker`, and its test. Rename with the IDE tool, and restore the old
  name in `plans/design-pass-27/findings-2.md` and `findings-3.md`, which record history.
- Make it a final class with no instance and two static functions: one gives the message for an
  `ElementLocation`, and one gives the `ElementLocation` of a message, or null.
- `PlaybackTrack.mark` and `updatePlayingNote` take an `ElementLocation`.

**Contracts:** keep the invariant that a location reads back as it was written, for each index from 0
to `MAX_INDEX`; the precondition on the two indexes moves to the function that writes. Keep the clause
that null means that the message carries no marker. In `MidiSequenceBuilder.build`, the invariant
about markers links the new name.

**Tests:** `ReachedElementMarkerTest` keeps its case and its values, with locations in place of
markers. In `MidiSequences`, `MidiRepeatTest`, `PlaybackDriver` and `PlaybackTest`, a marker that was
read is an `ElementLocation`.

**Result:** The playback sequence carries a note of each element that it reaches, so that the score can
highlight it. That note was its own type, with a line number and an element number, although the model
already has a type for the place of an element. The code now uses that one type from end to end: the
sequence builder writes a place, and the score and the tests read a place back. The class that turns a
place into sequence data and back is now `ReachedElementMarker`, because it covers rests and bar lines
as well as notes, and it has no instances. Playback acts as before. The old name did not have to be
restored in the two findings files, because the rename did not change them. One thing goes past what
the section states: the e2e helper `PlaybackDriver.firstMarker` is now `firstReachedElement`, because
it gives a place and not a marker. Nothing was compiled or run; the IDE inspections show no errors in
the changed files.

## ✅ Fix 30: Read a sequence in one test helper

**Agent:** sonnet, medium

**Place:** `e2e/PlaybackDriver.java`, `firstMarker`, `firstTempo`, `programNumber` and their private
helpers; `midi/MidiSequences.java`.

**Wrong:** both go through the events of a sequence and pick out the markers and the tempo.

**Change:** make `MidiSequences` and the readers that the driver needs public. Add to it the readers
for the first tempo, as microseconds, and for the program number. The driver gets the sequence from the
test helper that Fix 2 added in `songscribe.ui.playback`, and reads it only through `MidiSequences`.
Delete the readers of the driver. `PlaybackTest` compares the tempo as a number.

**Guides:** `guides/conventions/testing-e2e.md`.

**Result:** The unit tests and the end-to-end tests each had their own code to pick data out of a
playback sequence, so a change to what the sequence holds needed two corrections. Now only the unit-test
helper `MidiSequences` reads a sequence, and it also gives the first tempo and the instrument number.
The end-to-end tests read the first tempo as the number of microseconds of a quarter note, in place of
raw bytes, so a failed tempo comparison shows two readable numbers. The app does not change. One thing
differs from a literal reading of the section: the driver keeps its three methods for the first element,
the tempo and the instrument, but each is now one call of `MidiSequences`, so that the tests do not each
have to fetch the sequence. Nothing was compiled or run. The IDE inspections show no errors in the
changed files.

## ✅ Fix 12: Keep the slide of a grace note inside its line

**Agent:** opus, medium

**Place:** `midi/MidiSequenceBuilder.java`, the record `WaitingGraceNote`, `play`, `strike` and
`takeWaitingGraceNote`.

**Wrong:** playback remembers each grace note until the next note strikes, which then slides in from
it. A grace note with no glissando can be the last element of a line. With repeats on, the first note of
the next line then slides in from it. With repeats off, it does not.

**The rule:** a slide never crosses a line, and the repeat setting never decides whether a note slides.

**Change:**

- In `play`, forget the waiting grace note when the step is the first element of its line, and when
  `PlayOrder.Step.startsPassage` is true.
- Delete the `switch` on the repeat setting, the comment that calls the case undecided, and the line
  index of `WaitingGraceNote`. When only the pitch is left, hold the pitch and delete the record.
- Do not change how a grace note with no glissando sounds inside its line. GitHub issue #877 holds that
  question. Do not comment on the issue.

**Contract:** add to `MidiSequenceBuilder.build`, in the paragraph on grace notes: "No slide from a
grace note crosses the end of a line, or a place where playback does not go to the next element of the
score."

**Record:** in `plans/design-pass-27/record.md`, add this promise under *Domain promises decided*, in
the form of the entries there. In *Findings claimed*, correct the statement that `play` keeps every
grace note waiting for the next strike.

**Tests:** in `midi/MidiSlideTest`:

- A grace note with no glissando that ends its line, and a note on the next line: the sequence holds no
  pitch bend, with repeats taken and with repeats not taken.
- A repeated section that ends in a grace note with no glissando, with repeats taken: the sequence
  holds no pitch bend.

**Result:** Playback remembers a grace note, and the next note that sounds slides in from its pitch and
plays softer. Before, with repeats on, that next note could be on the next line, or back at the start of
a repeated section. With repeats off, a slide across a line was dropped. Now playback forgets the grace
note at the start of each line, and wherever it jumps because a repeat goes back or a first ending is
skipped. So the repeat setting no longer decides whether a note slides, and a note after such a place
starts at its own pitch and its normal strength. A grace note followed by a note on the same line sounds
as before. The promise is in the contract of the sequence builder and in the record of the design pass.
Two new tests check it: one for the end of a line, with repeats on and off, and one for a repeated
section that starts inside a line, so that the rule for lines cannot hide a fault in the rule for
repeats. One thing goes past what the section states: the test helper that gives the playback settings
now builds its two standard settings, repeats on and repeats off, in one shared method, which the new
test also uses. Nothing was compiled or run. The IDE inspections show no errors in the changed files.

## ✅ Fix 13: Promise how the time of a tuplet is shared

**Agent:** sonnet, low

**Place:** `dom/Line.java`, the Javadoc of `performedTicksAt`.

**Wrong:** the contract promises only the sum of the times. A version that gives all the time to the
first note would keep it. The code already gives each note its share.

**Change:** add the clause "@invariant each element of a tuplet takes its own played duration at the
ratio of the tuplet, to within one tick". Change no code.

**Record:** list the promise under *Domain promises decided* in `plans/design-pass-27/record.md`, in the
form of the entries there. It describes what the code does today.

**Result:** Before, the written rule for how long a note in a tuplet plays said only that the notes of
the group together take the right total time. Code that gave all of that time to the first note would
have satisfied it. The rule now also says that each note or rest gets its own length, shortened by
the tuplet's ratio, to within one tick (the smallest unit of playback time). So in a triplet of a
quarter and an eighth, the quarter must sound twice as long as the eighth. Playback does not change,
because it already did this. The promise is also listed with the other musical promises in the design
pass record, for your review. Nothing was compiled or run; the IDE inspections show no errors. The
test of this promise belongs to Fix 24.

## ✅ Fix 24: Test tuplets that mix note values

**Agent:** sonnet, medium

**Place:** `dom/LineTest.java`,
`testATupletsElementsTogetherTakeThePerformedTimeOfTheirTotalDuration`.

**Wrong:** each case is a group of equal notes. Code that gives each note of a tuplet the same time
would pass, and a triplet of a quarter and an eighth would sound as two equal notes.

**Change:**

- Keep a case for each `TupletGrade`. Add groups that mix note values, such as a triplet of a quarter
  and an eighth in both orders, and a group with a dotted note.
- Assert two promises of `Line.performedTicksAt`, in one test each: the times add up to the performed
  time of the tuplet; and each element takes its own played duration at the ratio of the tuplet, to
  within one tick, which is the clause that Fix 13 added.
- Name each test for its promise. Update the sentence on `performedTicksAt` in the class Javadoc.

**Result:** Before, the test of how long tuplet notes play used only groups of equal notes, so code
that gave every note in a group the same time would have passed it. It now also tries triplets that
mix note values: a quarter then an eighth, an eighth then a quarter, and a dotted eighth, a sixteenth
and an eighth. It keeps a group of equal sixteenths for every tuplet number from 2 to 7. One test
checks that the notes of a group together take the right total time. A second checks that each note
gets its own length, shortened by the tuplet's ratio, to within one tick (the smallest unit of
playback time). Playback does not change. The test has not been compiled or run; the final check
does that, and already lists `LineTest`.

## ✅ Fix 14: State the exceptions to the note duration in one place

**Agent:** sonnet, low

**Place:** `midi/PlaybackSettings.java`, the `@param noteDuration`.

**Wrong:** it repeats rules that `MidiSequenceBuilder.build` promises, and less exactly.

**Change:** the text becomes "@param noteDuration the share of its time that a note sounds for". The
contract of `build` stays.

**Result:** the description of the playback's note duration setting also listed two exceptions: a
note with its own duration, and a note that a glissando joins to the next one. It now says only that
the setting is the share of its time that a note sounds for. The exceptions are stated in one place,
the description of the method that builds the sequence to play, which did not change. How the app
plays is the same.

## ✅ Fix 15: Correct the thread rule of the preferences

**Agent:** sonnet, low

**Place:** `prefs/Prefs.java`, the paragraph of the class Javadoc that starts "Writing is EDT-only".

**Wrong:** it says "Reads are unrestricted". The values are in a map with no lock, which the EDT
changes, so a read on another thread can give a wrong value.

**Change:** the paragraph becomes: "Reading and writing are EDT-only: every {@code put}, {@code reset}
and {@code resetAll} notifies the views, {@code songscribe.binding} is unsynchronized, and so is the
store." Search for production code that reads `Prefs` on another thread. Correct a reader that you
find, by a read on the EDT that hands the value over, and report it.

**Guides:** `guides/conventions/prefs.md`.

**Result:** The description of the preferences class said that any thread may read a preference. That
was wrong, because the values are kept in a map with no lock and the user interface thread changes
it. The description now says that both reading and writing must happen on the user interface thread.
I checked the background threads that the application starts (the note preview, the start of the
sound system, the MusicXML warm-up, the system theme watcher, the splash screen timer and the
shutdown hook) and found none that reads a preference, so no code changed and the app behaves as
before.

## ✅ Fix 16: Correct what no duration override means

**Agent:** sonnet, low

**Place:** `dom/NoteElement.java`, the Javadoc of `findMidiDurationOverride`.

**Wrong:** it says that the note then sounds for its whole duration. The playback setting applies, which
is less than the whole by default.

**Change:** the text becomes "@return a percentage of the time of the note; {@code null} when no
articulation sets how long the note sounds, so the note duration of the playback applies".

**Result:** The description of this method said that a note whose articulations set no length sounds
for its whole duration. It now says that the playback's note duration setting applies, and that a
returned value is a percentage of the note's time. Only the description changed, so the app sounds
the same.

## ✅ Fix 17: Delete three sentences that repeat the name

**Agent:** sonnet, low

**Place and change:** delete the first sentence of each Javadoc, and keep the rest:

- `midi/PlaybackTrack.java`, `end`: "Completes the sequence."
- `dom/PlayOrder.java`, `from`: "The order in which the elements of {@code song} sound, from
  {@code start} to its end."
- `midi/MidiSequenceBuilder.java`, `build`: "The sequence that plays {@code song} from {@code start} to
  its end."

**Result:** The descriptions of three methods each began with a sentence that only repeated what the
method's name says. Those three sentences are deleted, and the rest of each description is unchanged.
The app acts as before.

## ✅ Fix 18: Correct the claim of the tick unit

**Agent:** sonnet, low

**Place:** `dom/NoteValue.java`, the Javadoc of `TICKS_PER_QUARTER`.

**Wrong:** it says "every length", but the song model also holds lengths on the page, in another unit.

**Change:** the text becomes "The unit of every duration in the song model and in playback."

**Result:** the description of the tick constant said that the tick is the unit of every length in the
song model and in playback. That was false, because the model also holds lengths on the page, in
another unit. It now says that the tick is the unit of every note duration in the song model and in a
playback sequence. The wording is narrower than the one stated above, which is also false: the short
note that sounds by itself, for example when a note is inserted, is timed in milliseconds.

## ✅ Fix 20: Test that each dynamic has its promised strength

**Agent:** sonnet, low

**Place:** `midi/MidiVelocityTest.java`.

**Wrong:** each expected value comes from production, so all tests pass when every dynamic has the same
strength.

**Change:** add a test over `DynamicType.values()`. Play one note under the dynamic. Its velocity, as a
share of `Velocity.MAX`, is `DynamicType.getVelocityFraction` to within one velocity step. Keep the
other tests.

**Result:** Before, each test took its expected loudness from the same calculation that playback
uses, so a playback that gave every dynamic the same strength would pass. Now a new test in
`MidiVelocityTest` plays one note under each dynamic and compares how hard it strikes with the share
of the maximum that the dynamic states. It fails when playback does not follow that share. It does not
fail when the stated shares themselves are changed, even to six equal values, because it reads them
from the dynamic. The other tests are unchanged. Nothing was compiled or run.

## ✅ Fix 22: Give the test of a fall an articulation

**Agent:** sonnet, low

**Place:** `midi/MidiSlideTest.java`, `testAFallKeepsItsArticulationAndSlidesDownToItsRelease`.

**Wrong:** the promise is that a note with a fall keeps its articulation, but the note has none.

**Change:** run the test for a plain note and for a staccato note. The first releases after the share of
the playback. The second releases after the share of
`ArticulationType.STACCATO.getMidiDurationPercent()`. Keep the assertions on the bends for both.

**Result:** The test of a fall used only a note with no articulation, so it could not show that a
fall keeps one. It now runs twice: a plain note must be released after the note duration that is set
for playback, and a staccato note after the shorter staccato duration. Both must still slide down in
pitch. A change that made a fall drop the articulation of its note would now fail the test.

## ✅ Fix 23: Test tied notes at a shorter note duration

**Agent:** sonnet, low

**Place:** `midi/MidiTieTest.java`, `testAChainStrikesOnceAndReleasesAtTheEndOfItsLastNote`.

**Wrong:** at 100 percent, a wrong rule that shortens the whole chain gives the same release as the right
rule, which shortens only the last note.

**Change:** play the chains at `PlaybackNoteDuration.PERCENT_66`. The expected release is the start of
the last note plus that share of its time, rounded down to a whole tick. Rename the test to say that a
chain strikes once and releases where its last note releases.

**Result:** The test of tied notes played every note at its full written length, so a playback that
wrongly shortened the whole tied chain would have passed it. It now plays the chains at the 66 percent
note duration. The note must strike once, and be released only after the earlier tied notes have
sounded in full and the last one for 66 percent of its length. Its name now says that. Beyond the
stated change, the calculation "this share of a note's time, rounded down" was in two other playback
tests and would have been in a third, so all three now use one shared test helper.

## ✅ Fix 25: Build the articulation cases from the list of articulations

**Agent:** sonnet, low

**Place:** `midi/MidiPlaybackSpeedTest.java`, `ShareCase`, `shareCases` and
`testANoteSoundsForTheShareThatItsOwnOverrideOrThePlaybackGives`.

**Wrong:** the cases are "staccato, yes or no". No case shows that an accent does not shorten a note, and
a new articulation would get no case.

**Change:** replace the boolean with a nullable `ArticulationType`. Build the cases from
`ArticulationType.values()` and null, for each `PlaybackNoteDuration`. The expected share is the
articulation's own percentage where it has one, and otherwise the playback's.

**Result:** The test of how long a note sounds tried only two notes at each note duration setting: a
plain one and a staccato one. So nothing showed that an accent leaves the length alone. It now tries a
plain note and a note with each kind of articulation the app has, at every setting. A kind that states
its own length, as staccato does, must sound for that length. A kind that states none, as an accent
does, must sound for the length that the setting gives. A new kind of articulation gets its cases
without a change to the test.

## ✅ Fix 27: Delete two speed cases that another test proves

**Agent:** sonnet, low

**Place:** `midi/MidiPlaybackSpeedTest.java`, `speedCases`.

**Change:** delete the cases "a beat change scales the speed of its note and the notes after it" and "a
tempo change carries to the notes of the lines after it", because `dom/TempoMapTest` proves both. Delete
the constant `THREE_AGAINST_TWO`, the local `scaledByBeatChange` and the imports that only they use.

**Result:** The playback speed test had two cases that checked what the tempo map test already checks: a
beat change scales the speed from its note on, and a tempo change still holds on the next line. Both
cases are deleted, with the constant, the local value and the two imports that only they used. The app
does not change, and the speed test keeps its other cases.

## ✅ Fix 28: Delete a repeat case that another case proves

**Agent:** sonnet, low

**Place:** `midi/MidiRepeatTest.java`, `repeatCases`.

**Change:** delete the case `A || B :|`. Keep `A :| B :|`, which checks the same promise of `PlayOrder`
and also shows that the first repeat bar goes back. `dom/RepeatSectionsTest` has both songs.

**Result:** The playback test for repeats had two cases for one promise: a repeat bar with no open
section does not go back. One case closed the section with a double bar (`A || B :|`), the other with
an earlier repeat bar (`A :| B :|`). The test now has only the second case. It also shows that the
first repeat bar goes back. That a double bar closes a section is still tested, on the same song, in
`dom/RepeatSectionsTest`. The app does not change.

## ✅ Fix 21: Test a plain repeated section with repeats off

**Agent:** sonnet, low

**Place:** `midi/MidiRepeatTest.java`, `repeatCases`.

**Wrong:** each case with repeats off has a first ending that holds the closing repeat bar, so playback
never reaches that bar. The promise "Each section sounds one time" has no test there.

**Change:** add a case with repeats off for `|: A B :| C` with no ending. It plays A B C. Build the song
with `endingLines()`.

**Result:** With repeats off, every playback test had a first ending, and playback skipped over the
closing repeat bar. No test showed what happens when playback reaches that bar with repeats off. A new
case plays `|: A B :| C` with no ending and repeats off, and expects A B C: the section sounds one
time. The comment on the shared test song now says that the ending is there only if a case adds one.
The app does not change. The test was not run here; the final check runs it.

## ✅ Fix 31: Remove repeated setup from the playback tests

**Agent:** sonnet, medium

**Place and change:**

- `midi/MidiSequences.java`: add a helper that makes a `PlaybackSettings` from a tempo, a note duration
  and the repeats, on the piano. The constants and the helper `playing` there use it.
- `midi/MidiPlaybackSpeedTest.java`: use that helper in `speedCases`, `allTempoAndDurationSettings` and
  `endCases`, and delete the constant `PIANO`.
- `midi/MidiRepeatTest.java`: the case "playback from B inside |: A B :| C" uses `endingLines()`. Rename
  that method for the song that it builds, because not each case has an ending.
- `midi/MidiSlideTest.java`, `pairs`: name the two cases "rising" and "falling". Find out from the
  pitches which case is which.

**Result:** The playback tests built their "play on the piano with these settings" object by hand in
several places. They now use one shared helper that takes a tempo, a note duration and whether repeats
are taken. The repeat test that starts in the middle of a section spelled out its own copy of a song
that already had a method. It now uses that method, which is named `repeatedSectionThenC` because only
some cases add an ending to the song. The two slide cases named "one direction" and "the other
direction" are now "falling" (A down to C, a lower pitch on the staff) and "rising" (C up to A), so a
failure report says which one broke. The tests check the same things as before. The section says to
delete the constant `PIANO` in the speed test, but that file only imported it. The import is gone, and
the constant stays with the shared helpers because another test (`PlaybackTrackTest`) uses it.
Nothing was compiled or run.

## ✅ Fix 26: Test the order of play on its own type

**Agent:** opus, medium

**Place:** `midi/MidiRepeatTest.java`, `testPlaybackFollowsTheRepeatMarkers` and its cases; a new
`dom/PlayOrderTest.java`.

**Wrong:** the subject is `dom.PlayOrder`, which gives a public list of steps. The test reads the order
from the pitches of a MIDI sequence, so it cannot see a rest, a bar line, or where a new passage starts.

**Change:**

- Move the cases to `PlayOrderTest`, as Fixes 21, 28 and 31 left them. Assert the steps of
  `PlayOrder.from`: the location of each one, and whether it starts a passage. The notation of
  `dom/RepeatSectionsTest`, which names elements by a tag, avoids counted indexes; share it and do not
  copy it.
- Derive the cases from the contracts of `PlayOrder.from`, `Repeats` and `Step`. Include a rest, a bar
  line that is passed, and the terminal that is never a step.
- Keep in `MidiRepeatTest` only the test that the sequence marks each step at its tick. Rename the class
  for that promise, and correct its Javadoc. Delete the helpers that nothing uses.
- Name `PlayOrderTest` in the test list of `plans/design-pass-27/record.md`, and correct the name of the
  renamed class there.

**Result:** The tests of repeats and endings listened to the notes of a finished MIDI sequence. An error
that skipped a rest or a bar line, or that lost the place where playback jumps, did not fail them. The
new `PlayOrderTest` reads the order of play itself: each element that playback reaches, and each place
where playback jumps to a different part of the score. It holds every earlier case. New cases cover a
rest, a grace note, a bar line, the bar at the end of the song (which is never in the order), a song
whose first line is empty, and `|: A :|: B :| C` with repeats off. Two earlier cases ended in a `:|`,
which is the bar at the end of the song. A note now follows it, so that the test sees playback go past
that `:|`, and a separate case covers a `:|` at the end of the song.

`MidiRepeatTest` is now `MidiMarkerTest`. It holds only the test that the sequence marks each element at
the time when playback reaches it. The notation that names elements is now in `NotatedSong`, which
`PlayOrderTest` and `RepeatSectionsTest` share. `MidiSequences.noteOnPitches` had no other user and is
deleted.

One addition that the section does not state: the contract of `PlayOrder.from` did not say when a bar
line is in the order, so no test could be derived from it. It now says that a bar line is in the order
each time that playback goes past it, and that a `:|` is not when it goes back. The app already did
this, and it does not change. The record of the design pass lists the promise for its review. Nothing
was compiled or run; the final check does that.

## ✅ Fix 33: Test dotted notes in both time units

**Agent:** sonnet, medium

**Place:** `dom/DotsTest.java`; a new test in the test package `songscribe.io.musicxml`.

**Wrong:** `Dots.augment` promises an exact result in the unit of the song model and in the unit of
MusicXML files. Only the first has a test. If the second changed to a unit that does not divide, saved
files would hold wrong durations with no error.

**Change:**

- In both units, assert the rule and not a table: the dotted duration times 2^dots equals the plain
  duration times (2^(dots + 1) − 1), for each `NoteValue` and each `Dots`.
- In `DotsTest`, this replaces the table and the test that the table is complete.
- For MusicXML, add `TicksTest` in `songscribe.io.musicxml`, which calls `Ticks.performed` with no
  tuplet, because `Ticks` is visible only in that package. Do not widen it.

**Guides:** `guides/subsystems/musicxml.md`.

**Result:** Before, only the durations that the song keeps in memory had a test of dotted notes: a
table of eighteen numbers, plus a test that the table was complete. The durations written to saved
files had none. Now both have the same test: for every note value with no dot, one dot and two dots,
the dotted length must be exact. A change to the file's time unit that cannot divide a dotted note
evenly now fails a test instead of saving wrong durations silently. One addition beyond what this
section asks: both also check that each plain note value lasts exactly twice the next shorter one.
The dot rule compares a dotted note only with its own plain note, so without this check a unit too
coarse for the plain thirty-second note would pass, and the removed table did catch that in memory.
The shared checks are in a new test helper, `dom/NoteDurationCase.java`. The tests are not yet run.

## ✅ Fix 34: Report the sound as available only when all of it is open

**Agent:** sonnet, medium

**Place:** `ui/playback/MidiController.java`, `openMidi` and `isAvailable`.

**Wrong:** `openMidi` stores the synthesizer, its receiver and the sequencer in the fields one by one,
before the sequencer is open. When the open of the sequencer fails, the user sees the alert "Sound
playback isn't available", but `isAvailable()` answers true. Play stays enabled, and a click on it
throws an `IllegalStateException` from the Java sequencer. Nothing catches it, so the handler of
uncaught exceptions in `SongScribe.main` shows the fatal error alert and ends the application. The
receiver also stays usable, so a click on a note still sounds, although the instruments are reported as `Unavailable`.

**Change:**

- In `openMidi`, keep the synthesizer, the receiver and the sequencer in local variables. Prepare the
  channels, connect and open the sequencer, and make the `InstrumentState.Loaded` inside the `try`.
- Store the three in the fields only after all of this succeeds, the sequencer last, because
  `isAvailable()` reads it on another thread. Then apply the volume on the EDT and publish the
  instruments, as now.
- On a failure, close what was opened, and leave the three fields null. The alert, the log entry and
  the state `Unavailable` stay as they are. Play is then disabled and a note preview is silent, as
  they already are when the synthesizer fails to open.
- Add no check of `isOpen()` to `isAvailable()` or to `SequencePlayer`, because a field that is set
  now means a device that is open.

**Tests:** none. A failure of the sound device cannot be made through the public API, and the start of
each e2e test already shows that the sequencer is open.

**Result:** Before, the app recorded each part of the sound system as soon as it got it. When the
last part (the sequencer, which plays a song) failed to open, the app showed "Sound playback isn't
available" but still enabled Play, and a click on Play ended the application with the fatal error
alert. A click on a note also still sounded. Now the app records the parts only after all of them are
open, and on a failure it closes what it opened. Play is then disabled and a click on a note is
silent. One thing goes further than the section states: if the list of instruments cannot be made
(for example, the soundbank holds none), that is now the same failure, with the same alert. Closing
the sound system, at exit or after a failure, is now one method. No test ran and nothing was
compiled; the IDE inspections report no error.

## ✅ Fix 35: Delete two accessors of the score that nothing calls

**Agent:** sonnet, low

**Place:** `ui/playback/PlaybackController.java`, `getRegisteredScore` and `setRegisteredScore`.

**Wrong:** neither has a caller. The setter does the same as `register`, and also accepts null, so a
caller could replace or remove the score while it plays.

**Change:** delete both. `MainFrame` registers the score through `register`, which stays.

**Tests:** none.

**Result:** The playback controller had two extra ways in to the score that it plays: one to read it and
one to set it. Nothing used either. The setter also accepted "no score", so new code could have removed
or replaced the score during playback. Both are gone, and `register` is now the only way to give playback
its score. The app acts as before.

## ✅ Final check

**Agent:** opus, medium

- Run `ide_optimize_imports` on each changed Java file.
- Check that `plans/design-pass-27/record.md` names each new and renamed class in its *Target*.
- Run `./scripts/compile.sh --test`, and correct each error.
- Run the unit tests that cover the fixes: `InstrumentStateTest`, `MidiPlaybackSpeedTest`,
  `MidiSlideTest`, `MidiTieTest`, `MidiVelocityTest`, `PlaybackTrackTest`,
  `ReachedElementMarkerTest`, `PlayOrderTest`, `LineTest`, `DotsTest`, `TicksTest`,
  `RepeatSectionsTest`, and `MidiMarkerTest`, which Fix 26 renamed from `MidiRepeatTest`. Also run
  `SubscriptionOwnershipTest`, because Fix 4 added a listener class, and this test checks that each
  such class registers itself.
- The main session runs these e2e methods, and no subagent does. Run the first two first, in a run of
  their own, because they are new or changed:
  - the method that Fix 2 added to `PlaybackTest` — new. It covers the change of owner from the scale to
    the score.
  - `PlaybackTest.testATempoChosenInThePreferencesAppliesToTheSongThatPlays` — changed by Fix 29. It
    also covers the rebuild of a running playback (Fixes 2 and 4).
  - `PlaybackTest.testPlayStartsAtTheSelectedNoteAndStopsAtTheEndOfTheSong` — affected: Fix 2 changes how
    the end of a sequence stops playback, and Fixes 10 and 30 change how the test reads the marker.
  - `PreferencesDialogTest.testAClickOnAnInstrumentStoresItAndTheScalePlaysOnIt` — affected: Fix 2
    changes how the scale starts and stops, and Fix 3 changes how a stored instrument finds its row.
- The user does these checks by ear, because no test can hear them: the two manual checks that Fixes 4
  and 5 added to `Preferences.md`, and that a note after a fall is as loud as a note before it.

**Result:** The production code and the tests compile. The 14 unit test classes named above ran with
`./scripts/test.sh`, which also builds both trees, so `./scripts/compile.sh --test` was not run
separately. All 311 tests passed on the first run, and no code had to be corrected. The import cleanup
changed one file, `UnitTest.java`, where it only put one import in its alphabetical place.

The *Target* of `record.md` still named `PlayingNoteMarker` and its test, and it did not name the
classes that the fixes added. It now names `ReachedElementMarker` and its test, `ControlChange`,
`PlaybackChannel`, `NotePreview`, `SequencePlayer`, `InstrumentStateTest`, `TicksTest`, and the test
helpers `NoteDurationCase` and `SequencerReader`.

**E2e results** (main session, first run of each, no revision): the four methods named above passed.

The three checks by ear were not done here. The unit tests do not show that
the score and the scale share the sequencer correctly, or how the playback sounds.
