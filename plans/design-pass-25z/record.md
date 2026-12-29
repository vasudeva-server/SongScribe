# Design Pass — `ui/component`: main window

Run by `/design-pass 25z` — register row `25z`, *Main window*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/component/MainFrame.java`
- `src/main/java/songscribe/ui/component/ComponentNames.java`
- `src/main/java/songscribe/ui/component/Startup.java`
- `src/main/java/songscribe/ui/component/MessagesSplit.java`

Tests: the unit test `src/test/java/songscribe/ui/component/SongDocumentTest.java`, and
`src/test/java/songscribe/ui/component/MainFrameAccess.java`, the route of the e2e tests to `MainFrame`. The e2e tests whose subjects are in the target, with the
untriaged ones that *Findings claimed* names:

- `src/test/java/songscribe/e2e/SaveFileTest.java`
- `src/test/java/songscribe/e2e/SwingFileChooserTest.java`
- `src/test/java/songscribe/e2e/TitleBarTest.java`
- `src/test/java/songscribe/e2e/OpenFileTest.java`

`src/test/java/songscribe/e2e/AppDriver.java`, the other e2e drivers, and
`src/test/java/songscribe/ui/action/MockEnvHelper.java` also name `MainFrame`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 only, because two of its items create a type. Step 3 writes `findings-3.md`. `CLAUDE.md:18` still calls `MainFrame` a singleton; only the user can authorize the change to "main window". |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | The review is complete. 18 findings were fixed, and one more that the final check found. Changed: `Startup` measures its waits with `System.nanoTime()`; `SongDocument.saveTo` promises the order of the file and the message, with a test; `MacWindowControls` answers whether the title aligns after the window controls; the e2e start is attempted once for the process; `MessagesSplit` promises the width that the user gave. The advisor declined public visibility for `MainFrame.showWindow` and `openRequestedFiles` (`MainFrameAccess` stays), and decided the early return in `LineComponent.editDoubleClickedKeyChange`. Open: `CLAUDE.md:18` waits for the permission of the user. No test ran in the review. For step 8: two e2e methods are new in `MessagesPanelTest` (width after a theme change, focus); `MenuButtonTest` measures the face of a button from a capture, which was never tried; `SaveFileTest` and `OpenFileTest` have three new parameterized methods; `TitleBarTest`, `AboutDialogTest`, `PreviewTest` and `AppDriver` changed. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | For the report of step 9: no e2e test can reach `Startup.run` (splash, wait for sound, files of the command line, startup errors), because the e2e process builds its own window. |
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

- `MainFrame.save` works during playback on purpose, although `SaveAction` is off then: the question about
  unsaved changes calls it before a quit, a new song or another file. Add no playback check to it. The rule of the command
  is `SaveAction.SAVE_RULES`, which `SaveAsAction` also reads. `MainFrame.minimize` and `MainFrame.toggleZoom` own the state
  of the window, and their two actions call them. The user decided that Window > Minimize and Window > Zoom get no e2e
  test, because the system controls them: a test of the two stopped in a deadlock of the macOS window code of Java. Pass
  24f added the case for Close Window of `SaveFileTest.testCancelOnTheUnsavedChangesQuestionKeepsTheSongAndItsModifiedState`.
- `SongDocument` (`SongDocument.java:68`) builds the song's one `UndoHistory`.
  `MainFrame.java:913` and `RevertToSavedAction.java:64` (row 24g) are the only handlers of
  `ModifiedStateDidChangeNotification`.
- `MainFrame` is an object that `SongScribe.buildMainWindow` builds. The **→ Pass 28e** entry of
  `carry-forward.md` on the bus gives its constructor the `MessageCenter`.
- The bus holds a
  process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The caller in this row is `ui/component/MainFrame.java:215`.
- `ui/component/ToolbarSurfacePanel` (`:29`) alone gives a panel the background of the toolbar, and gives it
  again after a change of the theme. `MainToolbarPanel`, `StatusBar` and `MainFrame.TitlePanel`
  (`ui/component/MainFrame.java:1118`) extend it. Do not override `updateUI` for that color in another panel. `MainFrame`
  builds `MainToolbarPanel` from the actions and the playback actions alone (`:616`), and `StatusBar` from the score view
  and the actions (`:659`). Neither takes `MusicEditOperations`.
- `UIAction.configureButton` names a button by the command of its action, and `ModeCycleButton` names itself
  by the command of the cycle action. A test finds such a button with `AppDriver.requireButtonOf`, so `ComponentNames` holds
  no name for it. A button that only borrows the icon of a command (`UIAction.showFaceOn`) does not take its name.
- `MainFrame` reads the notifications below.
  `DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification` hold no
  song, and `LintInputsDidChangeNotification` holds no state
  (`message/notification/LintInputsDidChangeNotification.java:26-28`). Pass 14b removed the
  song because no handler of the three read it; the song is on `SongDidChangeNotification`,
  which is posted with the mutations of that song. A handler of a load reaches the new song
  through the view. A pass gives either notification a song only together with a handler that
  reads it.
- `ui/dialog/PlatformFileDialog` alone shows the Open and Save As windows, and owns
  their titles and filters. Pass 23j made each of its methods take the `MainFrame` and show its window inside
  `MainFrame.holdOpenRequests` (`ui/component/MainFrame.java:1032`), so no caller can show one without the hold on
  `OpenRequests`. `OpenRequests` stays package-private for this reason. The two calls are at `MainFrame.java:1009` and
  `:1110`. The e2e tests `SwingFileChooserTest.testReplaceAtTheSaveAsQuestionWritesTheFileThatTheAddedExtensionNames`,
  `SwingFileChooserTest.testCancelAtTheSaveAsQuestionReturnsToTheWindowAndWritesNothing`,
  `SwingFileChooserTest.testTheOpenWindowStartsInTheFolderOfTheLastSaveAs` and
  `SwingFileChooserTest.testTheOpenWindowOffersAllSupportedFilesFirstThenEachFormat` are untriaged. A failed save stays one
  `IOException` out of `SongDocument.saveTo` with one handler in `MainFrame.writeSong`: pass 16e refused a
  sealed result for the save, because a caller that ignores a returned value compiles and would go on as
  after a save.
- Except for the files that the command line
  names, no code asks whether a file exists before it opens it. The command line asks, because which file opens
  depends on it: `MainFrame` separates the missing files, `ScoreView.reportMissingFiles`
  (`ui/component/ScoreView.java:341`) shows one alert for them, and the first file that exists opens. `OpenRecentAction.performAction` (`ui/action/OpenRecentAction.java`) and the
  `OPEN_MOST_RECENT` case of `MainFrame.performStartupAction` (`ui/component/MainFrame.java`) only call
  `MainFrame.openFile`; `SongFileLoader` answers `SongLoadResult.FileNotFound`, `ScoreView.openFile` shows
  the alert, and `MainFrame.openFileAndUpdateRecents` drops the file from the recents. Pass 16e deleted an
  existence check from each, because a file can vanish between a check and the read, and each check showed
  its own alert. Do not add one back: the *Settled promises* lines on a missing file depend on it.
- `ui/component/OpenRequests`, which `MainFrame` builds, holds each file that the system asks the app to
  open until the main window shows and no modal window or native file dialog is up. It opens them at
  `WINDOW_CLOSED`, and not from a handler of `DialogVisibilityDidChangeNotification`, because that handler runs inside the
  OK of the dialog. `MainFrame.performStartupAction` does nothing while a request waits, which depends on
  `OpenRequests.start` opening the requests in a later event than `MainFrame.showWindow`.
- Pass 26c added e2e tests that are untriaged, because their subjects belong
  to this row: the cases of `e2e/SaveFileTest` for Cancel
  and Escape on Revert to Saved, for Cancel on the question of File > New, and for the refusal of Print.
- `MainFrame` builds `Actions` after the `ScoreView`, because an action reads the score view
  in its constructor, and hands it on through constructors. A
  reader that needs one command takes that command, and not `Actions`. The score view cannot take it through a constructor, so `ScoreComponent.openSongSettingsAt` is the one route
  from the score to a command, through `MainFrame.of(Component).getActions()`. The constructor of `Actions` gives `ActionReflector` its list, because `ScoreView` builds the
  reflector first.
- The menu bar is in the main window on every system, by a decision of the user. On Windows and
  Linux nobody saw the menus, and no test covers them, because the suite runs on macOS. `KeyboardManager` of the JDK gives
  a shortcut to the menu bar only when no binding of the root pane consumed it, so a command runs once. Keep both the
  binding and the accelerator. `ui/menu/MainMenuBar` is the bar, and `MainFrame` sets it. `HelpMenu` is only on Windows and
  Linux, and nobody saw it. It holds only About: GitHub issue #227 names its other items.
- `MainFrame.installDesktopHandlers` (`ui/component/MainFrame.java:567`) sets the handlers of About and
  Settings on macOS, and `dimApplicationMenuUnderDialogs` (`:251`) starts `MacNativeMenuController` after the menu bar is
  set. That the discovery needs the bar to be set first is not established. The controller asks the JDK's private
  `ApplicationDelegate` for the two items: a third handler is not dimmed until the controller names its item.
  `performFromApplicationMenu` (`:598`) refuses the request under a modal window in every case, so keep it. The one count of
  modal windows is `ui/VisibleDialogs`, for each `BaseDialog` and each alert of `OptionDialogs`. Do not add a second
  message for the close of an alert.
- An action reads `ScoreView.editMode()`, so `Actions` needs a `MainFrame` whose `ScoreView` is
  fully constructed. `ScoreView` builds its `EditModeManager` in its constructor after the overlay of the preview is
  installed, because `InsertionPointMode` adds its marker to the view.
- Outside macOS, `MainFrame.installBackgroundHandlers` (`ui/component/MainFrame.java:501`) ignores a change
  between two windows of the app, except while `ActivationGate.isBackgrounded()` is true (`:534`), so that a refused paste
  is not cancelled by its own alert:
  each raise that the gate is told of leads to `MouseInputDidBecomeAvailableNotification`. No test covers it, because macOS takes the other path. It was not tried on
  another system.
- Each event that places the title of the window on macOS 26 has one trigger: `showWindow` places it
  once after the window is visible, and then the listener of FlatLaf's button bounds does so when full screen
  starts or ends (`MainFrame.TitlePanel.positionTitleAfterWindowControls`, `ui/component/MainFrame.java`). A failed
  measurement throws. Do not add a second trigger or a silent return. `MainFrame.setAppIcon` (`:604`) sets no icon on
  macOS, because the JDK would show it in place of the small picture of a minimized window in the Dock; no test covers
  this, and the icon was not tried on Windows or Linux. `e2e/TitleBarTest` is new and untriaged.
- `UIUtils.hexRgb` (`ui/UIUtils.java`) is the one format of a color as `#rrggbb`.
  `KeyCellRenderer` and the title bar of `MainFrame` read it.
