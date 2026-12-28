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
- **→ Pass 25z.** `MainFrame.save` works during playback on purpose, although `SaveAction` is off then: the question about
  unsaved changes calls it before a quit, a new song or another file. Add no playback check to it. The rule of the command
  is `SaveAction.SAVE_RULES`, which `SaveAsAction` also reads. `MainFrame.minimize` and `MainFrame.toggleZoom` own the state
  of the window, and their two actions call them. The user decided that Window > Minimize and Window > Zoom get no e2e
  test, because the system controls them: a test of the two stopped in a deadlock of the macOS window code of Java. Pass
  24f added `SaveFileTest.testCancelOnTheUnsavedChangesQuestionOfCloseWindowKeepsTheSongAndItsModifiedState`.
- **→ Pass 25y.** The action of a zoom stop has one lookup, `Actions.zoomStopAction` (`ui/action/Actions.java:271`),
  which is total: every `ZoomStop` has a command, and a stop with no keyboard shortcut only has no accelerator. `ZoomAction` holds one function that gives the next stop,
  and exits with an error when it is performed at a limit, because it is disabled there. `Toolbar.showAsToolbarButton`
  (`ui/component/toolbar/Toolbar.java:54`) gives a button outside a toolbar its flat look and takes the focus off.
- **→ Pass 30.** The fatal-error path assumes a display, and the open question is
  **how does an entry point without a display report and terminate a fatal
  error?** `RuntimeError.exit` routes unconditionally through
  `OptionDialogs.showFatalErrorMessage`, i.e. a modal `JOptionPane`, and it
  is called from far more than a throwing `@Handler`. Answered once at the
  boundary, four production members stop being back doors:
  `OptionDialogs.setSuppressDialogs`,
  `RuntimeError.setExitHandlerForTesting`, `RuntimeError.resetAlertShownForTesting`
  and `SongScribe.logBanner`. None is dead: `UnitTest`, `E2ETest` and
  `RuntimeErrorTestHelper` call the first three, and `logBanner` is `public` for
  `UnitTest` and `E2ETest` alone — no caller outside its own class is production.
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
- **→ Pass 25z.** `SongDocument` (`SongDocument.java:68`) builds the song's one `UndoHistory`.
  `MainFrame.java:913` (25z) and `RevertToSavedAction.java:64` (row 24g) are the only handlers of
  `ModifiedStateDidChangeNotification`.
- **→ Pass 25x.** `MenuWillOpenNotification` is posted by `BasePopupButton.popupMenuWillBecomeVisible`,
  and no handler takes it as its parameter type. Unless a catch-all handler reads it, it is dead.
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
  senders left are the notification posters. It waits because these senders have no constructor
  to hand the instance through, and whether each is an object is its own row's question:
  `MainFrame`'s `InstanceHolder` (row 25z). `ui/component/score/PreviewElementManager` is an object that `ScoreView`
  builds, so `ScoreView` hands the `MessageCenter` to its constructor here. `ui/VisibleDialogs` posts, and it is a
  singleton that the static `ui/OptionDialogs` and `ui/dialog/BaseDialog` use, so it has no constructor call to hand
  the instance through: it must receive the `MessageCenter` of `SongScribe.main`, also for an alert that shows before
  `MainFrame` exists.
  `ui/playback/PlaybackController` is an object that `ScoreView` builds, so `ScoreView` hands the
  `MessageCenter` to its constructor here. `dom/Song` builds its own `EditSession`
  (`dom/Song.java:106`, `:136`), so the instance reaches `EditSession` through `Song`. "A handler
  that throws is fatal" is one line of wiring and gets no test. Pass 30's entry on the fatal-error
  path is unaffected.
- **→ Pass 25z.** `MainFrame`'s `InstanceHolder` is a static sender on the message bus (see the
  **→ Pass 28e** entry on the bus as an object). Decide whether the class is
  an object; if so, hand it its collaborators through its constructor, the `MessageCenter` among
  them.
