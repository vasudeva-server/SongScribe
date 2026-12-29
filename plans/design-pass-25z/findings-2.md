# Findings — step 2, class design — pass 25z, main window

This document covers step 2 only. Items C1 and C2 create a type, so step 3 has its own document.

Paths are relative to `src/main/java/songscribe/` unless they start with `src/` or `guides/`.

## Class design

The types after the items below, with what each owns:

```
SongScribe.main ──► Startup (new, C1)            splash, MIDI latch, startup errors, the gate thread,
                      │                          the reveal, the dialog warm-up
                      └─► SongScribe.buildMainWindow ──► new MainFrame()   (D1)
                                                           │  window, layout, platform handlers,
                                                           │  the file commands of the document (C4)
                                                           ├─► TitlePanel (inner, C3)   label, text, indent
                                                           ├─► MessagesSplit (new, C2)
                                                           │      └─► ReportPanel
                                                           ├─► OpenRequests, ActivationGate   (unchanged)
                                                           └─► ScoreView, Actions, PlaybackActions (unchanged)
```

### Decisions

#### D1. How the one `MainFrame` is built, and how code that is not handed it reaches it

**Decision:** Structure A. `InstanceHolder` and `getInstance()` are deleted; `SongScribe.buildMainWindow` calls `new MainFrame()` and returns it, `Startup` keeps what it returns, and `AppDriver` keeps it for the e2e tree. `InsertionPointBanner.raise`/`drop` and `InsertionPointMode.syncTargetToMouse` read the window and root pane of their `scoreView` from the component tree and stop naming `MainFrame`. `ScoreComponent.openSongSettingsAt` and the three `LineComponent` sites call `static MainFrame MainFrame.of(Component)`, which throws `RuntimeError.exit` when the window ancestor is not a `MainFrame`. Where NullAway does not require a check of the lookup in `InsertionPointMode` or `InsertionPointBanner`, write none; where it does, the check throws and does not return silently, because no caller enters the mode for a `ScoreView` outside a window (`InsertionPointMode.java:137-146`).

`MainFrame.InstanceHolder` (`ui/component/MainFrame.java:464-467`) builds the frame with `new MainFrame()` at the first
`getInstance()`. The entry **→ Pass 28e** of `plans/design-pass-register/carry-forward.md` (`:48-62`) states the target
"`SongScribe.main` builds one `new MessageCenter()` … and hands it to `MainFrame`", and says that it waits for this row,
because the holder has no constructor call to hand an instance through. `guides/conventions/testing-unit.md:76` calls code
that reaches `MainFrame.getInstance()` "a constructor-injection finding".

`ide_find_references` on `songscribe.ui.component.MainFrame#getInstance()`, scope `project_production_files`, answers 12
usages: four inside `MainFrame` (`:335`, `:441`, `:453`, `:459`, all in the startup code that C1 moves),
`SongScribe.java:243`, and seven on the side of the score: `ui/component/InsertionPointBanner.java:85`, `:97`,
`ui/edit/InsertionPointMode.java:150`, `ui/component/score/ScoreComponent.java:158`, and
`ui/component/score/LineComponent.java:503`, `:515`, `:520`. The same query with scope `project_test_files` on the class
answers 33 calls of `getInstance()`, all in `src/test/java/songscribe/e2e/`.

The score side cannot take the frame through a constructor today: `new ScoreView(SongDocument)` has three callers
(`ide_find_references` on `songscribe.ui.component.ScoreView#ScoreView(SongDocument)`): `MainFrame.java:220`, and two
that have no main window, `src/test/java/songscribe/ui/component/score/LinePointerTest.java:66` and
`src/test/java/songscribe/rendering/SongRenderer.java:156`. The entry **→ Pass 30** of `carry-forward.md` (`:122-124`)
says that a headless conversion also makes a `ScoreView` with no main window.

