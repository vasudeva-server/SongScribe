# Findings — Step 2, Class design — pass 26f10

Paths are relative to `src/main/java/songscribe/` unless they start with `src/`.
This document covers step 2 only: items 1, 2 and 3 of *Decisions* each offer a structure that
creates a type.

## Decisions

### 1. The open MIDI devices have no type

**Decision:** Structure A, in this form:

- `final class MidiDevices` in `ui/playback`, package-visible, with final fields for the synthesizer, the
  receiver and the sequencer. Its constructor is private. The only creator is the static factory
  `MidiDevices.open(Soundbank)`, which does the open sequence of the try block of `openMidi`
  (`MidiController.java:145-153`, with `openSynthesizerWithSoundbank`, `findAllSynthesizers` and
  `initChannels`) and closes what it opened when it fails.
- Its methods: send a message; set every controller to its start value; set the volume to a
  `PlaybackVolume`; select a `MidiProgram`; `sequencer()`; give the loaded General MIDI instruments, for
  `InstrumentState.Loaded`; `close()`. `NO_TIMESTAMP`, `selectInstrument`, `sendToEveryChannel` and the
  controller constants are private members of `MidiDevices`.
- `MidiController` holds `private static volatile @Nullable MidiDevices`, with a package-visible
  `@Nullable` accessor. Only `openMidi` stores it. It stays volatile, because `closeMidi` runs on the EDT
  or on the shutdown hook thread.
- `SequencePlayer.requireSequencer` becomes a require of the `MidiDevices`, and `start` and
  `replaceSequence` call the operations on that object, so the static methods `reinitChannels` and
  `setPlaybackInstrument` are deleted. A test for null stays only where null is reachable: `NotePreview.play`
  and `stop` (MIDI not open), and the observer of the volume preference
  (`PlaybackController.java:147-149`, `MidiController.java:173`).
- `SequencerReader` reads the sequencer through the accessor and `sequencer()`.
- `PreviewRecorder` is deleted, with the two e2e methods whose only observation it is:
  `PlaybackTest.testThePreviewOfANewPitchEndsTheEarlierOne` and
  `PreferencesDialogTest.testOnlyTheLeftButtonOnTheStoredInstrumentPreviewsIt`. No production member is added
  for them. The record holds their two promises for step 5.

`MidiController` holds the open devices as three separate static fields, each null until MIDI opens:
`sequencer` and `midiReceiver`, which the package can read and write, and the private `synthesizer`
(`ui/playback/MidiController.java:67-69`). `openMidi` stores them one after another, and a comment
holds the rule that all three are stored or none is (`:166-169`). Each operation on the devices
tests one of the fields for itself:

- `reinitChannels` (`:380`), `applyVolumeFromPrefs` (`:387`) and `setPlaybackInstrument` (`:406`)
  test `midiReceiver`;
- `SequencePlayer.requireSequencer` tests `sequencer` (`ui/playback/SequencePlayer.java:160`);
- `NotePreview.play` and `NotePreview.stop` read `midiReceiver`, and send their own messages to it
  with `MidiController.NO_TIMESTAMP` (`ui/playback/NotePreview.java:63-80`, `:94-105`).

Two test helpers read the same fields, and one writes one: `SequencerReader.sequencer`
(`src/test/java/songscribe/ui/playback/SequencerReader.java:49`), and `PreviewRecorder.install` and
`close`, which put a recording receiver into `MidiController.midiReceiver` and take it out again
(`src/test/java/songscribe/ui/playback/PreviewRecorder.java:52-59`, `:85`).

**Structure A — a type that is the open devices, with the operations on it.** A final class
`MidiDevices` in `ui/playback`, visible to the package. It holds the synthesizer, the receiver and
the sequencer in final fields, and only a successful open creates one. Its methods are the
operations that need open devices: send a message, set every controller to its start value, set the
volume to a `PlaybackVolume`, select a `MidiProgram`, give the sequencer, and close. `MidiController`
holds one `static volatile @Nullable MidiDevices`. `NotePreview` and `SequencePlayer` take the
object from `MidiController` and call its methods. `NO_TIMESTAMP` and
`selectInstrument(Receiver, MidiProgram)` (`:113`, `:417`) become private members of `MidiDevices`.

