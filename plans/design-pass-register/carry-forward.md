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
  the application's policy for a handler that throws, calls `RuntimeError.exit`.
- **→ Pass 30.** A fatal exit (`RuntimeError.exit`, which calls `System.exit` outside
  `Shutdown.requestQuit`) runs only the JVM-phase tasks, through the shutdown hook
  (`lifecycle/Shutdown.java:116-121`, contract at `:79-91`). The hook exists only once `Shutdown`
  is class-initialized (`lifecycle/Shutdown.java:38`). It runs no confirm task and no EDT task, so
  a dirty document is not offered for saving, and the only JVM task today, `midi`
  (`ui/playback/MidiController.java:152-155`, which calls `MidiDevices.close`), runs on the hook thread.
  Row 30 states whether that is the intended behavior of a fatal error.
- **→ Pass 28e.** The message bus becomes an object, in the pass that closes the last row with a
  static sender. `MessageCenter` builds the one production bus in a static field
  (`message/MessageCenter.java:35-36`, held by the private record `Installed`), and the
  package-private `MessageCenter.setBus` (`:45`) swaps it for the whole process for
  `src/test/java/songscribe/message/MessageCenterTestHelper.java` alone. The target:
  `SongScribe.main` builds one `new MessageCenter()`, whose public constructor fixes the
  exit-on-error policy inside `message`, and hands it to `MainFrame`, which hands it on to what it
  builds; a package-private constructor takes an `IPublicationErrorHandler` for the test helper;
  `MessageSubscription` takes the `MessageCenter` with its listener, and the process listeners move
  onto the instance. `setBus`, `Installed`, the static field, `NoOpMessageBus` and the helper's
  per-class swap then go, and each test class builds its own `MessageCenter`. Pass 14c decided
  that a request with one handler is a method call (no command goes through the bus), so the
  senders left are the notification posters. `SongScribe.buildMainWindow` calls `new MainFrame()`,
  so pass 28e adds the `MessageCenter` as a parameter of that constructor (`ui/component/MainFrame.java:124`).
  `MainFrame` subscribes itself as a process listener in the last statement of the constructor (`:172`), so that no
  handler meets a frame that is not complete: keep it there. `ui/component/Startup` and `ui/component/MessagesSplit`
  neither subscribe nor post. Pass 25z deleted the static instance of `MainFrame`: do not add one to carry the
  `MessageCenter`. A component of the score finds its window with `MainFrame.of` (`:264`).
  `ui/component/score/PreviewElementManager` is an object that `ScoreView`
  builds, so `ScoreView` hands the `MessageCenter` to its constructor here. `ui/VisibleDialogs` posts, and it is a
  singleton that the static `ui/OptionDialogs` and `ui/dialog/BaseDialog` use, so it has no constructor call to hand
  the instance through: it must receive the `MessageCenter` of `SongScribe.main`, also for an alert that shows before
  `MainFrame` exists.
  `ui/playback/PlaybackController` is an object that `ScoreView` builds, so `ScoreView` hands the
  `MessageCenter` to its constructor here. `dom/Song` builds its own `EditSession`
  (`dom/Song.java:106`, `:136`), so the instance reaches `EditSession` through `Song`. "A handler
  that throws is fatal" is one line of wiring and gets no test. Pass 30's entry on the fatal-error
  path is unaffected.
- **→ Pass 28e.** `StatusBar` (`ui/component/StatusBar.java:91`), which `MainFrame` builds, and `ModeCycleButton`
  (`ui/component/ModeCycleButton.java:58`), which `MainToolbarPanel` builds, subscribe themselves in their constructors and
  live as long as the process, so each constructor takes the `MessageCenter`.
- **→ Pass 23f.** The `/check` of pass 16d1 (commit d88aa4fb1) changed
  `ui/dialog/fontchooser/panes/SizePane`. `SizePane` takes its bounds from `FontSize.MIN` and `FontSize.MAX`.
- **→ Pass 25.** `Beaming` is passed beside its `NoteElement`. Do not add a type that pairs the
  two, and do not pass `@Nullable Beam` in its place. A caller that holds a note on no line states the answer
  itself (`PreviewPlacement.onElementXSs`, `layout/PreviewPlacement.java`;
  `ui/component/score/GraceGlissandoPreviewOverlay.java:61`; the preview note, for which
  `ElementFrame.Preview.beaming` answers `UNBEAMED`), so a pair would have to accept any `Beaming` for any note,
  and a wrong pairing would still compile.