- The warm-up of the first dialog is private in `Startup` (`ui/component/Startup.java`, `preWarmDialogPeer`).
  The theme and the fonts of startup are in `SongScribe`: `initMinimalTheme` (`SongScribe.java:210`), which `Startup`
  and the e2e `AppDriver` call, and `installEagerFonts` (`:232`). Pass 26f4 refused `AppearanceManager` for them, because
  neither the fonts nor the debug inspectors are appearance, and it refused to move the warm-up to `SongScribe`.
  `carry-forward.md` keeps this entry for pass 30.
- `ComponentNames.title(TitleKind)` and `ComponentNames.LYRIC_BLOCKS` name the title blocks and the lyric
  blocks, so that `ScoreDriver` finds a block by its name and not by its place among the children of the main panel.
- `ui/playback/PlaybackActions` (`:49`) holds the four playback actions in final fields.
  Its constructor builds them and then calls `updateEnabledState` on each, so no action can be read before it is set.
  `MainFrame` builds it after the score view and before `initContent()` (`ui/component/MainFrame.java:234-237`), and
  gives it out with the package-private `playbackActions()`, which the e2e tests reach through
  `MainFrameAccess`: pass 26f11 kept that method on purpose. `MainToolbarPanel` takes it in its constructor (`ui/component/MainToolbarPanel.java:42`). `Actions`
  has the same form. `PreferenceToggleAction` is final: a new toggle of a preference is an
  instance of it, and not a subclass.