- Pro: no operation on the devices can run without them, so the tests of `midiReceiver` at `:380`
  and `:406` have nothing to test. Their only callers, `SequencePlayer.start`
  (`SequencePlayer.java:120`) and `replaceSequence` (`:154`), run after `requireSequencer`.
- Pro: one assignment stores the devices, so the order of `:166-169` and its comment are not needed.
- Pro: `NotePreview` no longer writes to a receiver that another class owns.
- Con: `PreviewRecorder` has no field to write. The receiver is final inside `MidiDevices`, so the
  recorder can stand in for it only through a member that production code does not need, such as an
  accessor for the synthesizer with which a test builds a second `MidiDevices`. The two tests that
  use the recorder are `PlaybackTest.testThePreviewOfANewPitchEndsTheEarlierOne` and
  `PreferencesDialogTest.testOnlyTheLeftButtonOnTheStoredInstrumentPreviewsIt`.

**Structure B — a record that only carries the three.** `record MidiDevices(Synthesizer synthesizer,
Receiver receiver, Sequencer sequencer)`, in one `static volatile @Nullable` field of
`MidiController` that the package can read and write. The operations stay static methods of
`MidiController` and of `NotePreview`, and each reads the field.

- Pro: one assignment stores the devices, as in A.
- Pro: `PreviewRecorder` goes on as it is: it stores a copy of the record with its own receiver,
  through the constructor and the accessors that production code uses.
- Con: each operation still tests the field for null, the two at `:380` and `:406` included, which
  no caller can reach with a null.
- Con: `NotePreview` still sends its own messages to the receiver of `MidiController`
  (`NotePreview.java:74-80`, `:103-105`).

**Structure C — the three fields stay.**

- Con: nothing but the order of three assignments and the comment at `:168` keeps a reader from
  seeing one device without the others.
- Con: both cons of B.

I lean to A, because it is the only one in which the type carries the rule, and B and C leave it to
each caller. I am not certain that the con of A is one: it is a fact about a test.

### 2. Nothing reports that MIDI opened to the commands that wait for it

**Decision:** Structure A. `final class MidiAvailabilityDidChangeNotification extends
CommandAvailabilityDidChangeNotification`, in `message/notification`. The EDT task of
`MidiController.publishInstruments` sets the property and then, when the state is `Loaded`, posts the
notification.

**The defect.** Four actions carry `Flag.DISABLE_WHEN_MIDI_UNAVAILABLE`: `PlayStopAction`,
`RewindAction`, `LoopPlaybackAction` and `PlayWithRepeatsAction` (`ide_find_references` on the
constant: these four and `ui/action/UIAction.java:564`). `UIAction.enableFromMidiState` (`:563`)
reads `MidiController.isAvailable()`, and only `updateEnabledState` calls it (`:518`). An action
evaluates itself again only at a `CommandAvailabilityDidChangeNotification` (`:532-535`). That class
has nine subclasses (`ide_find_references` on it, production files), and none reports MIDI.
`PlaybackController.initialize` evaluates the four actions while the window is built
(`ui/playback/PlaybackController.java:138-141`), when MIDI still opens on its own thread. The window
appears after at most `MIDI_INIT_TIMEOUT_MS` (`ui/component/MainFrame.java:114`, `:332`), whether
MIDI is open or not. When MIDI opens after that, the four commands stay disabled until some other
notification arrives, such as a change of the selection.

The fix is not in question: the commands are evaluated when MIDI opens. The fork is which type
reports it.

**Structure A — a notification.** A new `MidiAvailabilityDidChangeNotification extends
CommandAvailabilityDidChangeNotification` in `message/notification`. `MidiController` posts it on
the EDT, in the same task that publishes the `InstrumentState` (`MidiController.java:223-225`).