- **→ Pass 25z.** `MainFrame.performStartupAction` (`ui/component/MainFrame.java:448`) is `static`,
  and its one caller is the static `MainFrame.main` (`:292`). It reaches the frame through
  `getInstance()` at `:463` and `:469`, to call `showOpenDialog()` and
  `openFile(File)`. Whether the startup action belongs to the frame object, and with it this
  `getInstance()` route, is the question of `MainFrame`'s `InstanceHolder` (`:474`) in the entry
  above.
- **→ Pass 25x.** The command that makes a tuplet or changes its number is
  `makeTuplet` (`ui/MusicEditOperations.java:346`), and `Actions.tupletActions` lists its six actions. It is not a
  toggle: the number that is already there does nothing. What the menu shows is a `TupletMenuState`, which checks a
  number only when the selection is exactly that tuplet (*Settled promises*, *Tuplets*). `TupletAction` reads its check mark
  from that state again on each change of the selection and of the song, through `SelectionMirroredUIAction`. To get the
  command of one grade, call `Actions.tupletAction` (`ui/action/Actions.java:275`), and do not search the list. Each action
  asks `tupletMenuState()` for itself, by a decision of pass 24d, because `SelectionCoordinator` caches the answer by range.
- **→ Pass 25x.** `PopupMenuButton.showOnFace` (`ui/component/PopupMenuButton.java:92`) shows the icon, the enabled state and
  the command name of an action on the button, and does not make it the action of the button. It leaves the selected state
  alone, because on this button that state means that its popup is open. `PopupMenuButton` holds no current action: pass 24d
  deleted the field and its reader, which nothing used.
- **→ Pass 25w, Pass 25x, Pass 25y, Pass 25z.** The bus holds a
  process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers:
  `ui/component/StatusBar.java:89` (25w), `ui/component/TupletPopupButton.java:56` (25x),
  `ui/component/ModeCycleButton.java:62` (25y), `ui/component/MainFrame.java:225` (25z).
- **→ Pass 25x, Pass 25z.** The types of these rows that read the
  notifications below are `TupletPopupButton` (25x) and `MainFrame` (25z).
  `DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification` hold no
  song, and `LintInputsDidChangeNotification` holds no state
  (`message/notification/LintInputsDidChangeNotification.java:26-28`). Pass 14b removed the
  song because no handler of the three read it; the song is on `SongDidChangeNotification`,
  which is posted with the mutations of that song. A handler of a load reaches the new song
  through the view. A pass gives either notification a song only together with a handler that
  reads it.
- **→ Pass 23f.** The `/check` of pass 16d1 (commit d88aa4fb1) changed
  `ui/dialog/fontchooser/panes/SizePane`. `SizePane` takes its bounds from `FontSize.MIN` and `FontSize.MAX`.
- **→ Pass 25z (Main window).** `ui/dialog/PlatformFileDialog` alone shows the Open and Save As windows, and owns
  their titles and filters. Pass 23j made each of its methods take the `MainFrame` and show its window inside
  `MainFrame.holdOpenRequests` (`ui/component/MainFrame.java:1032`), so no caller can show one without the hold on
  `OpenRequests`. `OpenRequests` stays package-private for this reason. The two calls are at `MainFrame.java:1009` and
  `:1110`. The e2e tests `SwingFileChooserTest.testReplaceAtTheSaveAsQuestionWritesTheFileThatTheAddedExtensionNames`,
  `SwingFileChooserTest.testCancelAtTheSaveAsQuestionReturnsToTheWindowAndWritesNothing`,
  `SwingFileChooserTest.testTheOpenWindowStartsInTheFolderOfTheLastSaveAs` and
  `SwingFileChooserTest.testTheOpenWindowOffersAllSupportedFilesFirstThenEachFormat` are untriaged. A failed save stays one
  `IOException` out of `SongFileWriter.write` with one handler in `MainFrame.writeSong`: pass 16e refused a
  sealed result for the save, because a caller that ignores a returned value compiles and would go on to
  `document.markSavedTo`.
