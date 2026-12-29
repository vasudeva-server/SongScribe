# Findings — step 3, unrepresentable states and placement — pass 25z, main window

**Guards and `@Nullable` retired: 11.** Guards, 9: C6, C7, C8, C9, C10, C11 (two), C12, C13. `@Nullable`, 2: C5, C12.

**Types introduced to carry an invariant: 0.**

Paths are relative to `src/main/java/songscribe/`.

## Confirmations

**Decision:** confirmed as written, except the entries that carry their own line.

### Placement and invariants

#### C1. The full-window-content condition is evaluated once, and `titlePanel` is final

**Structure.** The `MainFrame` constructor, after `scoreView` is built, assigns a `private final @Nullable TitlePanel titlePanel`: a new one when `SystemInfo.isMacOS && SystemInfo.isMacFullWindowContentSupported`, else null. The same branch sets the three `apple.awt.*` client properties of the root pane. `initContent` and `forceInitialPaint` test `titlePanel != null` and do not repeat the condition. The `@Nullable` stays: the absence is honest, because the system draws the title bar there.

**Evidence.** `ui/component/MainFrame.java:122`, `:213` and `:389` state the same condition; `:103` declares the field, which only `:390` writes. The `TitlePanel` label calls `updateTitle()` while it is built (`:756-760`), which reads `scoreView`, so the panel is built after `scoreView`; its field is still null during that call, and the existing check at `:501` covers it.

**Rules out** a `TitleBar` interface with an empty implementation for the system's title bar: the system case has no component to put in the content pane, so the interface would answer a null component or a placeholder panel.

#### C2. `getDisplayName()` moves to `SongDocument` as `displayName()`

**Structure.** `SongDocument.displayName()` answers the file name without its extension, or `Strings.DOCUMENT_UNTITLED`. `MainFrame.getDisplayName` is deleted. `SongDocument` owns it because it is a function of the document's `file` alone.

**Evidence.** `ui/component/MainFrame.java:536-544`; callers `:465`, `:496`, `:700`, all in `MainFrame`.

**Rules out** keeping it on the frame, which holds none of the state it reads.

#### C3. The suggested file name of a save moves to `SongDocument`

**Structure.** `SongDocument.suggestedFileName()` answers `song.getMetadata().suggestedFileName()` when the document has no file, else `displayName()` (C2). `chooseFileAndWrite` asks it. `SongDocument` owns the choice because it turns on its `file` and reads its `song`. If C2 is refused, the file branch calls `SongFormat.nameWithoutExtension(file)`.

**Evidence.** `ui/component/MainFrame.java:698-700`.

**Rules out** leaving the ternary in `MainFrame`, which reads two members of the document to make it.

#### C4. A write and the change of the document's file become one operation, `SongDocument.saveTo(File)`

**Structure.** `void saveTo(File file) throws IOException` calls `SongFileWriter.write(song, file)` and then does what `markSavedTo` does; `markSavedTo` is deleted. `MainFrame.writeSong` calls `saveTo` and keeps the one `catch`, the alert and the log. The invariant that the owner holds: the document's file and saved state change only after that file is written.

**Evidence.** `ide_find_references` on `SongDocument#markSavedTo(File)` answers `ui/component/MainFrame.java:688` only, and on `SongFileWriter#write` in production `:676` only.

**Rules out** keeping the pair in `writeSong`: `markSavedTo` stays callable with no write. A sealed result for the failure stays refused (pass 16e): the failure is still an `IOException`.

#### C5. `performStartupAction` reads the most recent file itself

**Structure.** `performStartupAction()` has no parameter; its `OPEN_MOST_RECENT` case reads `RecentDocumentsManager.getRecents().paths()` and returns when the list is empty. `Startup.startupAction` answers `mainFrame::performStartupAction` when `args` is empty.

**Evidence.** `ide_find_references` answers one caller, `ui/component/Startup.java:124`, which takes the value at `:122-123`. Between that line and the run of the action, only startup alerts show (`Startup.java:177`): no song can open, because `OpenRequests` is not started (`MainFrame.java:203`) and the window is not visible, so the list is the same.

**Rules out** keeping the `@Nullable Path` parameter, which carries a value the frame can read where it uses it.