- **→ Pass 28e.** A key of the generated `songscribe.Strings` is a `String`. Literal text passed as a title
  key to `OptionDialogs` or as the key of a `LocalizedMessage` compiles, and so does a message with more or
  fewer arguments than its pattern has placeholders. Only the generator of `Strings`
  (`build.gradle.kts:131-133`) can make a key type that no call site can construct. Pass 26c refused a key
  type declared in `ui`, because its constructor would accept any text.
- **→ Pass 28e.** The build finds a key of `Strings` that nothing reads by a search of `src/main/java` for the
  text `Strings.<CONSTANT>` (`codegen/src/main/java/songscribe/codegen/CheckConstantUse.java`). The match is
  textual on purpose: javac inlines the constants, and an annotation processor sees only the units that are
  compiled again.
- **→ Pass 28e.** 24 files under `src/test/java` call `Objects.requireNonNull`, which
  `guides/conventions/null-handling.md:47` forbids in favor of a null guard. The review of pass 25z found them when it
  corrected the call in `e2e/AppDriver`. It did not judge each call.
- **→ Pass 28e.** `GraphicUtils.readImageResource` answers an image or throws `RuntimeError.missingResource`, because its
  two callers, `MainFrame` and `SplashWindow`, read bundled images. Do not make it `@Nullable` again.
- **→ Pass 30.** `SongScribe.main` calls `Startup.run` (`ui/component/Startup.java:68`), which owns the launch: the splash,
  the wait for MIDI, the startup errors and the first action. It exits the app at `:78`, when the theme does not
  initialize, and through `RuntimeError.exit` at `:138`, for a fatal startup error. No test reaches `Startup.run`, because
  the e2e process builds its own window in `AppDriver`. A change to it needs a real launch of the app to verify it.
- **→ Pass 30.** The warm-up of the first dialog is `Startup.preWarmDialogPeer` (`ui/component/Startup.java:174`).
  The theme and the fonts of startup are in `SongScribe`: `initMinimalTheme` (`SongScribe.java:210`), which `Startup`
  and the e2e `AppDriver` call, and `installEagerFonts` (`:232`). Pass 26f4 refused `AppearanceManager` for them, because
  neither the fonts nor the debug inspectors are appearance, and it refused to move the warm-up to `SongScribe`.
- **→ Pass 28e.** `Utils.getPlatformKeyString` (`util/Utils.java:106`) casts only the key codes that equal their character,
  and answers `KeyEvent.getKeyText` for any other code that it does not list. The tests are in `ui/ToolTipTest`.
- **→ Pass 28e.** `ActivationGate` posts on the message bus (`ui/component/ActivationGate.java:93`, `:149`) and is an
  object that `MainFrame` builds (`ui/component/MainFrame.java:166`), so its constructor takes the `MessageCenter`.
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
- **→ Pass 28e.** These process listeners are built by `ScoreView`, directly or through a part of it, so `ScoreView` hands
  the `MessageCenter` to their constructors: `ScoreViewRefresh` (`ui/component/ScoreView.java:224`), `ActionReflector`
  (`:176`), `LintCalloutController` (`:199`) and `LastInsertion`, which `EditModeManager` builds
  (`ui/edit/EditModeManager.java:38`). `ScoreView` also subscribes itself (`:227`).
- **→ Pass 30.** Only `SongScribe.buildMainWindow` builds a `PreviewFollower` (`SongScribe.java:247`), and `ScoreView` does
  not. Pass 26b put it there on purpose: a `ScoreView` with no main window, as a headless conversion makes it, must
  subscribe no preview handler.
- **→ The work that adds a control for the script shown.** `ScoreView.setActiveScript` (`ui/component/ScoreView.java:578`)
  has no caller, so nothing posts `ActiveScriptDidChangeNotification`. It is not dead: the user plans the control. An open
  lyric editor keeps the script that it opened on, and `setActiveScript` does not close it. That work must decide what an
  open editor does when the script changes. `LineInvariants.editedLyricElement()` is `null` while the two scripts differ.
