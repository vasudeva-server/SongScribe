# Design Pass — `PreferencesDialog`

Run by `/design-pass 23h` — register row `23h`, *Preferences dialog*.

**Status:** 🔄 in progress

**Target.** Production: `src/main/java/songscribe/ui/dialog/PreferencesDialog.java`. Tests:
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
| 7 Review | ⏳ | n/a | — | Result of the review, compiled and not yet tested: `NotePreview` owns the one preview note that sounds, and `NoteFeedback` holds the preference rule. `ProvisionalPitchShift.of` adds every tied note. `ScoreView` holds the one `NoteDragHandler`, and no command acts during a drag, except that a quit (Cmd+Q included) ends the drag, records the move and asks whether to save, because the app cannot tell it from a logout; the user was told of this exception and has not answered. The appearance pictures and the instrument list react to the left button only. The wait after a stop of the sequencer is deleted. Advisor: the finding that two e2e checks read the sequencer too early is declined, because `RealTimeSequencer.stop()` returns with the sequencer not running. Not verified: that macOS gives menu bar shortcuts to Java first. Two answers of the user are in *Settled promises*. |
| 8a Suite gate | ⏳ | n/a | — | No e2e method of `PreferencesDialogTest` that steps 4 to 6 added or changed has run: `testAStoredInstrumentThatIsNotLoadedShowsTheDefaultAndStaysStored`, `testAClickOnAnInstrumentStoresItAndTheScalePlaysOnTheStoredOne`, and, through `assertScaleButtonNames`, `testAClickOnTheScaleButtonNamesTheNextClickAndMovesNothing`, `testTheScaleButtonKeepsItsPlayingColorAfterAThemeChange` and `testTheScaleStopsWhenTheUserGoesToAnotherAppAndStaysSilent` |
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

- `PreferencesDialogTest` was promoted from manual dialog checks and is untriaged. Pass 27 added
  `PreferencesDialogTest.testAClickOnAnInstrumentStoresItAndTheScalePlaysOnIt`, which is untriaged too.
- Pass 23a settled the window that every dialog extends.
  Every `BaseDialog` is modal, so do not add a parameter or an enum for its modality. A subclass adds its content in
  its constructor, and `StandardDialog.willShow` adds the button row, always at the bottom. `BaseDialog.Tab` stays an
  inner class: an interface for its host was refused, because it states the same methods a second time with one
  implementation. A labeled row is a `LabeledField`, whose constructor links the label to the control, a gap is a `Gap`,
  and a titled block is a `TitledSection`. No method takes a container to add a row to.
- These e2e tests of pass 23a are untriaged:
  `PreferencesDialogTest.testTheInstrumentsTabStopsTheScore`, `testTheSettingsMenuItemIsDimmedWhileTheWindowIsOpen`,
  `testTheScaleStopsWhenTheUserGoesToAnotherAppAndStaysSilent`, `testTheWindowBlocksTheMainWindow` and
  `testTheScaleStopsWhenTheUserLeavesItsTabOrClosesTheWindow`.
- `e2e/PreferencesDialogTest.testTheScaleButtonKeepsItsPlayingColorAfterAThemeChange` was
  added by pass 26a and is untriaged.
- `Appearance.shade(Supplier<Shade>)` (`ui/Appearance.java:47`) is the one conversion of the preference to a
  shade, and `AppLookAndFeel.installedShade()` is the one read of the shade that the app shows. Pass 26f2 changed
  `PreferencesDialogTest.testEachAppearanceRadioSelectsOnOneClickAndRetintsTheApplication` to read it through
  `e2e/AppearanceDriver`, and the test is untriaged.
- Only a `StandardDialog` has `requireValid` (`ui/dialog/StandardDialog.java:143`), because only its OK
  button reads the conditions. A tab that states one extends `StandardDialog.ValidatingTab` (`:218`), as
  `SongSettingsTitleTab` does. `BaseDialog.Tab`, which `PreferencesDialog` uses, has none.
- `TickSlider<E>` takes the enum of its steps, and `TickSlider.step()` (`ui/component/TickSlider.java:90`) is a
  `Property<E>`, so `PreferencesDialog` binds each slider to its preference with no `Transform`. Pass 25d also added the
  private enum `ScaleState` (`ui/dialog/PreferencesDialog.java:409`), which holds the color, the label and the tooltips
  of the scale button. The `updateUI` of that button runs before the fields of the tab exist, so it reads
  `ScalePlayer.playing()` and no field.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
