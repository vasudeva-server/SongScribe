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
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | 16 findings fixed; no fix is a workaround. **Changed:** `SequencePlayer` and `NotePreview` are objects over `MidiOutput` that `InstrumentState.Loaded` carries, with `SequencePlayerTest` and `NotePreviewTest`; one task applies the stored volume and publishes the instruments; the sequencer closes before the receiver; the sound file loads from its resource with no temporary copy. **Advisor:** a start returns the `Run` that its caller stops, so no stop asks about devices; the Instruments tab holds the loaded state behind `requireLoaded()`; `SequencerReader` is deleted, because no accessor may exist for tests only, and its checks became manual checks 22 and 23 of `Preferences.md`, and the e2e test `PlaybackTest.testPlayWithANoteSelectedStartsAtThatNote`. **Declined by the advisor:** a test of `chosenProgram()`. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | no drawing package reached, no comparison. 19 e2e tests passed. |