In every structure but D, `MainFrame` keeps a constructor with no parameter for now: each collaborator that it could be
handed is static today (`Prefs`, `Shutdown`, `RecentDocumentsManager`, `MessageSubscription`), and pass 28e adds the
`MessageCenter` parameter. `SongScribe.buildMainWindow` (`SongScribe.java:240-249`) calls `new MainFrame()` and returns it,
and `Startup` (C1) keeps what it returns.

- **Structure A — no static instance; the score side finds its window in the component tree.** `InstanceHolder` and
  `getInstance()` are deleted. `InsertionPointBanner.raise` and `drop` read `scoreView.getRootPane().getLayeredPane()`,
  and `InsertionPointMode.syncTargetToMouse` reads the window ancestor and the root pane of its `scoreView`; neither
  names `MainFrame` afterwards. `ScoreComponent.openSongSettingsAt` and the three sites of `LineComponent` call a new
  `static MainFrame MainFrame.of(Component)`, which answers the window ancestor of the component and throws
  `RuntimeError.exit` when that is not a `MainFrame`. In the e2e tree, `AppDriver.initMainFrame`
  (`src/test/java/songscribe/e2e/AppDriver.java:346-371`) keeps the frame that `buildMainWindow` returns, and the drivers
  and tests read it from `AppDriver`.
  - Pro: no process-global frame is left, so pass 28e and each later collaborator has one constructor call to go through.
  - Pro: `InsertionPointBanner` and `InsertionPointMode` become independent of the window type. The four `MainFrame.of`
    sites still need a real `MainFrame` ancestor, so a unit test cannot give them a frame; they only open dialogs, whose
    controllers carry the tests.
  - Pro: `ScoreComponent.openSongSettingsAt` can no longer run while the `MainFrame` constructor runs, because the score
    enters the tree in `initContent` (`MainFrame.java:227`, `:656`), after `actions` is assigned at `:224`.
  - Con: `MainFrame.of` holds a check that no production caller can fail — a double-click reaches a `ScoreComponent`
    only while it shows, and only `MainFrame.java:220` puts a `ScoreView` in a window — and the type of
    `SwingUtilities.getWindowAncestor` cannot drop it.
  - Con, only if NullAway models the lookup as nullable: `InsertionPointMode.syncTargetToMouse` and
    `InsertionPointBanner.raise`/`drop` hold a null check for the headless `ScoreView`, which never enters the mode.
- **Structure B — a static that the starter sets once.** The constructor is called by `buildMainWindow` as in A, which
  stores the frame in a private static field of `MainFrame`. `getInstance()` answers it and throws before it is set. The
  seven score-side sites and the 33 e2e calls stay as they are.
  - Pro: pass 28e gets its constructor call.
  - Con: `getInstance()` has a state in which it has no frame, which the holder cannot have: a call before
    `buildMainWindow` throws at run time, and the compiler orders nothing.
  - Con: the seven score-side sites stay what `guides/conventions/testing-unit.md:71-77` calls a finding: a unit test of
    `LineComponent.editDoubleClickedSongMark` cannot give it a frame.
- **Structure C — `ScoreView` takes the frame.** `ScoreView(SongDocument, @Nullable MainFrame)`; `MainFrame.java:220`
  passes `this`, and the score-side sites ask their `ScoreView`. `InstanceHolder` and `getInstance()` are deleted, and the
  e2e tree is as in A.
  - Pro: no static, and no lookup in the component tree.
  - Con: the parameter is `@Nullable`, because `LinePointerTest.java:66`, `SongRenderer.java:156` and the headless
    conversion build a `ScoreView` with no window, so each of the seven sites handles a null that it cannot meet.
  - Con: `ScoreComponent.openSongSettingsAt` still reads `getActions()` of a frame whose `actions` field is not yet set
    while the constructor of `MainFrame` runs (`MainFrame.java:220-224`), as the record states for today's route.
- **Structure D — keep the holder.** Nothing changes; C1 passes the frame to the startup code as a value.
  - Con: `new MainFrame()` at `MainFrame.java:466` can receive no argument, so the target of pass 28e cannot be built
    without a second static for the `MessageCenter`.
  - Con: the seven score-side sites stay a finding, as in B.