- Pro: `UIAction` needs no change, and every action that carries the flag is evaluated, whichever
  class holds it. `guides/conventions/messages.md` gives this form: *Give messages that share a
  reaction an abstract supertype, and handle the supertype once.*
- Con: the change has two reports, the notification and the property `MidiController.instruments()`
  (`:180`), and `MidiController` has to send both in one task for a reader of one to agree with a
  reader of the other.

**Structure B — `PlaybackController` observes the property.** `observePreferences`
(`PlaybackController.java:146`) adds an observer of `MidiController.instruments()` on
`PROCESS_BINDINGS`, which calls `updateEnabledState` on its four actions.

- Pro: the property stays the one report of the change.
- Con: `UIAction` evaluates the flag for any action, but only the four actions that
  `PlaybackController` holds are told. An action of another class that carries the flag has the
  defect again. No such action exists today.

**Structure C — `UIAction` observes the property.** An action that carries the flag observes
`MidiController.instruments()` and evaluates itself.

- Pro: the property stays the one report, and every action that carries the flag is told.
- Con: `UIAction` owns a `MessageSubscription` and no `Bindings` (`UIAction.java:307`, `:334`), so
  each such action gets a second thing to retire in `endSubscription`.

I lean to A, because the event is one that changes which commands are available, and the bus
already has the supertype for exactly that.

### 3. Three slider enums each hold the rule for how a percentage is stored

**Decision:** Structure A. `interface PercentStep extends SliderStep` in `prefs`, with `int percent()` and
`default String storedValue()` that returns `Integer.toString(percent())`. `PlaybackVolume`, `PlaybackTempo`
and `PlaybackNoteDuration` implement it and lose their own `storedValue`. `PlaybackVolume.percent()` stays.

`PlaybackVolume.storedValue` (`ui/playback/PlaybackVolume.java:67-69`),
`PlaybackTempo.storedValue` (`midi/PlaybackTempo.java`) and `PlaybackNoteDuration.storedValue`
(`midi/PlaybackNoteDuration.java`) have the same body, `Integer.toString(percent)`, and each enum
holds a `percent` field with a `percent()` accessor. `jet_brains_type_hierarchy` on `PrefsValue`
gives these three as the only subtypes of `SliderStep`. `PrefsValue` states that a change of a
stored value is a file migration (`prefs/PrefsValue.java`).

`PlaybackVolume.percent()` (`:52`) has no production caller: `ide_find_references` gives one use,
`src/test/java/songscribe/prefs/PrefsStoreTest.java:200`. The accessors of the other two enums have
production callers (`midi/PlaybackTrack.java:94`, `midi/MidiSequenceBuilder.java:253`).

**Structure A — an interface for a step that is a percentage.** `interface PercentStep extends
SliderStep` in `prefs`, with `int percent()` and `default String storedValue()` that returns the
percentage as a whole number. The three enums implement it and lose their own `storedValue`.

- Pro: the stored form of a percentage is stated once.
- Pro: `PlaybackVolume.percent()` has a production caller, the default method.
- Con: none found. `TickSlider` (`ui/component/TickSlider.java:36`) is bound to `SliderStep` and is
  not affected.

**Structure B — `SliderStep` itself takes `percent()` and the default `storedValue()`.**

- Pro: as A, with no new type.
- Con: `SliderStep` promises a slider *whatever values the constants stand for*
  (`prefs/SliderStep.java`), and `TickSlider` reads only the order and the label. A step of a slider
  would then have to be a percentage.

**Structure C — the three enums stay as they are, and `PlaybackVolume.percent()` is deleted** as a
member with no production caller. `PrefsStoreTest.percentageCases` then takes the number of a volume
from `storedValue()`.

- Con: the same rule stays in three bodies in two packages.

I lean to A. If A and B are both refused, `PlaybackVolume.percent()` is deleted, as C states.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### 4. `openMidiAsync` takes the reporter of an error, and `MidiController` does not name `MainFrame`

