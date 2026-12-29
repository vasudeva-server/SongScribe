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
- **→ Pass 30.** The fatal-error path assumes a display, and the open question is
  **how does an entry point without a display report and terminate a fatal
  error?** `RuntimeError.exit` routes unconditionally through
  `OptionDialogs.showFatalErrorMessage`, i.e. a modal `JOptionPane`, and it
  is called from far more than a throwing `@Handler`. Answered once at the
  boundary, four production members stop being back doors:
  `OptionDialogs.setSuppressDialogs`,
  `RuntimeError.setExitHandlerForTesting`, `RuntimeError.resetAlertShownForTesting`
  and `SongScribe.logBanner`. None is dead: `UnitTest`, the e2e `AppDriver` and
  `RuntimeErrorTestHelper` call the first three, and `logBanner` is `public` for
  `UnitTest` and `AppDriver` alone — no caller outside its own class is production.
  They are test-only production surface rather than removable code, and the
  boundary this pass installs is what the test bases should be using instead.

  The message bus takes the same answer: `MessageCenter.exitOnPublicationError`,
  the application's policy for a handler that throws, calls `RuntimeError.exit`. The public
  constructor of `MessageCenter` fixes that policy, and the package-private constructor takes
  another `IPublicationErrorHandler`, for `MessageCenterTestHelper`. No instance is global: an
  object posts or subscribes only when its constructor was handed the bus, and `MainFrame` and
  `ScoreView` have no accessor for it. Do not add one. `VisibleDialogs` holds no bus: `MainFrame`
  observes its count and posts, so an alert that shows before the window exists posts nothing.
- **→ Pass 30.** A fatal exit (`RuntimeError.exit`, which calls `System.exit` outside
  `Shutdown.requestQuit`) runs only the JVM-phase tasks, through the shutdown hook
  (`lifecycle/Shutdown.java:116-121`, contract at `:79-91`). The hook exists only once `Shutdown`
  is class-initialized (`lifecycle/Shutdown.java:38`). It runs no confirm task and no EDT task, so
  a dirty document is not offered for saving, and the only JVM task today, `midi`
  (`ui/playback/MidiController.java:155-158`, which calls `MidiDevices.close`), runs on the hook thread.
  Row 30 states whether that is the intended behavior of a fatal error.
- **→ Pass 23f.** The `/check` of pass 16d1 (commit d88aa4fb1) changed
  `ui/dialog/fontchooser/panes/SizePane`. `SizePane` takes its bounds from `FontSize.MIN` and `FontSize.MAX`.
- **→ Pass 25.** `Beaming` is passed beside its `NoteElement`. Do not add a type that pairs the
  two, and do not pass `@Nullable Beam` in its place. A caller that holds a note on no line states the answer
  itself (`PreviewPlacement.onElementXSs`, `layout/PreviewPlacement.java`;
  `ui/component/score/GraceGlissandoPreviewOverlay.java:61`; the preview note, for which
  `ElementFrame.Preview.beaming` answers `UNBEAMED`), so a pair would have to accept any `Beaming` for any note,
  and a wrong pairing would still compile.
- **→ Pass 30.** `SongScribe.main` calls `Startup.run` (`ui/component/Startup.java:69`) with the one `MessageCenter` of the app, which `main` builds.
  `Startup.run` owns the launch: the splash, the wait for MIDI, the startup errors and the first action. It exits the app at
  `:79`, when the theme does not initialize, and through `RuntimeError.exit` at `:139`, for a fatal startup error. No test reaches `Startup.run`, because
  the e2e process builds its own window in `AppDriver`. A change to it needs a real launch of the app to verify it.
- **→ Pass 30.** The warm-up of the first dialog is `Startup.preWarmDialogPeer` (`ui/component/Startup.java:175`).
  The theme and the fonts of startup are in `SongScribe`: `initMinimalTheme` (`SongScribe.java:212`), which `Startup`
  and the e2e `AppDriver` call, and `installEagerFonts` (`:234`). Pass 26f4 refused `AppearanceManager` for them, because
  neither the fonts nor the debug inspectors are appearance, and it refused to move the warm-up to `SongScribe`.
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
- **→ Pass 30.** Only `SongScribe.buildMainWindow` builds a `PreviewFollower` (`SongScribe.java:249`), and `ScoreView` does
  not. Pass 26b put it there on purpose: a `ScoreView` with no main window, as a headless conversion makes it, must
  subscribe no preview handler.
- **→ The work that adds a control for the script shown.** `ScoreView.setActiveScript`
  has no caller, so nothing posts `ActiveScriptDidChangeNotification`. It is not dead: the user plans the control. An open
  lyric editor keeps the script that it opened on, and `setActiveScript` does not close it. That work must decide what an
  open editor does when the script changes. `LineInvariants.editedLyricElement()` is `null` while the two scripts differ.