### Confirmations

**Decision:** Confirmed as written, except the entries that carry their own **Decision:** line.

#### C1. The startup sequence is a type of its own, `ui/component/Startup`

**Decision:** As stated below, with `Startup` declared `public final`: `SongScribe` is in package `songscribe` and cannot call a static of a package-private class.

**Structure.** A new `public final` class `songscribe.ui.component.Startup`, with one public static entry that
`SongScribe.main` calls in place of `MainFrame.main` (`SongScribe.java:206`). It owns everything that happens between the
splash and the first startup action:

- the state that is static in `MainFrame` today: `splashWindow` (`MainFrame.java:118-119`), `splashShownAtMs` (`:114`),
  `midiReadyLatch` (`:115`), `pendingStartupAction` (`:116`) and `STARTUP_ERRORS` (`:177-178`). In `Startup` the splash and
  the `StartupErrorQueue` are final fields of the one instance, because the `catch` of `main` (`:301-305`) needs both when
  the rest failed. The time of the splash, the latch, the frame and the startup action are values that `main` passes to
  the gate thread, so none of them has a placeholder;
- the members `main` (`:251-306`), `startStartupGate` and `runStartupGate` (`:308-336`), `reveal` (`:338-347`),
  `preWarmDialogPeer` and `createPreWarmDialog` (`:350-375`, which take the frame as the owner of the dialog),
  `remainingFloorMs` and `remainingCapMs` (`:430-436`), `showSplash` and `hideSplash` (`:473-485`), `reportStartupError`
  and `showStartupError` (`:181-194`), and the constants `MIN_SPLASH_DURATION_MS`, `MIDI_INIT_TIMEOUT_MS` (`:108-109`)
  and `OFFSCREEN_COORDINATE_VIEW_PX` (`:112`).

`MainFrame` keeps what is the window's: `showWindow()` (`:393`), `openNamedFiles` (`:960`, package-private for `Startup`),
and `performStartupAction` (`:438`), which becomes an instance method, because all that it touches is the frame's:
`openRequests`, `showOpenDialog()` and `openFile(File)`. That answers the claimed question whether the startup action
belongs to the frame object, and removes the three `getInstance()` calls at `:441`, `:453` and `:459`.

`MainFrame.reportStartupError` is deleted as a static. `Startup` hands `MidiController.openMidiAsync` the `report` of its
own queue. `src/test/java/songscribe/e2e/AppDriver.java:356` passes `MainFrame::reportStartupError` and never reveals the
queue, so an error reported there is held and never shown; `AppDriver` passes its own consumer instead, and
`requireMidi` (`:367`) keeps deciding. The entry **→ Pass 30** of `carry-forward.md` on the warm-up (`:92-95`) names
`MainFrame.java:360`; the record's copy of it under *Findings claimed* gets the new place.

**Evidence.** `ide_find_references` on `MainFrame#reportStartupError(StartupError)` answers `MainFrame.java:270`, `:291`,
`:303` and `AppDriver.java:356`. On `MainFrame#hideSplash()` it answers `:186` and `:341` only, and on
`MainFrame#remainingFloorMs(long)` it answers `:320` only. `MainFrame#getInstance()` is at `:335` inside
`runStartupGate`. No instance field of `MainFrame` is read by `main`, `runStartupGate`, `showSplash` or `hideSplash`.

**What rules out the other structures.**

- *Leave the sequence as statics of `MainFrame`.* `runStartupGate` reads `splashShownAtMs` and `midiReadyLatch`, which
  hold the placeholders `0` and `new CountDownLatch(0)` (`:114-115`) until `main` assigns them at `:266` and `:270`. With
  the placeholders the gate neither waits for the splash nor for MIDI, and nothing marks that as wrong. `hideSplash`
  holds a null check (`:479`) for the same reason. With D1 settled as A or C, `runStartupGate` also has no route to the
  frame.