#### C6. `updateTitle` has no branch for another thread

**Structure.** Delete `ui/component/MainFrame.java:491-494`. `updateTitle` is EDT only.

**Evidence.** `ide_find_references` on `MainFrame#updateTitle()`: the constructor (`:154`), the two handlers (`:508`, `:513`) and the label's `updateUI` (`:759`). The handled messages are posted by `ScoreView.java:660` and `undo/UndoHistory.java:122`, `:168`, `:215`, all edits of a `SongDocument`, which is EDT only by its class contract. A theme change reaches `updateUI` from `ui/AppearanceManager.followPreference`, which runs through `invokeLater` or a preference write of the UI.

#### C7. `Startup` does not test a sleep time before it sleeps

**Structure.** Delete `if (floorMs > 0)` and call `Thread.sleep` with the remaining time.

**Evidence.** `ui/component/Startup.java:158-164`, `:215-217`: the value is clamped to zero or more, and `sleep(0)` is legal.

#### C8. The splash paints itself when it is shown

**Structure.** `SplashWindow.showSplash()` shows the window, paints its content panel at once and calls `Toolkit.sync()`. The panel is the one the window built (`createContentPanel()` answers a `JPanel`), held in a final field, so no `instanceof` is needed. `Startup.showSplash` is deleted.

**Evidence.** `ui/component/Startup.java:131-139` tests `getContentPane() instanceof JComponent`; `ui/component/SplashWindow.java:168-169` always sets a `JPanel`. `ide_find_references` on `SplashWindow#showSplash()` answers `Startup.java:132` only.

**Rules out** a cast in `Startup`: the paint is a property of the window's own content.

#### C9. `MessagesSplit` casts the split pane's UI

**Structure.** `installDividerReleaseListener` casts `splitPane.getUI()` to `BasicSplitPaneUI` with no test.

**Evidence.** `ui/component/MessagesSplit.java:113-116`. The only look and feel installed is FlatLaf (`ui/AppearanceManager.install`), whose split pane UI extends `BasicSplitPaneUI`; the only builder of `MessagesSplit` is `MainFrame.java:146`. The silent return would lose the saved width with nothing to mark it.

#### C10. A missing window icon fails as a missing resource, through C12

**Structure.** `setAppIcon` adds each image that `readImageResource` answers, with no null test.

**Evidence.** `ui/component/MainFrame.java:373-377` drops a bundled icon silently.

#### C11. The splash image is a non-null value wherever it is drawn

**Structure.** `loadSplashImage()` becomes `private static BufferedImage splashImage()`, which loads once, caches in the field and answers the image. `createContentPanel` keeps the answer in a local, and `paintComponent` and `getPreferredSize` use it: the two `splashImage != null` tests and the `new Dimension(0, 0)` default are deleted. The field stays `@Nullable`, as the storage of the lazy cache, and `splashImage()` is its one reader.

**Evidence.** `ui/component/SplashWindow.java:81` loads the image or throws before the panel exists; the tests are at `:96` and `:105`. `ide_find_references` on `SplashWindow#loadSplashImage()` answers `:81` only.

#### C12. `GraphicUtils.readImageResource` answers an image or throws

**Structure.** The method is non-null and throws `RuntimeError.missingResource` when the resource is absent, unreadable or of no known format. The null test of `splashImage()` (C11) on its answer is deleted.

**Evidence.** `ide_find_references` answers two callers, `ui/component/MainFrame.java:373` and `ui/component/SplashWindow.java:67`, both for bundled resources; `util/GraphicUtils.java:142-158` answers null after a log.

**Rules out** a throw at each caller, which states one rule twice, and a second non-null method beside the nullable one, which no caller needs.

#### C13. `SplashWindow.closeSplash` is EDT only

**Structure.** The method is `setVisible(false); dispose();`. The `invokeAndWait` branch, its two catches and the logger, if nothing else uses it, are deleted.

**Evidence.** `ide_find_references` answers `ui/component/Startup.java:142` (`showError`, run by `StartupErrorQueue` on the EDT) and `:179` (`reveal`, posted with `invokeLater`).

#### C14. The two remaining-time methods of `Startup` are one

