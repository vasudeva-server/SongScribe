# Carry-forward findings

Facts a completed or in-flight pass established that a later pass owns. Nothing
speculative belongs here, and nothing that the *current* pass could fix belongs
here either — a finding inside a pass's own reach is fixed in that pass, while
the reason for it is still in hand.

- **→ The work of GitHub issue #877.** A grace note with no glissando is valid, and how it sounds is
  not decided: do not ask about it, and do not change it, without the support of unpaired grace notes.
  `MidiSequenceBuilder.play` (`midi/MidiSequenceBuilder.java:151`) holds the pitch of every grace note,
  with or without a glissando, and `strike` (`:203`) slides the next struck note from it and strikes
  that note softer. `play` forgets the pitch at the first element of a line and where playback jumps
  (`:163-165`), but not at a rest or a bar line. The contract of `MidiSequenceBuilder.build` speaks only
  of a grace note with a glissando. No test states how one without a glissando sounds. The issue's text
  names `LineTrackBuilder.addNoteMessages`, which is now this code.
- **→ Any pass that changes `dom/Beam`.** `Beam.Member.stub()` (`dom/Beam.java:442`) answers
  `Stub.NONE` when no run of the member is single (`hasStub`, `:458`). A member that is alone in a run
  always has a stub, but the type does not say so, so `NoteSpanBuilder.hookValue`
  (`io/musicxml/NoteSpanBuilder.java:108`) needs a `NONE` arm, which throws
  `IllegalStateException("a member alone in a run always has a stub")` (`:112`); `beamValues`
  (`:102`) reaches it only when `run.isSingle()`. `ui/renderer/BeamGroupRenderer.java:171-177` also
  switches on `stub()`, and its `NONE` arm throws the same. A type that hands a caller a member known
  to be alone in its run (for example from `MemberRun.isSingle`, `dom/Beam.java:527`) would remove
  both arms.
- **→ Pass 23f.** The `/check` of pass 16d1 (commit d88aa4fb1) changed
  `ui/dialog/fontchooser/panes/SizePane`. `SizePane` takes its bounds from `FontSize.MIN` and `FontSize.MAX`.
- **→ Pass 25.** `Beaming` is passed beside its `NoteElement`. Do not add a type that pairs the
  two, and do not pass `@Nullable Beam` in its place. A caller that holds a note on no line states the answer
  itself (`PreviewPlacement.onElementXSs`, `layout/PreviewPlacement.java`;
  `ui/component/score/GraceGlissandoPreviewOverlay.java:61`; the preview note, for which
  `ElementFrame.Preview.beaming` answers `UNBEAMED`), so a pair would have to accept any `Beaming` for any note,
  and a wrong pairing would still compile.
- **→ Any pass that runs `e2e/SongSettingsDialogTest`.** `testCancelOnAComposerWhoseYearsExcludeTheDateWarnsOfNothing` failed
  once in pass 23a, because Song Settings was built and filled but was not on the screen, and no dialog was counted as
  open. It passed in a repeat of the same order (`--seed=-6220091651649374027`). The cause is not known, and pass 23g did
  not run it.
- **→ Any pass that runs `GraceEntryTest`.** `e2e/GraceEntryTest.testAPlacedHostFormsAPairAndTheToolbarShowsTheQuarterNote` failed
  one time during pass 24b (seed -6490431443965265596): the grace note button was not checked after the click on it. The test
  then passed alone, and passed in the same order with the same seed. The cause is not known. `ScoreDriver.selectWith` now
  asserts that the button is enabled before the click, so the next failure tells a disabled button from a lost click.
- **→ Any pass that changes `EntryGesture`.** `EntryGesture.install` (`ui/component/score/EntryGesture.java`) adds one
  application-wide listener that ends a click gesture. Refused: an end when a dialog closes, because a file dialog
  posts no notification when it closes; and a comparison of press times, because on macOS Java stamps a press when it
  handles it, so a slow double-click could enter two notes. The class stays static, because the toolkit counts clicks for one
  pointer.
- **→ Any pass that runs `ClickGestureTest`.**
  `e2e/ClickGestureTest.testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne` failed one time during
  pass 19b (seed -3666209204793921821): for 10 seconds after the click no component had the focus, or the glass pane still
  blocked clicks. The cause is not known. The timeout message of `AppDriver.awaitReturn` names the focus owner, the focused
  window, the active window and the state of the glass pane, so read it at the next failure.
- **→ The work that adds a control for the script shown.** `ScoreView.setActiveScript`
  has no caller, so nothing posts `ActiveScriptDidChangeNotification`. It is not dead: the user plans the control. An open
  lyric editor keeps the script that it opened on, and `setActiveScript` does not close it. That work must decide what an
  open editor does when the script changes. `LineInvariants.editedLyricElement()` is `null` while the two scripts differ.