- *Put the sequence in `SongScribe`.* `StartupErrorQueue` and its constructor are package-private
  (`ui/component/StartupErrorQueue.java:33`, `:39`), and so are `MainFrame.openNamedFiles` and `performStartupAction`.
  Each would become public for one caller in another package. Pass 26f4 refused to move the warm-up there (record,
  *Findings claimed*).
- *Leave it for pass 30.* The code is in the target file, and no question of row 30 changes its shape: the fatal path of
  `showStartupError` (`:189-190`) moves as it is.

#### C2. The score beside the Messages panel is a type of its own, `ui/component/MessagesSplit`

**Decision:** A `public final class MessagesSplit` that holds a private final `JSplitPane`, and does not extend one, as stated below.

**Structure.** A new public final class `songscribe.ui.component.MessagesSplit` with a private final `JSplitPane` field.
Its constructor takes the `ScoreView`, builds the `ReportPanel`, and does what `initContentSplitPane` does. It owns:

- the state that is in `MainFrame` today: `contentSplitPane` (`MainFrame.java:138`, which is the field),
  `reportPanel` (`:129`) and `messagesDividerSize` (`:141`), which becomes final;
- the members `initContentSplitPane` (`:662-675`, which becomes the constructor), `installDividerReleaseListener`
  (`:681-697`), `applyMessagesPanelVisible` (`:703-711`), `placeDividerAtSavedWidth` (`:713-727`), `messagesPanelRight`
  (`:729-733`), and `showMessagesPanel`, `hideMessagesPanel` and `isMessagesPanelVisible` (`:736-764`).

Its public surface is `showMessagesPanel()`, `hideMessagesPanel()`, `isMessagesPanelVisible()`, an observable of whether
the panel is shown, and the `ObservableValue<ReportStatus>` of its panel. One package-private accessor answers the
`JSplitPane`, for `MainFrame` to add to its content pane (`:656`).

`MainFrame` builds the `MessagesSplit`, binds `ToggleMessagesAction.setPanelShown` and `setStatus` to its two
observables where it binds `setStatus` today (`:658`), and gives it out with one accessor.
`ReportPanel` (`ui/component/ReportPanel.java:121`, `:129`) takes the `MessagesSplit` and the `ScoreView` in place of
the `MainFrame`: `ide_find_references` on `ReportPanel#mainFrame` answers `:194` and `:196` (hide and show), and `:215`
(`getScoreView()`), and nothing else. `ToggleMessagesAction.performAction` (`ui/action/ToggleMessagesAction.java:76-84`)
and `src/test/java/songscribe/e2e/MessagesPanelDriver.java:97` call the `MessagesSplit` through the accessor of
`MainFrame`. `hideMessagesPanel` moves the focus to the score (`MainFrame.java:757-759`) with the `ScoreView` that the
`MessagesSplit` holds.

**What rules out the other structures.**

- *Leave it in `MainFrame`.* `messagesDividerSize` holds the placeholder `0` (`:141`) until `initContentSplitPane` reads
  the theme's size at `:668`; `applyMessagesPanelVisible(true)` before that line gives a shown panel a divider of no
  width, and nothing marks it. "Every visibility change goes through here" (`:699-702`) is a rule that only a comment
  holds, in a class whose every method can call `reportPanel.setVisible`. `new ReportPanel(this)` at `:129` hands out the
  frame from a field initializer, before the constructor has set `scoreView`, which `ReportPanel.showRows` reads at
  `ReportPanel.java:215`.
- *Keep `showMessagesPanel`, `hideMessagesPanel` and `isMessagesPanelVisible` on `MainFrame` as forwards.* The three
  would state the contract of `MessagesSplit` a second time, and `ReportPanel` would still take the whole frame for them.
- *Extend `JSplitPane`.* The accessor would hand `ToggleMessagesAction` and every other reader `setDividerSize`,
  `setRightComponent` and `getRightComponent().setVisible`, so a call of `setDividerSize(0)` compiles and breaks the rule
  that every visibility change goes through the type.

#### C3. `MainFrame.TitlePanel` owns the label of the title bar, its text and its indent

