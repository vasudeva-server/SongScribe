# Design Pass — `ui/playback`: `MidiController`, `PlaybackVolume`

Run by `/design-pass 26f10` — register row `26f10`, *MIDI output*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/ui/playback/MidiController.java`,
`src/main/java/songscribe/ui/playback/MidiDevices.java`,
`src/main/java/songscribe/ui/playback/PlaybackVolume.java`. Tests: no test class of their own.
Test files that read these types: `src/test/java/songscribe/ui/playback/SequencerReader.java`,
`src/test/java/songscribe/prefs/PrefsStoreTest.java`,
`src/test/java/songscribe/e2e/AppDriver.java`,
`src/test/java/songscribe/e2e/PreferencesDialogTest.java`,
`src/test/manual/songscribe/ui/dialog/Preferences.md`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
| 8a Suite gate | ⏳ | n/a | — | |
| 8b Visual gate | ⏳ | n/a | — | |
| 9 Close out | ⏳ | n/a | — | |

*Gate* is the state of the step's document: ⏳ not written · 📝 written, and the
advisor check is not complete · 📖 checked, and a question for the user is open · ✅ resolved ·
n/a the step has no document. Step 1 of a row that is one target, and a map that
names one system and asks nothing, have no document, and the *Gate* goes straight
to ✅. Where steps 2 and 3 share `findings-2.md`, both rows carry the same marks. A
gated step whose *Gate* is not ✅ has made no code change, so a resume reads the
document rather than the tree.

*Plan* links the step's execution plan once it has one, and is where a resume
picks up — take the first phase that plan's dashboard does not mark ✅. `—` means
the step is small enough to hold in one sitting.

*Notes* holds only a fact that a later step or a resume acts on and that no
other file holds, such as where a step with no plan stands — what is done and
what is left, so a new session can start there. An entry that starts *waits for the user* names a
question that is open outside a gate. An entry *built, not checked* names work that the
checking agent has not read. *Notes* never records a decision,
because the step's findings document holds the decision and the tree holds the
result. The one exception is the *Notes* of step 7: they hold the summary that the
review writes, with each decision of the advisor in it, because the file that held
those decisions is deleted when the review ends. It never records progress through a plan, because the plan's dashboard
holds that. When a step completes,
delete every note that no later step acts on. A finding for a later step goes in
*Findings raised*, not here.

## Findings claimed

Items taken at step 0 from `plans/design-pass-register/carry-forward.md`, and what
each turned out to be. Deleted from that file when claimed.

- No test covers that a change of the volume preference reaches the synthesizer.
  `MidiController.applyVolumeFromPrefs` (`ui/playback/MidiController.java:387`) does nothing without an open
  receiver, and the observer that calls it registers only when the main window starts. `chosenProgram` (`:188`)
  reads the store, and `programFor` (`:200`) takes the `MidiProgram` that the key decoded.
- `prefs/PrefsKey` imports each value type from the package that owns it, so
  `Appearance` stays in `ui` and `PlaybackVolume` in `ui/playback`. A move of the types into `prefs` was
  refused, because `MidiProgram` cannot move with them, and so was a key declared beside its type, because the
  store then has no list of keys and cannot write each default.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

Line numbers are those of the tree before step 2 is built. Step 2 moved `sendToEveryChannel`,
`initChannels`, the volume conversion (`setVolume`), the program selection (`selectProgram`) and
the device close into `ui/playback/MidiDevices`, each with its `InvalidMidiDataException` catch.

- **→ Step 3.** `MidiController.sendToEveryChannel` (`ui/playback/MidiController.java:364-373`) builds a
  Control Change by hand for each of 16 channels, and `PlaybackChannel.controlChange`
  (`midi/PlaybackChannel.java:44`) builds the same message for the one channel. `ide_search_text` for
  `new ShortMessage(` in `src/main/java` gives six places, and every one but `MidiController.java:369` names
  `PlaybackChannel.NUMBER`, so no note sounds on the other 15 channels.
- **→ Step 3.** The value of a controller is a bare `int` from 0 to 127 (`MidiController.java:364-366`,
  `PlaybackChannel.controlChange`), and 127 is a constant in three places: `MidiController.MIDI_DATA_MAX`,
  `Velocity.MAX` and `MidiProgram.MAX_NUMBER`. The conversion of a `PlaybackVolume` into that value is in
  `MidiController.applyVolumeFromPrefs` (`:392`), and it is a function of the volume alone.
  `PlaybackVolume.fraction()` has one other reader, `NotePreview.PREVIEW_VOLUME_FRACTION`
  (`ui/playback/NotePreview.java:43`), which makes a velocity from a step of the volume and holds it as an
  `int`, where `ScalePlayer` holds a `Velocity`.
- **→ Step 3.** `MidiController.programFor` (`:199-205`) is a function of the `InstrumentState`, the chosen
  program and the default of the preference, and `InstrumentState.Loaded.has` exists only for it.
- **→ Step 3.** `PlaybackVolume.label` (`ui/playback/PlaybackVolume.java:62-64`) and
  `PlaybackNoteDuration.label` have the same body, which reads the text of a label key that can be null.
- **→ Step 3.** Guards and catches met in step 2, each with what was looked up. `closeMidi` tests `closed`
  (`:424`), and its one reference is the task that `openMidiAsync` registers (`:234`); `closed` is written
  and read on different threads and is not volatile. `InstrumentState.Loaded` throws for an empty list, and
  the `catch (Exception)` of `openMidi` (`:155`) turns that into the warning of a failed open.
  `initChannels`, `applyVolumeFromPrefs` and `setPlaybackInstrument` each catch `InvalidMidiDataException`
  for messages that they build from constants, a `PlaybackVolume` or a `MidiProgram`.
- **→ Step 5.** Two promises have no test: `NotePreview`, a new preview ends the earlier one; and the
  Instruments tab, only a left click on the stored instrument previews it. Settle how each is tested without a
  production member that exists for the test.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