**Structure.** `remainingMs(long limitMs, long elapsedMs)` answers `Math.clamp(limitMs - elapsedMs, 0, limitMs)`; `runStartupGate` calls it with each limit. `remainingFloorMs` and `remainingCapMs` are deleted.

**Evidence.** `ui/component/Startup.java:215-221` are one expression with two constants.

#### C15. `MainFrame` subscribes and registers its shutdown tasks when it is complete

**Structure.** `installShutdownTasks()` and `MessageSubscription.addProcessListener(this)` are the last statements of the constructor.

**Evidence.** `ui/component/MainFrame.java:139-140` run before `scoreView` and `actions` are assigned, and both handlers reach `scoreView` through `updateTitle`. The only message posted during construction that the frame handles is the load of `startDocument` (`:402`), and `:154` sets the title.

#### C16. `TitlePanel` has no boolean state parameter

**Structure.** `showSavedTitle(String name)` and `showEditedTitle(String name)`. `updateTitle` branches once on `isModified`, for the window title and the label together.

**Evidence.** `ui/component/MainFrame.java:497-503`, `:779-792` branch twice on the one value; `.claude/rules/java.md` forbids a boolean that selects a state.

**Rules out** an enum parameter, which the callee would only switch on to pick one of the two bodies.

#### C17. `showSaveDialog` is renamed `resolveUnsavedChanges`

**Structure.** The method finishes a pending entry, asks about unsaved changes, and saves or discards; it answers whether the caller may replace or close the song. It is renamed, so that it does not share a name with the Save As window.

**Evidence.** `ui/component/MainFrame.java:456-482`; `ui/dialog/PlatformFileDialog.showSaveDialog` is the Save As window. `ide_find_references` answers `:547`, `:557`, `:584`.

### What stays

#### C18. A request to open files stays a `List<File>` that must not be empty

**Reason.** The producers are `List.of(file)` (`ui/component/MainFrame.java:608`), a list tested at `:577`, and the system's handler (`:341`). An empty one fails at `getFirst` (`:588`).

**Rules out** a non-empty request type: its conversion at the system's handler needs a branch for an empty event, which nothing shows the system sends.

#### C19. These guards of `MainFrame` stay

- `titlePanel != null` (`:196`, `:501`): the honest absence of C1.
- The `Desktop` capability tests (`:267-286`, `:326-344`) and the macOS tests (`:168`, `:213`, `:366`): the platform varies.
- `isBetweenOwnWindows` and `isBackgrounded` (`:292`, `:301`): both outcomes happen (record, *Findings claimed*).
- `openRequests.isWaiting()` (`:227`), `VisibleDialogs.any()` (`:357`), the checks of `finishPendingEntry`, `isModified`, `confirmOutput` and each dialog answer: each outcome is the user's.
- `file == null` in `save` (`:668`): a document with no file is a real state; `requireFile` in `revertToSaved` throws.
- The missing-file partition of `openNamedFiles` (`:565-579`): command-line input.
- `MainFrame.of` throws (`:252-256`): step 2, D1.
- The `Throwable` catch around `MacNativeMenuController.install` (`:171`): it exits with the reason.

#### C20. These guards of `TitlePanel`, `Startup` and `MessagesSplit` stay

- `IS_MACOS_TAHOE_OR_LATER` (`MainFrame.java:796`) and `FlatNativeMacLibrary.isLoaded()` (`:814`): the system version varies, and a native library can fail to load.
- `Startup`: `directoryNotCreated != null` (`:97`) is a lookup that can miss; `args.length == 0` (`:121`) is user input; the two `InterruptedException` catches (`:163`, `:171`) are forced by the compiler and no code interrupts the thread; the pre-warm catch (`:194`) keeps an optimization from ending the app.
- `MessagesSplit`: the visibility tests of `show` and `hide` (`:80`, `:89`) are reached from `ReportPanel.lintInputsDidChange`; `focusOwner != null` (`:96`) can be true with no focus owner; the test on release (`:121`) covers a panel that a shortcut hides during a drag; `getWidth() <= 0` (`:142`) is reached by a load before layout; `Math.max` (`:154`) covers a saved width wider than the window.
- `ComponentNames`, and the changes of step 2 to `InsertionPointBanner` and `InsertionPointMode`, add no guard and no `@Nullable` to this list.