**Decision:** As stated below, and `TitlePanel` also takes over the Tahoe condition and its trigger: `MACOS_TAHOE_VERSION` and `IS_MACOS_TAHOE_OR_LATER` (`MainFrame.java:143-150`), the alignment choice (`:624-626`), its own preferred height (`:622`), and the body of the block of `showWindow` at `:396-404` as one method of `TitlePanel` that `showWindow` calls. The indent keeps one trigger: that call plus the FlatLaf listener. `MainFrame` asks only whether it has a title panel; that absence is a question of step 3. Otherwise `showWindow` tests `IS_MACOS_TAHOE_OR_LATER` and needs a `TitlePanel` that exists under another condition (`:619`).

**Structure.** `TitlePanel` (`MainFrame.java:1118-1133`) stays a private inner class of `MainFrame`, because it calls
`toggleZoom()` of its frame (`:1127`) and its label asks the frame for the title again after a change of the theme
(`:630-633`). It takes over:

- the field `titleBarLabel` (`:126-127`), as a final field that its constructor builds with the code of `:624-639`;
- the label branch of `updateTitle` (`:885-898`), as a method that takes the name and whether the song is modified;
- `positionTitleAfterWindowControls` (`:806-822`);
- the constants `MAC_TITLE_BAR_HEIGHT*`, `MAC_TITLE_CONTROLS_GAP`, `MAC_TITLE_FONT_SIZE` and `HTML_DISABLE_PROPERTY`
  (`:152-165`).

`requireTitleBarLabel` (`:795-801`) is deleted: a `TitlePanel` always has its label. `MainFrame` holds the one
`TitlePanel` where it holds the label today. Whether that field can be absent, on a system with no title bar of the
app's own (`:619`), is a question of step 3.

**Evidence.** The label is written at `:628`, `:635`, `:637` and `:639`, and read at `:800` and `:885-896`
(`jet_brains_find_symbol` on `MainFrame/titleBarLabel`, and the body of the class). `requireTitleBarLabel` has one
caller, `:819`.

**What rules out the other structure.** *Leave the label on the frame:* `positionTitleAfterWindowControls` runs when
`IS_MACOS_TAHOE_OR_LATER` holds (`:396`), and the label exists when `SystemInfo.isMacFullWindowContentSupported` holds
(`:619`). Nothing ties the two conditions, so `requireTitleBarLabel` throws at run time where they differ.

#### C4. The file commands of the document stay on `MainFrame` — not abstracted

**Structure.** `newFile`, `showSaveDialog` with `UnsavedChanges`, `openNamedFiles`, `openFirstOf`, `showOpenDialog`,
`openFile`, `openRequestedFiles`, `holdOpenRequests`, `revertToSaved`, `openFileAndUpdateRecents`, `saveAs`, `save`,
`writeSong`, `chooseFileAndWrite` and `getDisplayName` (`MainFrame.java:840-866`, `:935-1112`) stay where they are.

**Reason.** They hold no state of their own: the document and its file are in `SongDocument`, behind `ScoreView`, and the
waiting requests are in `OpenRequests`. Each one needs the window, as the parent of its question or alert
(`:861`, `:990`, `:1037`, `:1078`) or of the file dialog (`:999`, `:1100`).

**What rules out a type for them.** Pass 23j made `PlatformFileDialog.showOpenDialog` and `showSaveDialog` take the
`MainFrame` (`ui/dialog/PlatformFileDialog.java:50`, `:81`) and run inside `MainFrame.holdOpenRequests` (`:65`, `:93`), so
that no caller shows a file dialog without the hold. A type for the file commands would have to be handed the frame for
that and for each parent, and the commands `SaveAction.java:55`, `SaveAsAction.java:54`, `OpenAction.java:51`,
`NewAction.java:51` and `RevertToSavedAction.java:64` would reach it only through the frame.

#### C5. The handlers of the system stay on `MainFrame` — not abstracted