- **→ Pass 25z, for `MainFrame`.** Except for the files that the command line
  names, no code asks whether a file exists before it opens it. The command line asks, because which file opens
  depends on it: `MainFrame` separates the missing files, `ScoreView.reportMissingFiles`
  (`ui/component/ScoreView.java:341`) shows one alert for them, and the first file that exists opens. `OpenRecentAction.performAction` (`ui/action/OpenRecentAction.java`) and the
  `OPEN_MOST_RECENT` case of `MainFrame.performStartupAction` (`ui/component/MainFrame.java`) only call
  `MainFrame.openFile`; `SongFileLoader` answers `SongLoadResult.FileNotFound`, `ScoreView.openFile` shows
  the alert, and `MainFrame.openFileAndUpdateRecents` drops the file from the recents. Pass 16e deleted an
  existence check from each, because a file can vanish between a check and the read, and each check showed
  its own alert. Do not add one back: the *Settled promises* lines on a missing file depend on it.
- **→ Pass 25.** `Beaming` is passed beside its `NoteElement`. Do not add a type that pairs the
  two, and do not pass `@Nullable Beam` in its place. A caller that holds a note on no line states the answer
  itself (`PreviewPlacement.onElementXSs`, `layout/PreviewPlacement.java`;
  `ui/component/score/GraceGlissandoPreviewOverlay.java:61`; the preview note, for which
  `ElementFrame.Preview.beaming` answers `UNBEAMED`), so a pair would have to accept any `Beaming` for any note,
  and a wrong pairing would still compile.
- **→ Pass 25z.** `ui/component/OpenRequests`, which `MainFrame` builds, holds each file that the system asks the app to
  open until the main window shows and no modal window or native file dialog is up. It opens them at
  `WINDOW_CLOSED`, and not from a handler of `DialogVisibilityDidChangeNotification`, because that handler runs inside the
  OK of the dialog. `MainFrame.performStartupAction` does nothing while a request waits, which depends on
  `OpenRequests.start` opening the requests in a later event than `MainFrame.showWindow`.
- **→ Pass 28e.** A key of the generated `songscribe.Strings` is a `String`. Literal text passed as a title
  key to `OptionDialogs` or as the key of a `LocalizedMessage` compiles, and so does a message with more or
  fewer arguments than its pattern has placeholders. Only the generator of `Strings`
  (`build.gradle.kts:131-133`) can make a key type that no call site can construct. Pass 26c refused a key
  type declared in `ui`, because its constructor would accept any text.
- **→ Pass 25z.** Pass 26c added e2e tests that are untriaged, because their subjects belong
  to this row: the cases of `e2e/SaveFileTest` for Cancel
  and Escape on Revert to Saved, for Cancel on the question of File > New, and for the refusal of Print (25z).
- **→ Pass 28e.** The build finds a key of `Strings` that nothing reads by a search of `src/main/java` for the
  text `Strings.<CONSTANT>` (`codegen/src/main/java/songscribe/codegen/CheckConstantUse.java`). The match is
  textual on purpose: javac inlines the constants, and an annotation processor sees only the units that are
  compiled again.
- **→ Pass 25y.** `ModeCycleButton` writes no check mark, because each `ModeAction` sets its own. It takes its enabled state from `actions.modeActions.of(Mode.SELECT)`
  (`ui/component/ModeCycleButton.java:60`), and computes none. Do not make it follow `cycleModeAction`, which is off
  while the user edits text, because M is a letter.
- **→ Pass 25z.** `MainFrame` builds `Actions` after the `ScoreView`, because an action reads the score view
  in its constructor, and hands it on through constructors. A
  reader that needs one command takes that command, and not `Actions`. The score view cannot take it through a constructor, so `ScoreComponent.openSongSettingsAt` is the one route
  from the score to a command, through `MainFrame.getInstance().getActions()`. That call fails while the constructor of
  `MainFrame` runs. The constructor of `Actions` gives `ActionReflector` its list, because `ScoreView` builds the
  reflector first.
- **→ Pass 25z.** The menu bar is in the main window on every system, by a decision of the user. On Windows and
  Linux nobody saw the menus, and no test covers them, because the suite runs on macOS. `KeyboardManager` of the JDK gives
  a shortcut to the menu bar only when no binding of the root pane consumed it, so a command runs once. Keep both the
  binding and the accelerator. `ui/menu/MainMenuBar` is the bar, and `MainFrame` sets it. `HelpMenu` is only on Windows and
  Linux, and nobody saw it. It holds only About: GitHub issue #227 names its other items.