**Decision:** as written, and the private `openMidi` takes the same consumer.

`MidiController.openMidi` calls `MainFrame.reportStartupError` at two places
(`ui/playback/MidiController.java:134`, `:158`), and `MainFrame.main` calls
`MidiController.openMidiAsync` (`ui/component/MainFrame.java:270`), so each class needs the other.
`ide_find_references` on `MainFrame.reportStartupError` gives these two calls and two in `MainFrame`
itself.

The structure: `openMidiAsync(Consumer<? super StartupError> reportError)`. `MainFrame.main` and
`AppDriver.initMainFrame` (`src/test/java/songscribe/e2e/AppDriver.java:284`) pass
`MainFrame::reportStartupError`. `MidiController` still decides which failure is fatal and which is
a warning, and with which text.

The other structure, the static call, is ruled out by the cycle: `MidiController` cannot be loaded
or read without the main window's class, although it uses nothing of the window but this one method.

### 5. `isAvailable()` reads the published state, not a device field

`MidiController.isAvailable()` (`:227`) returns `sequencer != null`, a field that the `midi-init`
thread writes. `MidiController.instruments()` holds the same fact for the EDT, as
`InstrumentState.Loaded`, and the EDT gets it later, through `publishInstruments` (`:223-225`).
Between the two, a reader on the EDT sees MIDI available and its instruments still loading.

The structure: `isAvailable()` returns `instruments.get() instanceof InstrumentState.Loaded`, and
its Javadoc says to call it on the EDT. Its production callers are on the EDT:
`UIAction.enableFromMidiState` (`ui/action/UIAction.java:564`) and `PlaybackController.play`
(`ui/playback/PlaybackController.java:253`). The third caller, `AppDriver.requireMidi`
(`src/test/java/songscribe/e2e/AppDriver.java:311`), reads it on the test thread and moves to the
EDT. `Loaded` is published only after the devices are stored (`:166-174`), so the precondition of
`SequencePlayer.start` and `ScalePlayer.start`, which name `isAvailable`, still gives them a
sequencer.

The other structure, the read of the field, is ruled out by the second holder of one fact: the two
disagree for the time between `:169` and the task of `:224`.

### 6. `openMidi` is private

`MidiController.openMidi` (`:130`) is public. `ide_find_references` gives one caller, the thread of
`openMidiAsync` (`:237`). A second call would open a second synthesizer and leave the first one
open.

### 7. What stays: `MidiController` is a class of static members

Its state is one per process: the JVM's synthesizer and the one sequencer that `SequencePlayer`
shares out. A private instance behind the same static methods, the form of
`guides/conventions/singletons.md`, would hold the same fields that are null until MIDI opens, so it
would carry no rule that the static class does not. Item 1 is what carries that rule.

### 8. What stays: `InstrumentState` has three cases

`Loading` and `Unavailable` are not one case, because the Instruments tab shows a different list for
each (`ui/dialog/PreferencesDialog.java:531-533`): a row that says the instruments load, and no row.

### 9. What stays: `PlaybackVolume` is in `ui/playback`, apart from its two siblings in `midi`

`PlaybackTempo` and `PlaybackNoteDuration` are in `songscribe.midi` because `PlaybackSettings` and
`MidiSequenceBuilder` read them there. Nothing in `songscribe.midi` reads `PlaybackVolume`:
`ide_find_references` on the enum gives `NotePreview`, `PreferencesDialog`, `PrefsKey` and
`PrefsStoreTest`, and `MidiController` reads it through the key. A move to `midi` would put there a
type that no sequence holds.

### 10. What stays: `openMidiAsync` returns a latch

Its two readers wait off the EDT for the end of the open, one with a limit of time: the
`startup-gate` thread (`ui/component/MainFrame.java:332`) and `AppDriver.requireMidi`
(`src/test/java/songscribe/e2e/AppDriver.java:301-311`). The property `instruments()` cannot serve
them, because it is read and observed on the EDT only (`MidiController.java:177-182`).