- There are two lookups of a pointer at rest, `ui/component/score/PointerLookup`.
  `BLOCKED_BY_APP_WINDOWS` (`:56`) is for the moment after a window of the app closes and for the return to the app. There
  `getMousePosition()` can answer null, because macOS can still name the closed window as the one under the pointer.
  `BLOCKED_BY_ANY_WINDOW` (`:44`) is for every other path, by a decision of the user (*Settled promises*). Do not replace the
  first with `getMousePosition()`. `ActivationGate` (`ui/component/ActivationGate.java:112`, `:140`) gives
  `MouseInputDidBecomeAvailableNotification` its cause, so that the first raise at launch keeps the second lookup.
- `SelectionCoordinator` announces each change of the selection or of the
  active line itself, once (`ui/selection/SelectionCoordinator.java:167`). A caller that changes the selection calls
  nothing afterwards. Two explicit calls of `ScoreView.selectionChanged()` are left on purpose, because no change of the
  selection goes with them: `ScoreView.startDocument` and `ScoreViewController.makeTuplet`. `ScoreView` has no forward to
  the selection: ask `getSelectionCoordinator()`.
- `ScoreView.setMode` (`ui/component/ScoreView.java:691`) is the whole change of mode, with the
  preview and the notification. The edit mode belongs to the view: `ScoreView.editMode()` (`:395`) gives the one
  `EditModeManager` of that view, which holds its `EntryState` and its `LastInsertion`. Put no static back.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Pass 28e.** A text search finds `Objects.requireNonNull` in 24 files under `src/test/java`, which
  `guides/conventions/null-handling.md:47` forbids in favor of a null guard. The review of pass 25z found them when it
  corrected the one in `e2e/AppDriver`. Nobody opened the 24 files.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.

None.