- **→ Pass 25z.** `MainFrame.installDesktopHandlers` (`ui/component/MainFrame.java:567`) sets the handlers of About and
  Settings on macOS, and `dimApplicationMenuUnderDialogs` (`:251`) starts `MacNativeMenuController` after the menu bar is
  set. That the discovery needs the bar to be set first is not established. The controller asks the JDK's private
  `ApplicationDelegate` for the two items: a third handler is not dimmed until the controller names its item.
  `performFromApplicationMenu` (`:598`) refuses the request under a modal window in every case, so keep it. The one count of
  modal windows is `ui/VisibleDialogs`, for each `BaseDialog` and each alert of `OptionDialogs`. Do not add a second
  message for the close of an alert.
- **→ Pass 25x.** `TupletMenuItems.rebuild` takes a `JPopupMenu`, because a `JMenu` keeps its items in one:
  `TupletPopupButton` passes its popup, and `NotationMenu` passes `getPopupMenu()`. It stays a class of static methods,
  because its two readers own different menus and it holds no state.
- **→ Pass 25x.** `SelectionMirroredUIAction` sets its check mark again after each click, because Swing clears
  the mark of a checked item before the command runs. `TupletMenuItems.rebuild` lists a command that is enabled or
  checked, and asks nothing else. `CommandUndoTest.testAClickOnTheCheckedTripletItemKeepsItsCheckMarkAndAddsNoUndoStep`
  tests the menu. No test clicks the checked number in the popup of the toolbar.
- **→ Pass 25z.** An action reads `ScoreView.editMode()`, so `Actions` needs a `MainFrame` whose `ScoreView` is
  fully constructed. `ScoreView` builds its `EditModeManager` in its constructor after the overlay of the preview is
  installed, because `InsertionPointMode` adds its marker to the view.
- **→ Pass 25z.** Outside macOS, `MainFrame.installBackgroundHandlers` (`ui/component/MainFrame.java:501`) ignores a change
  between two windows of the app, except while `ActivationGate.isBackgrounded()` is true (`:534`), so that a refused paste
  is not cancelled by its own alert:
  each raise that the gate is told of leads to `MouseInputDidBecomeAvailableNotification`. No test covers it, because macOS takes the other path. It was not tried on
  another system.
- **→ Pass 25z.** Each event that places the title of the window on macOS 26 has one trigger: `showWindow` places it
  once after the window is visible, and then the listener of FlatLaf's button bounds does so when full screen
  starts or ends (`MainFrame.positionTitleAfterWindowControls`, `ui/component/MainFrame.java:812`). A failed
  measurement throws. Do not add a second trigger or a silent return. `MainFrame.setAppIcon` (`:604`) sets no icon on
  macOS, because the JDK would show it in place of the small picture of a minimized window in the Dock; no test covers
  this, and the icon was not tried on Windows or Linux. `e2e/TitleBarTest` is new and untriaged.
- **→ Pass 25w, Pass 25x, Pass 25y.** `ui/component/AttachedPopup` (`AttachedPopup.java:38`) is the one owner of a menu
  that a button opens. It is not a button: `BasePopupButton` (`:44`) and `ZoomStatusBarPanel` (`:52`) each hold one,
  and so does `ChevronMenuButton`. Its `click()` (`:99`) shows the menu, or leaves it closed when the press of the
  same click closed it. It also gives a closed menu the colors of a new theme. Do not ask where the mouse is, and
  do not override `updateUI` for the popup, in a button.
- **→ Pass 25w, Pass 25x, Pass 25y.** Pass 25d added e2e tests, which are untriaged for these rows:
  `MenuButtonTest` (the barline button, 25x; the zoom percentage, 25y),
  and `LeafDrawingTest.testTheStatusBarAndTheToolbarDrawTheirSeparatorLines` (25j, 25w). No e2e test clicks the staff annotation
  button or the tuplet button.
- **→ Pass 25z.** `UIUtils.hexRgb` (`ui/UIUtils.java`) is the one format of a color as `#rrggbb`.
  `KeyCellRenderer` and the title bar of `MainFrame` read it.
