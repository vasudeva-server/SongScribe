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
| 7 Review | ✅ | n/a | — | 16 findings fixed; no fix is a workaround. **Changed:** `SequencePlayer` and `NotePreview` are objects over `MidiOutput` that `InstrumentState.Loaded` carries, with `SequencePlayerTest` and `NotePreviewTest`; one task applies the stored volume and publishes the instruments; the sequencer closes before the receiver; the sound file loads from its resource with no temporary copy. **Advisor:** a start returns the `Run` that its caller stops, so no stop asks about devices; the Instruments tab holds the loaded state behind `requireLoaded()`; `SequencerReader` is deleted, because no accessor may exist for tests only, and its checks became manual checks 22 and 23 of `Preferences.md` and `src/test/manual/songscribe/ui/playback/Playback.md`. **Declined by the advisor:** a test of `chosenProgram()`. **For step 8:** the changed e2e tests of `PlaybackTest` and `PreferencesDialogTest` compile and were not run. |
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

- No test covers that a change of the volume preference reaches the synthesizer. There is no automated
  test, because reading the synthesizer's volume needs a production member. Check 17 of
  `src/test/manual/songscribe/ui/dialog/Preferences.md` covers the change.
- `prefs/PrefsKey` imports each value type from the package that owns it, so
  `Appearance` stays in `ui` and `PlaybackVolume` in `ui/playback`. A move of the types into `prefs` was
  refused, because `MidiProgram` cannot move with them, and so was a key declared beside its type, because the
  store then has no list of keys and cannot write each default.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