**Structure.** `installDesktopHandlers` and `performFromApplicationMenu` (`MainFrame.java:553-588`),
`installBackgroundHandlers`, `applicationMovedToBackground` and `cancelPendingPlacement` (`:487-551`),
`installFocusTracking` and `syncScoreAction` (`:771-784`), and `installShutdownTasks` (`:955-958`) stay.

**Reason.** Each is one registration that joins a source of the system to an object that already owns the state:
`ActivationGate` for the foreground, `OpenRequests` for the files, `Shutdown` for the quit, and the actions for About
and Settings. The record keeps `performFromApplicationMenu` and the path outside macOS as they are (*Findings claimed*).
`installBackgroundHandlers` needs the frame as the source of its window events (`:515`).

#### C6. `ComponentNames` stays one type

**Structure.** `ui/component/ComponentNames.java` keeps `LYRIC_BLOCKS`, `TITLE_BAR_LABEL`, `ZOOM_PERCENT_BUTTON` and
`title(TitleKind)`.

**Evidence.** `ide_find_references` on `songscribe.ui.component.ComponentNames` answers a production writer and a test
reader for each member: `TITLE_BAR_LABEL` at `MainFrame.java:635` and `e2e/TitleBarTest.java:83`; `ZOOM_PERCENT_BUTTON`
at `ZoomStatusBarPanel.java:84`, `e2e/MenuButtonTest.java:322` and `e2e/ZoomTest.java:363`; `title` at
`score/TitleComponent.java:46` and `e2e/ScoreDriver.java:217`; `LYRIC_BLOCKS` at `score/LyricBlocksComponent.java:42` and
`e2e/ScoreDriver.java:222`.

**What rules out the other structure.** *A constant on each component that it names:* `TitlePanel` is private
(`MainFrame.java:1118`), so the name of its label would need a public home on `MainFrame` for `TitleBarTest`, and the
four names would have four places with no rule for the next one.

#### C7. `MainFrame.getScoreViewController()` and `getMusicEditOperations()` are deleted

**Decision:** As stated below; the build also replaces the stub at `MockEnvHelper.java:80-81` with a stub of `mockScore.getMusicEditOperations()` (`:86` already stubs the controller on the score).

**Structure.** The two forwards (`MainFrame.java:923-929`) go. `UIAction.getScoreViewController()` and
`UIAction.getMusicEditOperations()` (`ui/action/UIAction.java:352-358`) read `mainFrame.getScoreView().getController()`
and `mainFrame.getScoreView().getMusicEditOperations()`.

**Evidence.** Each forward returns a member of `scoreView` and nothing else (`:924`, `:928`). Their production callers
are `UIAction.java:353` and `:357` only (`ide_find_references` on `MainFrame#getScoreViewController()` and on
`MainFrame#getMusicEditOperations()`; each answers that line and one stub in `MockEnvHelper`).
`MainFrame.getScoreView()` is public (`:911`) and has 11 production callers (`ide_find_references`, scope
`project_production_files`).

**What rules out the other structure.** *Keep them:* the frame then gives two routes to the same two objects, and
`src/test/java/songscribe/ui/action/MockEnvHelper.java` has to stub both routes of its mock frame to the same object. It
does so for the controller (`:80`, `:86`). For `MusicEditOperations` it stubs only the route of the frame (`:81`), so
`mockScore.getMusicEditOperations()` is unstubbed and answers null.

#### C8. No member of the target is dead

**Evidence.** `ide_find_references` answers at least one production reader for each member asked about:
`MainFrame#save()` at `MainFrame.java:862` and `ui/action/SaveAction.java:55`; `MainFrame#getDisplayName()` at `:849`,
`:880` and `:1099`; `MainFrame#getActions()` at `score/ScoreComponent.java:158`; `MainFrame#getActivationGate()` at
`ui/dialog/AboutDialog.java:109`; each member of `ComponentNames` as in C6. `MainFrame.playbackActions()` (`:931`) has
only e2e readers, and the record keeps it by the decision of pass 26f11 (*Findings claimed*).