- **→ Pass 25j.** `UIAction` alone writes and reads the icon of an action, so it also shows itself on a button:
  `configureButton` (`ui/action/UIAction.java:390`), `showFaceOn` (`:406`) for a button that has a tooltip and a
  selected state of its own, and `showPropertyChange` (`:418`), which a button calls from `actionPropertyChanged`.
  `setIcon` (`:369`) keeps an action to one kind of icon, a `FontIcon` or a drawn one. Do not move these to a helper in
  `ui/component`: the keys would become public.
- **→ Pass 25j.** Every action of `ToolbarButton` and `ToolbarToggleButton` is a `UIAction`, and both cast it with no test.
  A button with no action (`ModeCycleButton`, `BasePopupButton`) calls the constructor of `ToolbarToggleButton` with no
  argument (`ui/component/ToolbarToggleButton.java:36`). `BasePopupButton` takes its `ToolTip` in its constructor
  (`ui/component/BasePopupButton.java:48`), so a refresh of the current action cannot replace it.
- **→ Pass 25z, Pass 30.** The warm-up of the first dialog is private in `MainFrame` (`ui/component/MainFrame.java:360`).
  The theme and the fonts of startup are in `SongScribe`: `initMinimalTheme` (`SongScribe.java:208`), which `MainFrame`
  and the e2e `AppDriver` call, and `installEagerFonts` (`:230`). Pass 26f4 refused `AppearanceManager` for them, because
  neither the fonts nor the debug inspectors are appearance, and it refused to move the warm-up to `SongScribe`.
- **→ Pass 28e.** `Utils.getPlatformKeyString` (`util/Utils.java:106`) casts only the key codes that equal their character,
  and answers `KeyEvent.getKeyText` for any other code that it does not list. The tests are in `ui/ToolTipTest`.
- **→ Pass 25j.** Pass 26f4 added this e2e test, which is untriaged:
  `MenuButtonTest.testAMenuButtonKeepsItsOwnToolTipWhenItShowsAnotherItem`.
- **→ Pass 28e.** `ActivationGate` posts on the message bus (`ui/component/ActivationGate.java:93`, `:149`) and is an
  object that `MainFrame` builds (`ui/component/MainFrame.java:246`), so its constructor takes the `MessageCenter`.
- **→ Any pass that runs `e2e/SongSettingsDialogTest`.** `testCancelOnAComposerWhoseYearsExcludeTheDateWarnsOfNothing` failed
  once in pass 23a, because Song Settings was built and filled but was not on the screen, and no dialog was counted as
  open. It passed in a repeat of the same order (`--seed=-6220091651649374027`). The cause is not known, and pass 23g did
  not run it.
- **→ Pass 25z.** `ComponentNames.title(TitleKind)` and `ComponentNames.LYRIC_BLOCKS` name the title blocks and the lyric
  blocks, so that `ScoreDriver` finds a block by its name and not by its place among the children of the main panel.
- **→ Any pass that runs `GraceEntryTest`.** `e2e/GraceEntryTest.testAPlacedHostFormsAPairAndTheToolbarShowsTheQuarterNote` failed
  one time during pass 24b (seed -6490431443965265596): the grace note button was not checked after the click on it. The test
  then passed alone, and passed in the same order with the same seed. The cause is not known. `ScoreDriver.selectWith` now
  asserts that the button is enabled before the click, so the next failure tells a disabled button from a lost click.
- **→ Any pass that changes `EntryGesture`.** `EntryGesture.install` (`ui/component/score/EntryGesture.java`) adds one
  application-wide listener that ends a click gesture. Refused: an end when a dialog closes, because a file dialog
  posts no notification when it closes; and a comparison of press times, because on macOS Java stamps a press when it
  handles it, so a slow double-click could enter two notes. The class stays static, because the toolkit counts clicks for one
  pointer.
- **→ Pass 25j, Pass 25z.** `ui/playback/PlaybackActions` (`:49`) holds the four playback actions in final fields.
  Its constructor builds them and then calls `updateEnabledState` on each, so no action can be read before it is set.
  `MainFrame` (25z) builds it after the score view and before `initContent()` (`ui/component/MainFrame.java:234-237`), and
  gives it out with `playbackActions()` (`:937`), which only the e2e tests call: pass 26f11 kept that method on
  purpose. `PlaybackToolbar` (25j) takes it in its constructor (`ui/component/toolbar/PlaybackToolbar.java:29`). `Actions`
  has the same form. `PreferenceToggleAction` is final: a new toggle of a preference is an
  instance of it, and not a subclass.
- **→ Pass 25z.** There are two lookups of a pointer at rest, `ui/component/score/PointerLookup`.
  `BLOCKED_BY_APP_WINDOWS` (`:56`) is for the moment after a window of the app closes and for the return to the app. There
  `getMousePosition()` can answer null, because macOS can still name the closed window as the one under the pointer.
  `BLOCKED_BY_ANY_WINDOW` (`:44`) is for every other path, by a decision of the user (*Settled promises*). Do not replace the
  first with `getMousePosition()`. `ActivationGate` (`ui/component/ActivationGate.java:112`, `:140`) gives
  `MouseInputDidBecomeAvailableNotification` its cause, so that the first raise at launch keeps the second lookup.
- **→ Any pass that runs `ClickGestureTest`.**
  `e2e/ClickGestureTest.testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne` failed one time during
  pass 19b (seed -3666209204793921821): for 10 seconds after the click no component had the focus, or the glass pane still
  blocked clicks. The cause is not known. The timeout message of `AppDriver.awaitReturn` names the focus owner, the focused
  window, the active window and the state of the glass pane, so read it at the next failure.
- **→ Pass 25x.** `TupletPopupButton`, `ModifyNoteToolbar` and `MainToolbarPanel` take the `MusicEditOperations` of the
  score view in their constructors (`ui/component/MainFrame.java:630`), and none takes the `ScoreViewController`. The
  controller holds only commands, and it has no answer about the selection: ask `MusicEditOperations.tupletMenuState()`.
- **→ Pass 25j, Pass 25x, Pass 25y, Pass 25z.** `SelectionCoordinator` announces each change of the selection or of the
  active line itself, once (`ui/selection/SelectionCoordinator.java:167`). A caller that changes the selection calls
  nothing afterwards. Two explicit calls of `ScoreView.selectionChanged()` are left on purpose, because no change of the
  selection goes with them: `ScoreView.startDocument` and `ScoreViewController.makeTuplet`. `ScoreView` has no forward to
  the selection: ask `getSelectionCoordinator()`.
- **→ Pass 25y, Pass 25z.** `ScoreView.setMode` (`ui/component/ScoreView.java:691`) is the whole change of mode, with the
  preview and the notification. The edit mode belongs to the view: `ScoreView.editMode()` (`:395`) gives the one
  `EditModeManager` of that view, which holds its `EntryState` and its `LastInsertion`. Put no static back.
- **→ Pass 28e.** These process listeners are built by `ScoreView`, directly or through a part of it, so `ScoreView` hands
  the `MessageCenter` to their constructors: `ScoreViewRefresh` (`ui/component/ScoreView.java:224`), `ActionReflector`
  (`:176`), `LintCalloutController` (`:199`) and `LastInsertion`, which `EditModeManager` builds
  (`ui/edit/EditModeManager.java:38`). `ScoreView` also subscribes itself (`:227`).
- **→ Pass 30.** Only `SongScribe.buildMainWindow` builds a `PreviewFollower` (`SongScribe.java:246`), and `ScoreView` does
  not. Pass 26b put it there on purpose: a `ScoreView` with no main window, as a headless conversion makes it, must
  subscribe no preview handler.
- **→ The work that adds a control for the script shown.** `ScoreView.setActiveScript` (`ui/component/ScoreView.java:578`)
  has no caller, so nothing posts `ActiveScriptDidChangeNotification`. It is not dead: the user plans the control. An open
  lyric editor keeps the script that it opened on, and `setActiveScript` does not close it. That work must decide what an
  open editor does when the script changes. `LineInvariants.editedLyricElement()` is `null` while the two scripts differ.
