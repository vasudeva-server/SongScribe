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
- **→ Pass 26f11.** `e2e/PlaybackTest` was added by pass 27, and its driver `e2e/PlaybackDriver` changed
  by it. Both are untriaged: their subject is playback on the score, through `PlaybackController`.
- **→ Any pass that changes `dom/Beam`.** `Beam.Member.stub()` (`dom/Beam.java:442`) answers
  `Stub.NONE` when no run of the member is single (`hasStub`, `:458`). A member that is alone in a run
  always has a stub, but the type does not say so, so `NoteSpanBuilder.hookValue`
  (`io/musicxml/NoteSpanBuilder.java:108`) needs a `NONE` arm, which throws
  `IllegalStateException("a member alone in a run always has a stub")` (`:112`); `beamValues`
  (`:102`) reaches it only when `run.isSingle()`. `ui/renderer/BeamGroupRenderer.java:171-177` also
  switches on `stub()`, and its `NONE` arm throws the same. A type that hands a caller a member known
  to be alone in its run (for example from `MemberRun.isSingle`, `dom/Beam.java:527`) would remove
  both arms.
- **→ Pass 25v.** Pass 26f8 dissolved `ZoomController`. `ScoreView` owns the zoom of its view: a control calls
  `zoomTo(ZoomPercent)` (`ui/component/ScoreView.java:750`), and only the wheel and the pinch give a point, through
  the private `zoomTo` (`:757`). The rule for a turn of the wheel is `ViewScale.ZoomPercent.scaledByWheel`. The
  layout alone places the overlays on a zoom (`validateTree`), and `fitLyricEditorToZoom` (`:775`) moves the
  lyric editor. `ScoreInputHandler.mouseWheelMoved` keeps its own form of the test that
  `UIUtils.isMenuShortcutKeyDown` (`ui/UIUtils.java:122`) holds, because the user said not to change that code.
- **→ Pass 24f, Pass 25y.** The action of a zoom stop has one lookup, `Actions.zoomStopAction`
  (`ui/action/Actions.java:359`). `ZoomAction` holds one function that gives the next stop, and exits with an error
  when it is performed at a limit, because it is disabled there. `Toolbar.showAsToolbarButton`
  (`ui/component/toolbar/Toolbar.java:54`) gives a button outside a toolbar its flat look and takes the focus off.
- **→ Pass 25p, Pass 25v.** Pass 26f8 added three e2e tests to `e2e/ZoomTest`, which are untriaged:
  `testAZoomWhileALyricIsEditedKeepsTheEditorOpenOnItsNote` (25p), and
  `testAZoomWhileAPlacementWaitsKeepsItWaiting` and `testANewDocumentStartsAtTheNaturalZoom` (25v). No test covers
  the pinch, nor the guard of `LyricEditor` on a character typed with the menu shortcut key
  (`ui/component/LyricEditor.java:592`), which only Windows and Linux can send.
- **→ Pass 25r.** The overlays, held by `PreviewOverlayRegistry`, and the preview state,
  held by `PreviewElementManager`, are process-global. Move the ownership of the overlays onto
  `ScoreView`, so that a discarded view takes its overlays with
  it.
- **→ Pass 25r.** `PreviewElementManager` subscribes in its constructor, and
  `SongScribe.buildMainWindow` (`SongScribe.java:246`) constructs the one
  instance and drops it, since the bus holds it strongly. A headless conversion
  never calls `buildMainWindow`, so it subscribes no preview handler. The
  instance exists only to be subscribed: all of its state about the preview — `previewElement`,
  `previewElementIsVisible`, `hover`, `currentMouseLine`, `currentMouseXSs` — is
  `private static`, and 41 static methods, which 12 other files call, read and write it. That is the state of a
  singleton with no singleton to own it. Make it instance state of one owned
  instance, per `guides/conventions/singletons.md`, or move it to the owner the
  overlay finding above names, so a discarded view takes its hover state with it.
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
  a dirty document is not offered for saving, and the only JVM task today,
  `MidiController::closeMidi` (`ui/playback/MidiController.java:245`), runs on the hook thread.
  Row 30 states whether that is the intended behavior of a fatal error.
- **→ Pass 24j.** `Actions` holds about 70 `public static` non-final fields that
  `Actions.initialize(MainFrame)` fills, under four suppressions: `NullAway.Init`,
  `StaticVariableMayNotBeInitialized`, `StaticNonFinalField` and
  `StaticVariableUsedBeforeInitialization`. A field read before `initialize()`
  is null while its type says it cannot be. That is the *constructible before
  usable* lifecycle defect in `design.md`.
- **→ Pass 25o.** `ui/component/ReportPanelStatusTest` was changed by pass 15b and is untriaged.
- **→ Pass 25o.** `EditWasReplayedNotification(Song, MutationBatch)` is one type for undo and for
  redo, and `ReportPanel.editWasReplayed` (`ui/component/ReportPanel.java:193`) is its only handler.
  It reads neither the song nor the batch: it clears the change report. A direction (undo or redo)
  on the message is state with no reader, so pass 15b refused it. Add one only together with a
  handler that branches on it. The poster is `EditSession.deliver` (`dom/EditSession.java:209`); both
  replays reach it through `DeliveredEdit.undo` and `DeliveredEdit.redo` (`dom/DeliveredEdit.java:63`,
  `:76`).
- **→ Pass 25z.** `SongDocument` (`SongDocument.java:68`) builds the song's one `UndoHistory`.
  `MainFrame.java:915` (25z) and `RevertToSavedAction.java:62` (row 24g) are the only handlers of
  `ModifiedStateDidChangeNotification`.
- **→ Pass 24d, 24e, 25p, 25r, 25v.** The name of an undo step is an `OpName` (`dom/OpName.java`), made
  only from a `Strings` key. A key is turned into an `OpName` where the edit is named.
  `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so a pass that moves one of these
  keeps the type. The producers outside `undo` and `dom`:
  - rows 24d and 24e, actions: `UIAction.getUndoOpName` (`ui/action/UIAction.java:479`) answers null, and each action
    that names its undo step overrides it. `UIAction` holds no name and no setter, by a decision of pass 24a, so that
    the name cannot change after construction. The overrides of these rows: `CutAction.java:55`,
    `FirstSecondEndingAction.java:45`, `InsertLineAction.java:64`, `PasteAction.java:50`, `StemDirectionAction.java:84`,
    `ToggleNotationAction.java:151`, `TrillAction.java:60` and `TupletAction.java:121`.
    `TupletAction.baseAddKey()` (`:129`) holds a key until then.
  - rows 25p, 25r and 25v: `ScoreViewController.java:549`, `:582`, `:621` (25v);
    `LyricEditor.java:825` (25p); `PreviewElementInserter.java:191` (25r).
- **→ Pass 25r, Pass 25v.** `PreviewElementManager` follows a zoom because its constructor observes
  `ScoreView.zoomPercent()` (`ui/component/score/PreviewElementManager.java:109-110`). Keep that observation
  out of `ScoreView`: a `ScoreView` with no main window, as a headless conversion makes it, must subscribe no
  preview handler. Design pass 26b put it there on purpose.
- **→ Pass 25v.** `ScoreView.applyZoomPercentAndReanchor` (`ui/component/ScoreView.java:814`) reads the
  largest scroll position after the new layout, because a zoom can show or hide a scroll bar. No test covers
  that: `ZoomAnchorTest` gives the largest scroll position to `ZoomAnchor` directly.
- **→ Pass 25v.** `ScoreView.setActiveScript` (`ui/component/ScoreView.java:599`) has no caller, so
  nothing posts `ActiveScriptDidChangeNotification`. It is not dead: the user plans a control that
  changes the script shown. `SongDocument` holds the active script.
- **→ Pass 25r.** In `e2e/BarlineClickTest`,
  `testAnOpeningRepeatClickedOnTheNoteAfterAClosingRepeatLeavesOneSignAndOneUndoRestoresTheNote` and
  `testTheFallKeyAfterAJoinInASpaceLeavesTheNextNoteAsItWas` are untriaged: their subject is the
  click of `PreviewElementInserter`.
- **→ Pass 25s.** `e2e/SongSettingsDialogTest.testADoubleClickOnTheBlockOpensTheAttributionTab` is
  untriaged: its subject is the double-click on the attribution block, which opens Song Settings.
- **→ Pass 25o.** `e2e/ChangeReportTest` is untriaged: its subject is the change report in the
  Messages panel.
- **→ Pass 25o.** `ui/component/ReportPanel` reads `report/ReportRow` and is not reviewed;
  `ReportStatus` is reviewed (pass 32), so row 25o takes `ReportPanel` alone. Pass 32 settled the rows
  it reads; do not reopen them. A row holds its source (`ChangeRow(ReportedChange)`,
  `LintRow(LintFinding)`) and derives every text from it, so a test or a caller never builds a row
  from texts. `ReportRow.location()` is `@Nullable` on purpose: a change may have no place
  (`ReportedChange.where()`), and `CellRenderer` (`getListCellRendererComponent`) hides the place
  line for `null`. `LintRow.location()` is total and stays answerable after an edit removes the
  element, because `LintFinding.location()` holds the place from when the finding was made.
  `ReportPanel.showRows` restores the selection of a change row by record equality of
  `ReportedChange` (`heading`, `reason`, `where`): an equal row of the new report is the same row to
  the user, and it has no other identity. Its `index >= 0` guard is reached by an edit that removes
  the change. `showSelectedMark` passes `null` to `LintMarkSelectionDidChangeNotification` for a row
  that is not a lint row. The badge `switch` over `ReportRow` in `CellRenderer` is exhaustive, so a
  new variant must be handled there and in `ReportStatus.from`. The panel's Javadoc states that a load
  whose `ReportStatus` is `EMPTY` hides the panel.
- **→ Pass 24d.** `e2e/CommandUndoTest.testUndoAndRedoOfTheCommandMoveItsCheckMarkOnTheSameSelection`
  is untriaged: its subject is the check mark of `TrillAction` and `TupletAction` after Undo and Redo.
- **→ Pass 25o, Pass 25p.** These e2e tests were promoted from manual checks and are untriaged against the
  design regime: `MessagesPanelDriver` (the driver), `MessagesPanelTest` and `ChangeReportTest` test the
  Messages panel (25o); `LyricEditorDriver` (the driver) and `LyricEditorTest` test the lyric editor
  (25p). Of `LyricEditorTest`, pass 9 triaged only the five methods that cross a line break:
  `testAMelismaExtendedBackAcrossALineBreakRedrawsTheLineBefore`,
  `testAHyphenOnALinesLastNoteOpensTheNextLineAndScrollsItIntoView`,
  `testAWordTypedAcrossTheBreakDrawsItsHyphenToTheLineEndAndInFrontOfTheNextSyllable`,
  `testAnUnderscoreOnTheLastNoteDrawsAMelismaOnTheNextLine` and
  `testBothLinesHighlightEachNoteOfAMelismaAcrossTheBreakWhilePlaying`. Pass 32 changed and added the parts of
  `MessagesPanelDriver`, `MessagesPanelTest` and `ChangeReportTest` that check a row's drawn text and
  place, with the fixture `SongFixture.RETIRED_ACCIDENTAL`; the rest of each is untriaged.
- **→ Pass 25p.** Pass 25a changed how `LyricEditor` builds on its base class, `BaseTextField`. The field
  calls two protected methods when the focus changes, and the editor overrides both
  (`ui/component/LyricEditor.java:477`, `:483`). `editingFocusLost` calls `finish()` and not `super`, so the
  editor posts `TextEditingDidChangeNotification(TextEditing.ENDED)` itself in `dismiss` (`:1115`). Whether
  that post stays there is this row's decision. The rule for typed text is `LyricEditor.FirstWordFilter`
  (`:514`), which extends the shared `EditFilter`. It cuts a paste to its first word with no beep, and it
  beeps when it refuses an edit.
- **→ Pass 25x.** `MenuWillOpenNotification` is posted by `BasePopupButton.popupMenuWillBecomeVisible`,
  and no handler takes it as its parameter type. Unless a catch-all handler reads it, it is dead.
- **→ Pass 25q, Pass 25r, Pass 25v.** Two decisions of pass 13 bind the score components. The
  first binds row 25q. The second binds rows 25r and 25v.
  - The live pitch drag is `dom/ProvisionalPitchShift`: `moveBy` writes staff positions only, so
    no accidental sign changes while the mouse moves, and `commit()` records one undo step across
    every line of the group. `commit()` records nothing and leaves no undo step when the last
    `moveBy` distance is zero, so a caller commits at every release and never tests for movement
    itself. It has no `abort()`, because nothing cancels a drag. It has two callers:
    `NoteDragHandler` holds one from the press to the end of the drag
    (`ui/component/score/NoteDragHandler.java:227`, `:151`), and `PitchShifter.shiftPitch`
    (`ui/component/score/PitchShifter.java:42`) makes, moves and commits one for an arrow key. A
    cancelable drag adds the abort to the type, never a second live-write path in the UI.
    `ProvisionalPitchShift.of` (`dom/ProvisionalPitchShift.java:55`) adds every note tied to a given one, so a
    caller passes `Line.notesIn` (`dom/Line.java:466`) and collects no tied notes itself.
  - The previews write their detached copies through `ElementWrite.writeDetached`
    (`ui/component/score/PreviewElementInserter.java:278-279`,
    `ui/component/score/PreviewElementManager.java:788`, `ui/action/NoteEntrySelection.java:59`, `:61`), and
    `ScoreViewController.invalidateMetadataViews` (`ui/component/ScoreViewController.java:425`) is
    an exhaustive switch over the `DocumentMutation` records, so the planned editor for the under,
    Bangla and translated lyrics (`TODOS.md`) classifies its record there, as will an editor of the
    footnotes or the row height adjustment, which no plan names yet. `LyricsChange`, `FootnotesChange`
    and `RowHeightAdjustmentChange` have no edit that makes them today. The only reader of the row
    height adjustment is `HeaderBuilder` (`io/musicxml/HeaderBuilder.java:208`), so it changes nothing
    on screen; *Settled promises* (*Spacing*) states that it stays so until a UI edits it.
- **→ Pass 25q, Pass 25s, Pass 25v.** Pass 23h gave the drag of notes one owner. `ScoreView` holds the only
  `NoteDragHandler` (`ui/component/ScoreView.java:164`), and `NoteDragHandler.end`
  (`ui/component/score/NoteDragHandler.java:264`) is the one end of a drag. The release calls it, and so does
  `ScoreView.finishPendingEntry` (`:635`). A listener that exists only during a drag calls it when Swing did not deliver the
  release (`NoteDragHandler.java:232`, `:246`); no test covers that case, because no gesture reaches it.
  While a drag is open, a command does nothing. Two places keep that rule, and both ask `ScoreView.isDraggingNotes`
  (`:382`): `ScoreView.processKeyEvent` (`:387`) for each key, and `UIAction.actionPerformed`
  (`ui/action/UIAction.java:491`) for each action. Do not add the drag to the enabled state of an action, because each press
  on a note would then make the toolbar flicker. A quit is the exception, because the app cannot tell Cmd+Q from a logout: it
  ends the drag, records the move and asks whether to save. *Settled promises* (*Dragging notes*) holds this decision.
- **→ Pass 25q, Pass 25s, Pass 26f11.** These e2e tests of pass 23h are untriaged:
  `PitchMoveSignsTest.testACommandDuringADragDoesNothingAndTheDragGoesOn` and
  `testClosingTheWindowDuringADragRecordsTheMoveBeforeItAsksToSave` (25q),
  `MouseSelectionTest.testAClickOnANoteOfASelectedRangeSelectsOnlyThatNote` (25s), and
  `PlaybackTest.testThePreviewOfANewPitchEndsTheEarlierOne` (26f11), which reads the messages of a preview through
  `ui/playback/PreviewRecorder`, a `Receiver` that takes the place of `MidiController.midiReceiver`.
- **→ Pass 25q, Pass 25r.** `e2e/PitchMoveSignsTest` and
  `e2e/PreviewTest.testThePreviewFollowsThePointerWithItsDotAndSignAndTheStatusBarNamesEachPitchOnce` are
  untriaged: their subjects are the signs after a pitch drag or an arrow-key move (25q), and the hover
  preview (25r).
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
  `ui/playback/PlaybackController` (row 26f11), `ui/action/Actions` (row 24j), `ui/component/score/PreviewElementManager` (row 25r)
  and `MainFrame`'s `InstanceHolder` (row 25z). `ui/dialog/VisibleDialogs` is already an object,
  which `MainFrame` builds, so its constructor takes the `MessageCenter` here. `dom/Song` builds its own `EditSession`
  (`dom/Song.java:106`, `:136`), so the instance reaches `EditSession` through `Song`. "A handler
  that throws is fatal" is one line of wiring and gets no test. Pass 30's entry on the fatal-error
  path is unaffected.
- **→ Pass 24j, Pass 25r, Pass 25z, Pass 26f11.** Each of these rows owns a static sender on
  the message bus (see the **→ Pass 28e** entry on the bus as an object): `Actions` (24j), `PreviewElementManager` (25r), `MainFrame`'s `InstanceHolder` (25z),
  `PlaybackController` (26f11). Decide whether the class is
  an object; if so, hand it its collaborators through its constructor, the `MessageCenter` among
  them.
- **→ Pass 25z.** `MainFrame.performStartupAction` (`ui/component/MainFrame.java:420`) is `static`,
  and its one caller is the static `MainFrame.main` (`:293`). It reaches the frame through
  `getInstance()` at `:429` and `:435`, to call `showOpenDialog()` and
  `openFile(File)`. Whether the startup action belongs to the frame object, and with it this
  `getInstance()` route, is the question of `MainFrame`'s `InstanceHolder` (`:440`) in the entry
  above.
- **→ Pass 24d.** Pass 20a gave the selection two queries for its elements, both on
  `SelectionCoordinator`. `getSelectedElementRange` counts a selected line as all of its elements;
  `getRangeInLine` answers null for a selected line. Both answer a `dom/ElementRangeInLine`, which is a run of
  elements on one line, selected or not. An operation takes the query that states whether it accepts a selected
  line. `RangeQueries.canChangeTempo` and `canChangeBeat` are there because a question about what a run may
  become belongs in `RangeQueries`, and not on `ElementRangeInLine` or on the coordinator.
  `NoteElement.acceptsStemDirection` is the one statement of which notes a stem command changes.
  `MusicEditOperations.modifyStemDirection` (`ui/MusicEditOperations.java:434`) turns whole stem groups: a beam, or
  a note that no beam joins. `dom/StemGroup.groupsOf` (`dom/StemGroup.java:44`) states which notes turn together.
- **→ Pass 24d.** Pass 20b made `MusicEditOperations` the holder of each question and each edit over the selection,
  the trill included: `canToggleTrill`, `selectionHasTrill` and `toggleTrill` (`ui/MusicEditOperations.java:410-420`).
  An action asks it, and imports no question of `RangeQueries`. An edit throws for a selection that its question
  refuses, so an action gates each route to its edit. `RangeQueries.HairpinResolution`
  (`ui/selection/RangeQueries.java:405`) keeps `nameKey` and `tooltipKey`, because `HairpinAction` and
  `addHairpinToSelection` must name one edit in the same way. A sealed answer, such as `TieToggle` or `TrillToggle`,
  gets no common type with the others: the cases differ, and no caller reads what they share.
- **→ Pass 24d, Pass 24j, Pass 25x, Pass 26f9.** The command that makes a tuplet or changes its number is
  `makeTuplet` (`ui/MusicEditOperations.java:304`), and `Actions.TUPLET_ACTIONS` lists its six actions. It is not a
  toggle: the number that is already there does nothing. What the menu shows is a `TupletMenuState`, which checks a
  number only when the selection is exactly that tuplet (*Settled promises*, *Tuplets*).
- **→ Pass 25v.** `Insertion` (`ui/edit/Insertion.java`) holds the placed
  `StaffElement` and derives the line and the index from it, because a modification rule can delete an element
  beside it when the edit closes. `LastInsertion.songDidChange` (`ui/edit/LastInsertion.java`) keeps a pending
  insertion only while its element has a parent line. The four edits at the last insertion are statics of `MusicEditOperations` that take an `Insertion`:
  give none of them a line with an index. `e2e/LastInsertionTest` tests the keys that make these edits.
- **→ Pass 25v.** The state of the tuplet menu is in a `SelectionCache` of `SelectionCoordinator`
  (`ui/selection/SelectionCoordinator.java:76`, `:464`), and `invalidateSelectionCaches` (`:468`) clears it. Hold no
  answer about the selection in a field of `ScoreViewController`. `SELECTION_REVALIDATION_PRIORITY`
  (`ui/component/ScoreViewController.java:118`) is there only so that the selection is corrected before any other
  handler of a song change reads it.
- **→ Pass 25o.** Pass 20b added `testADynamicNotePastedInsideAHairpinArrivesWithoutItAndOneUndoRemovesTheNote` and
  `testATupletOverTwoTupletsReplacesThemReportsItAndOneUndoRestoresThem` to `e2e/ChangeReportTest`. They are
  untriaged, as the rest of that class is.
- **→ Pass 25s, Pass 25v.** Two decisions of pass 20a bind the callers of `SelectionCoordinator`.
  - A caller of a selecting operation announces the change with `ScoreView.selectionChanged()`. Only
    `revalidate` announces for itself. The operations do not announce, because a drag assigns at each mouse
    move and announces once at the release, and because `ScoreViewController.editSelection`
    (`ui/component/ScoreViewController.java:530`) clears the selection in a `whenAccepted` follow-up, which runs
    before the handlers of `SongDidChangeNotification` invalidate the layouts. It announces with
    `score.clearSelection()` after the edit (`:534`). No handler that fails on an earlier announcement was
    looked for.
  - What a mouse press leaves for the click is one value, `LineSelectionHandler.extensionTarget`, and the
    rubber band is one sealed value, `bandState`. `LineComponent` starts each press with `beginPress`, before
    every early return, and ends the band at every release. A new early return in the press goes after
    `beginPress`.
- **→ Pass 25v.** `e2e/ScoreModeKeysTest` and
  `e2e/CommandUndoTest.testTheCommandAddsItsMarkOverTheSelectionAndOneUndoRemovesIt`, with its cases for a tie, a first and
  second ending, a crescendo and a beam, are untriaged: their subjects are the mode keys of the score, and the span and tie
  edits that the score's actions request.
- **→ Pass 25r.** `PreviewElementManager.songDidChange` (`ui/component/score/PreviewElementManager.java:170-171`)
  runs at `HandlerPriority.BELOW_LOW` through `AFTER_LAYOUT_INVALIDATION_PRIORITY` (`:96`), and
  its Javadoc (`:92-95`) needs only "after `ScoreViewController`'s handler", which runs at
  `ABOVE_HIGH` (`ui/component/ScoreViewController.java:118`, `:282`, `:283`). Pass 14a checked
  `reanchorPreviewElement` and the handler that is now `LastInsertion.songDidChange`: nothing the reanchor
  read was written by a `LOW` handler there. Pass 22 did not repeat the check, and the reanchor now also
  reads `GraceEntry.hostPreviewOn`. These `SongDidChangeNotification` handlers were not traced:
  `ui/component/TupletPopupButton.java:69` (`LOW`), `ui/action/TrillAction.java:86` (`LOW`),
  `ui/action/TupletAction.java:107` (`LOW`)
  and `ActionReflector.songDidChange` (`ui/action/ActionReflector.java:142`, `LOW`). At one level their order is undefined. `BELOW_LOW` has no other
  production use, so a move to `LOW` deletes the level.
- **→ Pass 24j.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers: `ui/action/Actions.java:369` (24j), and
  `ui/action/ActionReflector.java:64`, which is reviewed.
- **→ Pass 25n, Pass 25o, Pass 25r, Pass 25v, Pass 25w, Pass 25x, Pass 25y, Pass 25z.** The bus holds a
  process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers: `ui/component/score/LintCalloutController.java:75` (25n),
  `ui/component/ReportPanel.java:179` (25o), `ui/component/score/PreviewElementManager.java:104` (25r),
  `ui/component/ScoreViewController.java:152` and `ui/component/ScoreView.java:223` (25v),
  `ui/component/StatusBar.java:91` (25w), `ui/component/TupletPopupButton.java:49` (25x),
  `ui/component/ModeCycleButton.java:61` (25y), `ui/component/MainFrame.java:241` (25z).
- **→ Pass 26f9.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges its caller decides only whether the listener has an owner, not whether it stays
  reachable. The caller: `ui/platform/mac/MacNativeMenuController.java:56`.
- **→ Pass 26f9, Pass 26f11, Pass 25v.** Pass 28a made the property of a preference the only report of its
  change, so no notification on the bus names a preference. `MenuController` follows
  `RecentDocumentsManager.recents()` (`ui/menu/MenuController.java:83`), `PlaybackController` follows the
  volume and the computed value `CHOSEN_SETTINGS` (`ui/playback/PlaybackController.java:112`, `:140`), and
  `ScoreViewController` follows `PAGE_SIZE` (`ui/component/ScoreViewController.java:145`), each through a
  process `Bindings` of its own. The body of `CHOSEN_SETTINGS` reads property objects and never `Prefs.get`,
  because a computed value cannot see such a read.
- **→ Pass 26f10.** No test covers that a change of the volume preference reaches the synthesizer.
  `MidiController.applyVolumeFromPrefs` (`ui/playback/MidiController.java:387`) does nothing without an open
  receiver, and the observer that calls it registers only when the main window starts. `chosenProgram` (`:188`)
  reads the store, and `programFor` (`:200`) takes the `MidiProgram` that the key decoded.
- **→ Pass 26f11, Pass 26f9.** Two e2e tests that pass 28a added are untriaged:
  `PlaybackTest.testTogglingPlayWithRepeatsOnASongWithUnbalancedRepeatsDisablesAndEnablesPlay` (26f11), and
  `OpenFileTest.testAnOpenedFileIsListedInOpenRecentAndOpensAgainFromThere` (26f9).
- **→ Pass 26f10.** `prefs/PrefsKey` imports each value type from the package that owns it, so
  `Appearance` stays in `ui` and `PlaybackVolume` in `ui/playback`. A move of the types into `prefs` was
  refused, because `MidiProgram` cannot move with them, and so was a key declared beside its type, because the
  store then has no list of keys and cannot write each default.
- **→ Pass 25v.** `ScoreViewController.songDidChange` collects the lines a change reaches in its
  own loop over `batch.mutations()` (`ui/component/ScoreViewController.java:378`), and
  `invalidateLyricTextViews` filters the batch in its own loop (`:453`). Pass 14b refused a
  method on `MutationBatch` that folds a caller's function over the mutations: its whole
  contract would come from the function, so the batch would own no invariant in it. The
  per-mutation reaches have their owners, `dom/TieReach.reach` and `KeyInheritance.keyMoveReach`.
  `MutationBatch` takes a query only when it can be stated without a caller, as `linesTouched`,
  `deletes` and `hasMutationOf` are.
- **→ Pass 25n, Pass 25o, Pass 25v, Pass 25x, Pass 25z.** The types of these rows that read the
  notifications below are `LintCalloutController` (25n), `ReportPanel` (25o), `ScoreView` and
  `ScoreViewController` (25v), `TupletPopupButton` (25x) and `MainFrame` (25z).
  `DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification` hold no
  song, and `LintInputsDidChangeNotification` holds no state
  (`message/notification/LintInputsDidChangeNotification.java:26-28`). Pass 14b removed the
  song because no handler of the three read it; the song is on `SongDidChangeNotification`,
  which is posted with the mutations of that song. A handler of a load reaches the new song
  through the view. A pass gives either notification a song only together with a handler that
  reads it.
- **→ Pass 23f.** The `/check` of pass 16d1 (commit d88aa4fb1) changed
  `ui/dialog/fontchooser/panes/SizePane`. `SizePane` takes its bounds from `FontSize.MIN` and `FontSize.MAX`.
- **→ Pass 25v (Score view).** `ScoreView.openFile` (`ui/component/ScoreView.java:280-346`) is the one
  place that turns a `SongLoadResult` into an alert: one exhaustive `switch` over the ten results, each case
  writing its own log line and yielding `refuse(...)` (`:349`), which shows the error alert under
  `Strings.ALERT_TITLE_FILE_ERROR` and returns `false`. Pass 16e kept it so, and rejected two alternatives: a
  wrapper type around the load result (only this method would read it, and it would dispatch the same cases
  again), and a result variant for a line wider than every page (`PageModel.fitsEveryPageSize`, tested in the
  `Success` case at `:288`), which would give `io` its first dependency on `layout`. `Success` means "the file
  reads", not "the file opens". Do not add a second switch, a wrapper, or an alert with its own title: the
  title is a settled promise (see *Files that cannot open* in *Settled promises*). `OpenFileTest` holds
  three methods for a refused file on purpose: one that proves the wiring (an invalid MusicXML file), the line too wide for every
  page (the one refusal of a file that loaded), and a foreign file that names no software (the one case that
  chooses its text). `SongFileLoaderTest` proves which result each file gives. Add no e2e method for another
  result, and no unit test that lists the alert of each result: choosing a message for a result is display
  wiring.
- **→ Pass 25z (Main window).** `ui/dialog/PlatformFileDialog` alone shows the Open and Save As windows, and owns
  their titles and filters. Pass 23j made each of its methods take the `MainFrame` and show its window inside
  `MainFrame.holdOpenRequests` (`ui/component/MainFrame.java:1022`), so no caller can show one without the hold on
  `OpenRequests`. `OpenRequests` stays package-private for this reason. The two calls are at `MainFrame.java:999` and
  `:1100`. The e2e tests `SwingFileChooserTest.testReplaceAtTheSaveAsQuestionWritesTheFileThatTheAddedExtensionNames`,
  `SwingFileChooserTest.testCancelAtTheSaveAsQuestionReturnsToTheWindowAndWritesNothing`,
  `SwingFileChooserTest.testTheOpenWindowStartsInTheFolderOfTheLastSaveAs` and
  `SwingFileChooserTest.testTheOpenWindowOffersAllSupportedFilesFirstThenEachFormat` are untriaged. A failed save stays one
  `IOException` out of `SongFileWriter.write` with one handler in `MainFrame.writeSong`: pass 16e refused a
  sealed result for the save, because a caller that ignores a returned value compiles and would go on to
  `document.markSavedTo`.
- **→ Pass 24g (File commands), and pass 25z for `MainFrame`.** Except for the files that the command line
  names, no code asks whether a file exists before it opens it. The command line asks, because which file opens
  depends on it: `MainFrame` separates the missing files, `ScoreView.reportMissingFiles`
  (`ui/component/ScoreView.java:352`) shows one alert for them, and the first file that exists opens. `OpenRecentAction.performAction` (`ui/action/OpenRecentAction.java`) and the
  `OPEN_MOST_RECENT` case of `MainFrame.performStartupAction` (`ui/component/MainFrame.java`) only call
  `MainFrame.openFile`; `SongFileLoader` answers `SongLoadResult.FileNotFound`, `ScoreView.openFile` shows
  the alert, and `MainFrame.openFileAndUpdateRecents` drops the file from the recents. Pass 16e deleted an
  existence check from each, because a file can vanish between a check and the read, and each check showed
  its own alert. Do not add one back: the *Settled promises* lines on a missing file depend on it.
- **→ Pass 25v.** *Settled promises* (*Page and display*) says that a score at 100% is life-size on
  every display. Each conversion of `ViewScale` (`ui/ViewScale.java`) holds `DISPLAY_FACTOR`, which comes
  from `GraphicUtils.physicalDpi()`, the physical dpi of the main display when the app started. A window on
  another display, or a main display changed while the app runs, is not life-size. The score view
  decides whether its scale follows the screen that holds its window, as MuseScore's does
  (`QScreen::physicalDotsPerInch` of the window's screen).
- **→ Pass 25.** `Beaming` is passed beside its `NoteElement`. Do not add a type that pairs the
  two, and do not pass `@Nullable Beam` in its place. A caller that holds a note on no line states the answer
  itself (`PreviewPlacement.onElementXSs`, `layout/PreviewPlacement.java`;
  `ui/component/score/GraceGlissandoPreviewOverlay.java:61`; the preview note, for which
  `ElementFrame.Preview.beaming` answers `UNBEAMED`), so a pair would have to accept any `Beaming` for any note,
  and a wrong pairing would still compile.
- **→ Pass 25r.** `e2e/LineOverlayTest` was added by pass 19b. It checks that the
  component of an overlay covers every pixel that the overlay paints, which is the contract of
  `LineOverlayComponent.PlacedInk.boundsSs`, for the preview element and
  the preview glissando. The pass also changed `e2e/PixelCapture` (it paints a component into an image
  with a margin) and `e2e/ScoreDriver`: `awaitHostCanBePlaced` waits until a grace note can take its host.
  `LineOverlayTest.testTheGlissandoRunsFromTheGraceNoteToTheHost` failed one time before that wait existed
  (seed -1016183275521521532): no glissando overlay showed. The cause is not confirmed. One state fits it:
  the release of the mouse button had not reached the application, and no glissando shows while the button
  is down. `ScoreDriver.isGraceEntryInProgress` is true also while the button is down. If the method fails
  again at the overlay, its message says whether a host can be placed, whether the preview is visible, and
  where it is.
- **→ Pass 25r, 25s.** `e2e/StaffHeaderPointerTest` was added by pass 18h and is untriaged: its subject is
  the preview, a pending paste and a drag over the staff header.
- **→ Pass 25r.** `e2e/BarlineClickTest.testAClickReplacesTheBarlineBeforeACautionaryWithADoubleOneAndBack`
  is untriaged: its subject is the click that replaces the barline of a cautionary.
- **→ Pass 25r.** `layout/LayoutElementMemo` is the one holder of a measured place, for one layout and
  one element. `PreviewElementOverlay` and `InsertionMarkerOverlay` each hold one of `layout/PreviewPlacement`, and
  `ui/edit/GraceEntry` holds one of `layout/InsertionPlacement`. Add no other cache of a place, in `LayoutHitTester` or in
  `LayoutResult`. A change of the preview element in place must reach the overlays as a change that calls
  `RecordedInkOverlay.markInkStale()`, never as a move alone, or the held place is stale. An override of `markInkStale()` calls
  super. `PreviewElementOverlay` places its element in the layout that its preview holds, not in the current
  layout of the line. `InsertionMarkerOverlay` never invalidates, because nothing changes its crotchet.
- **→ Pass 25r.** `layout/PreviewSlot` names where a preview is: `OnElement` or `Beside`. `LayoutHitTester.previewSlotAt`
  answers it one time for each mouse event, and `PreviewElementManager` stores it in the hover, so the click changes the
  element that the preview is drawn on. Do not search for the element again at a click or in an overlay.
  The slot belongs to the layout of the last mouse event. `PreviewElementManager.reanchorPreviewElement` must therefore drop
  the hover before its `validate()`, which places the overlays on the new layout.
  The press on a grace note asks for no room check of its own: the check in `PreviewElementInserter` is the only one.
- **→ Pass 25r, Pass 25s.** `LineComponent.mouseMoved` and `PreviewElementManager.placeUnderPointer` both decide whether
  the line under the pointer shows a preview. A new condition in one must be in the other.
- **→ Pass 25s.** Only `SweepRange.band` makes the band of a drag (`layout/SweepRange.Band`). The band gives its two ends
  and the elements that it touches, so `ui` clamps and orders nothing. `LineRenderer` and `LineComponent` read it.
- **→ Pass 25r, Pass 26f9.** These e2e tests of pass 23a are untriaged:
  `PreviewTest.testThePreviewStandsUnderThePointerAfterADialogCloses` (25r); and the five methods of `OpenFileTest`
  whose names start with `testASongRequested` or `testTwoSongsRequested` (26f9).
- **→ Pass 25r.** `e2e/PreviewTest.testThePreviewStandsUnderThePointerAfterADialogCloses` failed once in pass 23a and
  then passed twice, with no change to the app. In the failed run the dialog closed and no line showed a preview. The
  cause is not known: a movement of the real mouse, or `PreviewElementManager.dialogVisibilityDidChange`, which reads
  `scoreView.getMousePosition()` immediately after the window is disposed. That method answers null when the system
  still places the closed window under the pointer, and the preview is then taken down until the mouse moves. When the
  test fails again, log the pointer in that handler and each enter and exit of a line, before any change.
- **→ Pass 25z.** `ui/component/OpenRequests`, which `MainFrame` builds, holds each file that the system asks the app to
  open until the main window shows and no modal window or native file dialog is up. It opens them at
  `WINDOW_CLOSED`, and not from a handler of `DialogVisibilityDidChangeNotification`, because that handler runs inside the
  OK of the dialog. `MainFrame.performStartupAction` does nothing while a request waits, which depends on
  `OpenRequests.start` opening the requests in a later event than `MainFrame.showWindow`.
- **→ Pass 24e, Pass 25r.** Pass 18o added three e2e tests of an edit on a line with no room:
  `SelectionActionStatesTest.testAFallOnALineWithNoRoomForItShowsAnAlertAndAddsNothing` (24e),
  `PreviewTest.testAClickOnALineWithNoRoomShowsAnAlertAndEntersNothing` and
  `GraceEntryTest.testAPressOnALineWithNoRoomForTheGraceNoteShowsAnAlertAndEntersNothing` (25r). All are untriaged. Each opens
  the fixture `overfull-line.musicxml`, which shows a modal warning when it opens, so a test on it calls
  `DialogDriver.dismissOverflowWarning` first.
- **→ Pass 25q, Pass 25s, Pass 25v.** `hit/HitTarget` is the one name of a thing on a staff line,
  for a click and for the selection. `Selection.Target` stores its `Selectable` part and the line, and
  `Selectable.isLiveOn` stays on the target. A selected line is the shape `Selection.WholeLine`, and
  `HitTarget.StaffLine` is not `Selectable`. Do not add a second hierarchy in `ui/selection`: each kind
  would repeat the components of a `HitTarget` kind, with a conversion at each boundary. The five span
  kinds (`Hairpin`, `Ending`, `Beam`, `Trill`, `Tuplet`) and the four kinds that name a place on an
  element (`Lyric`, `Slide`, `Articulation`, `Attachment`) have no common supertype below `Selectable`, so
  that a new kind does not compile until each consumer decides what to do with it. What a press, a
  double-click or Delete does stays a switch at the consumer, because `hit` imports no UI type.
  A slide target is made only by `HitTarget.ofSlide(note)`: the constructor of `Slide` is private, and the
  glissando of a grace note is a `GraceGlissando`, which is not `Selectable` and holds no note.
  `HitRegistry.hitTest(Point2D.Double)` is the one point query; the pair of a shape and a target is private
  to the registry, so no caller holds a region. A "?" is the kind `MissingLyric`, not `Selectable`.
  `Slide.requireSlide` and `Attachment.requireAttachment` hold the one throw for a target whose occupant is
  gone; a consumer writes none.
- **→ Pass 25s.** `e2e/ScoreMarkSelectionTest`, the driver `e2e/HitRegionDriver`, and
  `testABelowStaffAnnotationMovesTheNextLineDown` and
  `testTwoLinesTypedWithBelowStaffSelectedAreKeptAsTwoLines` of `e2e/AttachmentDialogTest` are untriaged:
  their subject is the press on a mark of the score.

- **→ Pass 25p.** Pass 26a added `e2e/ThemeChangeTest`.
  `testTheOpenLyricFieldLooksTheSameAfterAThemeChange` is untriaged.
- **→ Pass 28e.** A key of the generated `songscribe.Strings` is a `String`. Literal text passed as a title
  key to `OptionDialogs` or as the key of a `LocalizedMessage` compiles, and so does a message with more or
  fewer arguments than its pattern has placeholders. Only the generator of `Strings`
  (`build.gradle.kts:131-133`) can make a key type that no call site can construct. Pass 26c refused a key
  type declared in `ui`, because its constructor would accept any text.
- **→ Pass 25v, Pass 25z.** Pass 26c added e2e tests that are untriaged, because their subjects belong
  to these rows: `e2e/PasteBreathMarkPromptTest`, for the
  question of a paste that starts with a breath mark (25v); and the cases of `e2e/SaveFileTest` for Cancel
  and Escape on Revert to Saved, for Cancel on the question of File > New, and for the refusal of Print (25z).
- **→ Pass 28e.** The build finds a key of `Strings` that nothing reads by a search of `src/main/java` for the
  text `Strings.<CONSTANT>` (`codegen/src/main/java/songscribe/codegen/CheckConstantUse.java`). The match is
  textual on purpose: javac inlines the constants, and an annotation processor sees only the units that are
  compiled again.
- **→ Pass 25s, Pass 26f11.** `LineHighlights.Playing(line, noteIndex)` (`ui/renderer/LineHighlights.java:56`) is
  kept across paints, so the index can be stale: keep the `hasIndex` tests (`:66`, `:179`). `Playing.linesReached`
  (`:102`) is the one statement of the lines to repaint in playback (`PlaybackController.java:161`), and must grow
  with the color rule. `LineComponent.drawnLayoutResult`, which can be displaced, is for painting alone
  (`LineRenderer.java:115`); hit tests, insertion measuring, overlays and `LyricEditor` read the
  committed layout (`getLayoutResult`, `requireLayoutResult`, `requireHitRegistry`).
- **→ Pass 25p, Pass 26f11.** Pass 19c added `testTheHyphenThatEntersALineLightsWithTheSyllableOnTheLineAbove` and
  `testTheSyllableStaysLitWhileATiedNoteOnTheNextLinePlaysAndItsFirstNoteDoesNot` to `e2e/LyricEditorTest`, and
  changed the playback helpers of that class. Pass 18k changed `LyricEditorDriver.openLyricEditorOn`, which now
  asserts that the click selected a note and that Edit Lyric is enabled. All are untriaged. The class and its lyric fixtures are the subject
  of 25p; what stays lit during playback, which the two cases and the helpers test, is the subject of 26f11.
- **→ Pass 25r.** `e2e/GraceEntryTest.testAnEndingFollowsItsNotesWhileTheHostIsPreviewed` was added by
  pass 19c, which also changed `e2e/ScoreDriver` and `e2e/HitRegionDriver`. Pass 22 triaged
  `GraceEntryTest`; the changes to the two drivers are untriaged. The preview under the pointer, for which
  the line is drawn displaced, is the subject of 25r.
- **→ Pass 25r.** `e2e/LineOverlayTest.testThePreviewArticulationsStandWhereTheInsertedNoteDrawsThem` was added by pass
  19e and is untriaged.
- **→ Pass 25r, Pass 25s.** Measure the ink of text with `TextMeasurement.inkBounds`,
  never with `getVisualBounds` of a glyph vector, which rounds to 1/64 of a unit.
  `RecordingGraphics2D.drawGlyphVector` records the rounded outline. That is correct only while a preview records
  no text but Bravura glyphs.
- **→ Pass 25r.** Pass 19d added the hairpin case to
  `e2e/ScoreMarkSelectionTest.testAClickOnAMarkThatSpansNotesSelectsItAndDrawsItSelected`, which now also checks the color of the
  selection, and `HitRegionDriver.hairpinTarget`. Both are untriaged.
- **→ Pass 25s.** `LineComponent` holds its layout and the hit registry of that layout as one value, `CommittedLayout`,
  so neither can be of an older layout than the other. A null one means that the line must be laid out, and
  `requireCommittedLayout` is the one read that makes it. Add no flag for a layout that is out of date.
- **→ Pass 25n, Pass 25s.** `LintMarkGeometry.boundsSs` (`layout`) is the one rule for the rectangle of a lint mark, and
  the e2e driver of the Messages panel calls it. `LintMarkHit` stays package-private.
- **→ Pass 25v.** Pass 18m moved the scroll helper of `e2e/ZoomTest` to
  `ScoreDriver.scrollToAQuarterOfTheViewWidth`. The change is untriaged.
- **→ Pass 25r, Pass 25s.** Pass 18m added
  `e2e/PreviewTest.testAClickOnANoteThatAnOffsetMovedAnotherNotePastReplacesThatNote`, and to
  `e2e/ScoreMarkSelectionTest` the two tests of a click between a mark and what it clears. All are untriaged. The
  fixtures `moved-marks.musicxml` and `articulation-below-note.musicxml` serve `scripts/compare-rendering.sh` too.
- **→ Pass 25v.** Pass 21 put every rule of what a paste lands in `dom`. `Fragment.preparePasteAt`
  (`dom/Fragment.java:131`) gives a `FragmentPaste.Outcome`, and `FragmentPaste.prepare` (`dom/FragmentPaste.java:181`)
  decides both halves of the breath-mark rule from what the paste replaces. Put no such rule back into
  `ScoreViewController.preparePaste` (`ui/component/ScoreViewController.java:732`), which keeps only the alerts, the
  confirm, the fit gate and the question about the starting mark.
- **→ Pass 25v.** `FragmentPaste.land` and the landing of `ScoreViewController.PastePreparation.Ready`
  (`ui/component/ScoreViewController.java:702`) run once, on the line as it was. Pass 21 kept this as a contract, with no
  flag: each caller lands in the edit that follows the preparation. Fresh clones inside `land` are refused, because the
  step that sets the starting mark holds an element that the preparation saw.
- **→ Pass 24e, Pass 25v.** `PasteAction` (`ui/action/PasteAction.java:53`) asks `ScoreView.hasClipboardContent`
  (`ui/component/ScoreView.java:896`), a yes or no. An empty clipboard has one form, a clipboard with no fragment, and
  `ClipboardManager.requireFragment` throws on it. No `Fragment` is empty.
- **→ Pass 24d, Pass 26f9.** Each action of the Notation menu states in its own rules that a selected line turns it off, with
  `AvailabilityRules.onSelectedLine(LineRule.DISABLES)` (`ui/action/AvailabilityRules.java:45`). `NotationMenu` sets nothing on an
  action, by a decision of pass 24a, because the rule then does not depend on whether the menu was built. An action that a
  later change adds to the menu must state the rule itself.
- **→ Pass 25v.** Pass 26e added `testADurationChosenForASelectedNoteReplacesItAndOneUndoBringsItBack` to
  `e2e/CommandUndoTest`. It is untriaged.
- **→ Pass 25s.** Every renderer that `LineRenderer` calls is now a class of static methods. `AttachmentRenderer.render` and
  `LyricTextRenderer.render` take no element: the frame names it, and `ElementFrame.InLine.element(invariants)` answers it, so
  an element and an index cannot disagree. `ArticulationRenderer.render` keeps its note, because its frame can be a `Preview`,
  which has no index: do not give the three calls in `LineRenderer.renderAttachmentsOf` one form.
- **→ Pass 25s, Pass 25r, Pass 26f11.** The color of a mark comes from one set of facts. `LineHighlights.decorationFacts`
  collects them, a caller can add its own, and `LineHighlights.colorFor` applies the order of `ColorPriority`: playing,
  selected, insertion preview, lint. Return no color on the first fact. By a decision of the user (*Settled promises*,
  *Attachments and playback*), the playing color wins over the selection color for each mark that lights up with a note.
- **→ Pass 25v, Pass 25p.** `LineInvariants.editedLyricElement()` (`ui/renderer/LineInvariants.java`) is the one answer to which
  syllable the open lyric editor hides. It is `null` also when the editor holds another script than the one shown. The two
  scripts cannot differ now, because `ScoreView.setActiveScript` has no caller. The pass that gives it one must
  decide what an open editor does when the shown script changes, because `setActiveScript` does not close it.
- **→ Pass 26f11, Pass 25p.** Pass 19h added `e2e/PlaybackTest.testASelectedMarkIsDrawnInThePlayingColorWhileItsNotePlays` (26f11),
  and moved the helper `readWhilePlaying` from `e2e/LyricEditorTest` (25p) to `e2e/PlaybackDriver` (26f11). All are untriaged.
- **→ Pass 25r, Pass 25v.** `PreviewElementManager` owns the whole preview: the element, its place, whether it shows,
  and the report to the status bar (`PositionedPreviewDidChangeNotification`). Put none of it back into
  `EditModeManager` or `ScoreView`. Three rules bind the class. `setPreviewElement`
  (`ui/component/score/PreviewElementManager.java:161`) discards the measured place of a grace note's host before
  it places the preview. Each path that changes the preview tells the overlays exactly once.
  `renewPreviewElement` (`:182`) stays apart and places nothing, because after an insertion the layout does not
  hold the placed element yet. A visible preview is not always placed, so derive no place from the visibility.
- **→ Pass 25s.** The press decides who gets the click. `PressOwner` (`ui/component/score/PressOwner.java`) is
  `GRACE_NOTE`, `HOST`, `PLACEMENT` or `ORDINARY`. `LineComponent` holds the owner of its last press, and
  `LineComponent.clicked` (`ui/component/score/LineComponent.java:420`) gives the click to that owner only. When the
  interaction of the owner is over, the click does nothing. Both `pressed` (`:622`) and `clicked` ask whether the
  score plays before the event reaches an entry or a placement. Add no flag for this to `GraceEntry` or
  `InsertionPointMode`.
- **→ Pass 25r, Pass 25s.** `GraceEntry.hostPreviewOn(LineComponent)` (`ui/edit/GraceEntry.java:280`) is the one question
  about the preview of a host. It answers null for a line that does not hold the grace note. Do not split it
  into questions for the index, the place and the line.
- **→ Pass 25r, Pass 25v.** What the next click enters has one owner, `EntryState` (`ui/edit/EntryState.java`),
  which `EditModeManager.getEntryState()` answers. It holds an immutable `EntryChoices`: the element type, rest mode, the dots, the
  accidental and the articulations. An action that chooses a part of it implements `UIAction.EntryChooser`
  (`ui/action/UIAction.java:181`) and calls `choose()`, which posts `EntryStateDidChangeNotification` (`ui/edit/EntryState.java:62`).
  `ScoreViewController` (`:150`) rebuilds the preview element from it, and `ActionReflector` (`:80`) the check marks. A check
  mark only shows the entry state or the selected run: never read one to find what the next click enters. A new
  decoration of a new note goes into `EntryChoices`, and `NoteEntrySelectionTest` takes its cases from the enums.
- **→ Pass 25y.** `ModeCycleButton` writes no check mark, because each `ModeAction` sets its own. It takes its enabled state from `Actions.SELECT_MODE_ACTION`
  (`ui/component/ModeCycleButton.java:55`), and computes none. Do not make it follow `CYCLE_MODE_ACTION`, which is off
  while the user edits text, because M is a letter.
- **→ Pass 24j, Pass 25v, Pass 25z.** `Actions.initialize` (`ui/action/Actions.java:176`) needs
  `EditModeManager.init` to be complete. `ScoreView` calls that in its constructor
  (`ui/component/ScoreView.java:214`), after the overlay of the preview is installed, because
  `InsertionPointMode` adds its marker to the view when it is built.
- **→ Pass 25z.** Outside macOS, `MainFrame.installBackgroundHandlers` (`ui/component/MainFrame.java:495`) ignores a change
  between two windows of the app, except while `ActivationGate.isBackgrounded()` is true (`:528`), so that a refused paste
  is not cancelled by its own alert, and so that an alert that closes does not show the preview note 0.3 seconds later:
  each raise that the gate is told of leads to `MouseInputDidBecomeAvailableNotification`. No test covers it, because macOS takes the other path. It was not tried on
  another system.
- **→ Pass 25v, Pass 25r, Pass 26f11.** Pass 22 added these e2e tests, which are untriaged: in `PasteTest`,
  `testAReleaseAfterEscapeCancelsAPasteEntersNothingInEditMode` and
  `testTheModeButtonIsDisabledWhileAPasteWaitsForItsPlace` (25v); in `PreviewTest`,
  `testAChoiceMadeByKeyShowsInThePreviewUnderThePointer` and
  `testTheStatusBarNamesNoPitchOnceThePointerEntersTheHeader` (25r); and
  `PlaybackTest.testTheModeButtonAndItsShortcutAreOffDuringPlayback` (26f11).
- **→ Pass 26f9.** Every message to an AppKit object goes through `ObjC.onMainThread`
  (`ui/platform/mac/ObjC.java:496`), because the event thread is not the main thread of macOS.
  `MacNativeMenuController` reads the titles of the actions on its own thread, and discovers and changes the
  native items on the main thread (`ui/platform/mac/MacNativeMenuController.java:68`, `:79`). `onMainThread`
  waits for its work, through a list of run loop modes that holds `AWTRunLoopMode`: without that mode, the call and
  `LWCToolkit.invokeAndWait` block each other. Pass 26f2 refused a form that queues work and does not wait,
  because the title of the window would show in the wrong place at every start, and an exception would need its own path.
  The rule that a type of the package is for macOS only is stated once, in `package-info.java`.
- **→ Pass 25z.** Each event that places the title of the window on macOS 26 has one trigger: `showWindow` places it
  once after the window is visible, and then the listener of FlatLaf's button bounds does so when full screen
  starts or ends (`MainFrame.positionTitleAfterWindowControls`, `ui/component/MainFrame.java:740`). A failed
  measurement throws. Do not add a second trigger or a silent return. `MainFrame.setAppIcon` (`:524`) sets no icon on
  macOS, because the JDK would show it in place of the small picture of a minimized window in the Dock; no test covers
  this, and the icon was not tried on Windows or Linux. `e2e/TitleBarTest` is new and untriaged.
- **→ Pass 25r, Pass 26f9, Pass 25v.** Pass 26f2 added these e2e tests, which are untriaged:
  `PreviewTest.testAPointerAtRestOverThePreviewIsHiddenUntilItMoves` (25r),
  `AboutDialogTest.testTheAboutItemIsDisabledWhileADialogIsOpen` (26f9), and
  `OpenFileTest.testAFileThatNoLongerExistsShowsTheFileNotFoundAlertAndTheOpenSongStays` (25v).
- **→ Pass 25w, Pass 25x, Pass 25y.** `ui/component/AttachedPopup` (`AttachedPopup.java:38`) is the one owner of a menu
  that a button opens. It is not a button: `BasePopupButton` (`:44`) and `ZoomStatusBarPanel` (`:54`) each hold one,
  and so does `ChevronMenuButton`. Its `click()` (`:99`) shows the menu, or leaves it closed when the press of the
  same click closed it. It also gives a closed menu the colors of a new theme. Do not ask where the mouse is, and
  do not override `updateUI` for the popup, in a button.
- **→ Pass 25w, Pass 25x, Pass 25y.** Pass 25d added e2e tests, which are untriaged for these rows:
  `MenuButtonTest` (the barline button, 25x; the zoom percentage, 25y),
  and `LeafDrawingTest.testTheStatusBarAndTheToolbarDrawTheirSeparatorLines` (25j, 25w). No e2e test clicks the staff annotation
  button or the tuplet button.
- **→ Pass 25r, Pass 25s.** `TextMeasurement.inkBounds` answers a `font/InkBounds` (`InkBounds.java:29`), the extent
  of the ink of one line of text, and not a rectangle. `InkBounds.toRectangle()` is for a reader that joins the ink with
  other geometry. `BeatUnitCellRenderer` and `KeyCellRenderer` read it.
- **→ Pass 25r, Pass 25s.** `TextMeasurement.glyphVector` (`font/TextMeasurement.java:99`) applies the kerning of the font, as
  `drawString` does. A font whose glyphs must keep their own spacing turns kerning off, as
  `EndingBracketGeometry.ENDING_FONT` (`layout/EndingBracketGeometry.java:66`) does.
- **→ Pass 25z.** `UIUtils.hexRgb` (`ui/UIUtils.java`) is the one format of a color as `#rrggbb`.
  `KeyCellRenderer` and the title bar of `MainFrame` read it.
- **→ Pass 25t.** `TitleKind` keeps `songText` and `editorSection`, which only `TitleComponent` reads, because each is a
  function of the kind alone. `TitleText` stays a collaborator that `TitleComponent` and `TitlePreview` each hold,
  because the two have no common base.
- **→ Pass 25t.** `TranslationComponent.render` (`ui/component/score/TranslationComponent.java:92-99`) puts the first
  baseline of the translation at header ascent + header height + gap, and `getPreferredSize` (`:116-120`) reserves header
  height + gap + the lines. With a header font whose ascent is more than the ascent plus leading of the lyric font, the
  descent of the last line passes the reserved height.
- **→ Pass 25s, Pass 25r.** `LayoutEngine.displaced(LayoutResult, ColumnDisplacement)` takes no entering lyric mark, because
  the `HorizontalPlacement` of the committed layout holds the mark that the line was laid out with. Its one caller is
  `LineComponent.drawnLayoutResult` (`ui/component/score/LineComponent.java:869`). Do not pass the mark beside a
  committed layout: the two could differ. `LineComponent.setEnteringLyricMark` still drops the committed layout when the
  mark changes, because a new layout needs the new mark.
- **→ Pass 25s.** A renderer asks a frame only whether a beam joins the note, with `ElementFrame.beaming`, and reads where a
  stem is drawn from `LayoutResult.StemLayout`: its tip, and `drawnInsetSs`, how far short of the tip it stops. Look up
  no `BeamLayout` to draw a stem.
- **→ Pass 25s, Pass 25r.** Pass 18q added
  `e2e/ScoreMarkSelectionTest.testAClickOnAGlissandoSelectsItAndDrawsItSelected` (25s) and
  `e2e/LineOverlayTest.testThePreviewOfAnEighthNoteCarriesItsFlag` (25r). Both are untriaged. The fixture
  `beams-stems-and-slides.musicxml` serves `scripts/compare-rendering.sh` too.
- **→ Pass 25j.** `UIAction` alone writes and reads the icon of an action, so it also shows itself on a button:
  `configureButton` (`ui/action/UIAction.java:390`), `configureButtonWithoutToolTip` (`:399`) for a button that has a
  tooltip of its own, and `showPropertyChange` (`:418`), which a button calls from `actionPropertyChanged`. `setIcon`
  (`:369`) keeps an action to one kind of icon, a `FontIcon` or a drawn one. Do not move these to a helper in
  `ui/component`: the keys would become public.
- **→ Pass 25j.** Every action of `ToolbarButton` and `ToolbarToggleButton` is a `UIAction`, and both cast it with no test.
  A button with no action (`ModeCycleButton`, `BasePopupButton`) calls the constructor of `ToolbarToggleButton` with no
  argument (`ui/component/ToolbarToggleButton.java:36`). `BasePopupButton` takes its `ToolTip` in its constructor
  (`ui/component/BasePopupButton.java:48`), so a refresh of the current action cannot replace it.
- **→ Pass 25n.** `LintToolTipPlacement.arrange` (`ui/component/score/LintToolTipPlacement.java:99`) moves the tooltip onto
  the screen with `UsableArea.clamp`, the one rule for what stays on the usable screen, dialogs included. Add no second one.
- **→ Pass 25z, Pass 30.** The warm-up of the first dialog is private in `MainFrame` (`ui/component/MainFrame.java:351`).
  The theme and the fonts of startup are in `SongScribe`: `initMinimalTheme` (`SongScribe.java:208`), which `MainFrame`
  and the e2e `AppDriver` call, and `installEagerFonts` (`:230`). Pass 26f4 refused `AppearanceManager` for them, because
  neither the fonts nor the debug inspectors are appearance, and it refused to move the warm-up to `SongScribe`.
- **→ Pass 28e.** `Utils.getPlatformKeyString` (`util/Utils.java:106`) casts only the key codes that equal their character,
  and answers `KeyEvent.getKeyText` for any other code that it does not list. The tests are in `ui/ToolTipTest`.
- **→ Pass 25j, Pass 26f9, Pass 26f11.** Pass 26f4 added these e2e tests, which are untriaged:
  `MenuButtonTest.testAMenuButtonKeepsItsOwnToolTipWhenItShowsAnotherItem` (25j),
  `AboutDialogTest.testSelectingAboutInTheApplicationMenuShowsTheAboutDialog` (26f9), and
  `PlaybackTest.testThePlayButtonShowsTheStopSignWhileTheSongPlays` (26f11).
- **→ Pass 25r.** `PreviewElementManager.mouseInputDidBecomeAvailable`
  (`ui/component/score/PreviewElementManager.java:262`) places the preview under a pointer at rest. The message also
  comes 0.3 seconds after the first raise at launch, and `settled-promises.md` keeps the preview at launch as it is: do
  not place the preview in `LineComponent.entered` or in `MainFrame.showWindow`, because each can change the launch.
- **→ Pass 25s.** `LineComponent.pressed` calls `mouseMoved` first (`ui/component/score/LineComponent.java:639`), because
  after an alert closes over a pointer at rest, no move arrives before the press. Without the call, the second click of
  a double-click on a button of the alert finds no preview, and enters nothing.
- **→ Pass 28e.** `ActivationGate` posts on the message bus (`ui/component/ActivationGate.java:92`, `:147`) and is an
  object that `MainFrame` builds (`ui/component/MainFrame.java:250`), so its constructor takes the `MessageCenter`.
- **→ Pass 25r, Pass 25s, Pass 25v.** Pass 25g added these e2e tests, which are untriaged: in `PreviewTest`,
  `testThePreviewStandsUnderThePointerAfterTheApplicationComesBackWithoutAClick`,
  `testThePreviewStandsUnderThePointerAfterAKeyClosesTheAboutWindow` and
  `testThePreviewStandsUnderThePointerAfterAClickOnTheMainWindowClosesTheAboutWindow` (25r);
  `OpenFileTest.testTheWarningThatALineDoesNotFitShowsOneTimeForASong` (25s); and
  `PasteTest.testASwitchToAnotherApplicationCancelsAPasteThatWaitsForItsPlace` (25v).
- **→ Pass 24f.** `AnnotationAction` (`ui/action/AnnotationAction.java:50`), `BeatChangeAction` and `TempoChangeAction`
  (`ui/action/TempoChangeAction.java:55`) each call one static opener of `AttachmentDialogController`
  (`editAnnotationOnSelection`, `editBeatChangeOnSelection`, `editTempoChangeOnSelection`). The opener reads
  `SelectionCoordinator.requireSingleSelectedElement`, which stops the app when no single element is selected. So each
  action must keep `SelectionRequirement.SINGLE` and `LineRule.DISABLES` in its rules. The openers stay on
  `AttachmentDialogController`: do not move one to the controller of its mark, because the lookup of the selection is
  one rule for the three.
- **→ Pass 24f, Pass 25s.** `SongSettingsOpenAction.openAt` (`ui/action/SongSettingsOpenAction.java`) is the only way
  in for a double-click on a part of the header. It asks the enabled state of the command, opens nothing when that is off, and
  answers whether it opened the dialog. So `ScoreComponent.clicked` and `TitleComponent.openEditor` state no condition,
  and `LineComponent.editDoubleClickedSongMark` (25s) answers what `openAt` answers. Add no condition beside a mouse
  handler. `LineComponent.clicked` keeps its playback check, for the editors, the other dialogs and the insertion. The
  factory of the action (24f) reads the song and the active script and gives them to `SongSettingsController`, which holds
  no `MainFrame`.
- **→ Pass 24f, Pass 26f11.** Pass 23g added `e2e/GraceEntryTest.testADoubleClickOnTheTitleDuringGraceEntryOpensNoDialog`
  (24f) and `e2e/PlaybackTest.testADoubleClickOnTheTitleDuringPlaybackOpensNoDialog` (26f11). Both are untriaged: their
  subject is the refusal of `SongSettingsOpenAction.openAt`.
- **→ Pass 25p.** `LyricFitCalculator` (`layout/LyricFitCalculator.java`), which `LyricEditor` reads, also holds the rule for a
  new lyrics font, `fontFits`. `LyricMeasurement` has a factory from a font and one from a song. `LyricEditor` and
  `ScoreView` use neither, because each holds cached font metrics.
- **→ Any pass that runs `e2e/SongSettingsDialogTest`.** `testCancelOnAComposerWhoseYearsExcludeTheDateWarnsOfNothing` failed
  once in pass 23a, because Song Settings was built and filled but was not on the screen, and no dialog was counted as
  open. It passed in a repeat of the same order (`--seed=-6220091651649374027`). The cause is not known, and pass 23g did
  not run it.
- **→ Pass 25s.** `LineComponent.editDoubleClickedAttachment` calls `AttachmentDialogController.edit`, which answers
  `false` for a fermata and a dynamic, because they have no dialog. A mark dialog is opened on a `StaffElement` alone,
  which must be on a line. There is no type for the pair of a line and its element, because the element answers its line.
- **→ Pass 24d.** `TupletAction` keeps a checked state with `putValue(SELECTED_KEY, …)` (`ui/action/TupletAction.java:112`) and is
  not a `SelectableUIAction`. Pass 24a left it, because `PopupMenuButton.setCurrentAction`
  (`ui/component/PopupMenuButton.java:106`) checks every `Selectable` that is chosen, so the change alters what the tuplet
  button does.
- **→ Pass 24d, Pass 24e.** `TrillAction.enableFromSelection` (`ui/action/TrillAction.java:65`) and
  `EditLyricAction.enableFromSelection` (`ui/action/EditLyricAction.java:64`) state the action's own rule in an override of a flag
  check, and not in `enableFromOwnRule`. The second does not call `super`, so the flag `DISABLE_WHEN_BAR_SELECTED` of its rules is
  not checked for a selection. A move to `enableFromOwnRule` adds that check: find out first whether a selected element that
  holds a syllable always passes it. With both moved, `UIAction.enableFromSelection` can be private.
- **→ Pass 24j, Pass 26f9, Pass 26f11.** An action is off when it is built, and the code that builds it calls
  `updateEnabledState` after the constructor of its class returns: `Actions.initialize` (`ui/action/Actions.java:327`),
  `PlaybackController.initialize` (`ui/playback/PlaybackController.java:138-141`) and one helper of `MenuController`
  (`ui/menu/MenuController.java:116`). Do not evaluate an action in a constructor, because the rule of a subclass then runs
  before its fields are set. No e2e test sees the enabled state at launch, because the app starts one time in a run.
- **→ Pass 24d, Pass 25r.** Pass 24a added these e2e tests, which are untriaged:
  `ScoreMarkSelectionTest.testDeselectInTheMenuIsEnabledForASelectedMarkAndClearsIt` (24d), and, for the entry state and the
  preview (25r), `PreviewTest.testANewDocumentPutsTheToolbarAndThePreviewBackToTheirStartState`,
  `PreviewTest.testADurationARestAndABarlineChosenInTurnShowInTheToolbarAndThePreview`,
  `GraceEntryTest.testAGraceNoteDraggedOntoAnAccentedNoteShowsItsAccentInTheToolbarAndThePreview` and
  `GraceEntryTest.testAGraceNoteDraggedOntoANoteWithAFermataLeavesTheFermataItemUnchecked`.
- **→ Pass 25r, Pass 25v.** Pass 25k settled the overlays above the score. `ScoreView` is their only host: the interface
  `OverlayHost` and the move of an overlay to another host are deleted, because nothing used them, and
  `specs/184-pagination.md` says what the pages must write. The constructor of `LineOverlayComponent`
  (`ui/component/score/LineOverlayComponent.java`) adds the overlay to its score view as its last statement, so a creator
  adds nothing, and an overlay is a child of one view for its whole life. The base class keeps the last placement as one
  value, `Shown`, which is null while the overlay is hidden, and tells a subclass of a change between hidden and shown
  through `visibilityDidChange()`. Do not override `setVisible`: the constructor calls it before the fields of the subclass
  exist. `ScoreView.addOverlay` always puts the component that is added last on top.
- **→ Pass 25r, Pass 25v.** `retarget()` is on `RecordedInkOverlay` alone, with no default on `LineOverlayComponent`, because
  only those overlays take their line from the preview. `ScoreView.retargetOverlays` calls it after the line components are
  made again. `PreviewElementOverlay` alone holds the hidden cursor and sets the cursor of the score view: put no cursor code
  into the base class. `HIDDEN_CURSOR` stays `@Nullable`, because a headless toolkit makes no cursor.
- **→ Pass 25r, Pass 25s.** `MiddleLine` (`ui/renderer/MiddleLine.java`) is the one conversion between a Y of the layout or a
  staff position and a Y of the line component, in both directions. `LineComponent.getMiddleLine()` answers it, and
  `LineInvariants` holds one. Add no staff position to the Y of the middle line by hand.
- **→ Pass 25t.** `TextLines` (`ui/component/score/TextLines.java`) is a text with its font, and gives its width and its
  height and draws itself. `LyricsComponent`, `FootnotesComponent` and `TranslationComponent` each build it in one method, so
  that the measured font is the drawn one. Pass 25k added no type between `ScoreComponent` and the text blocks, and left that
  question to this pass. The fixture `text-blocks.musicxml`, which pass 25k added, shows them in `scripts/compare-rendering.sh`.
- **→ Pass 25r, Pass 25s.** Pass 25k added these e2e tests, which are untriaged:
  `PreviewTest.testAPreviewThatGoesAwayUnderAPointerAtRestShowsThePointer` (25r), and the class `MouseSelectionTest` with
  `testAShiftPressedAfterTheMouseButtonDoesNotExtendTheSelection` (25s), whose subject is the promise on
  `LineSelectionHandler.handlePress`. It also changed `PreviewTest.testAPointerAtRestOverThePreviewIsHiddenUntilItMoves` (25r).
- **→ Pass 25r, Pass 25v.** `ScoreViewController.setMode` (`ui/component/ScoreViewController.java:404`) is the one change of
  mode. It writes the mode, clears the selection and rebuilds the preview element in edit mode, and then posts
  `ModeDidChangeNotification`, so that every handler reads the new mode. `ScoreView.setMode` (`ui/component/ScoreView.java:702`)
  records the mode alone, and the controller is its only caller. Do not make the notification a request again.
- **→ Pass 25r.** In `PreviewElementInserter.handleClick` (`ui/component/score/PreviewElementInserter.java`), a click on the final
  bar of the song has a branch of its own. It builds one new bar, judges its room, and lands that same bar with
  `Line.setElement`. Do not send it down the general replacement: `ElementSubstitution` refuses the place of the final bar, and
  `EditModeManager.elementWasPlaced` would arm `LastInsertion` with it. The branch relies on `resolveClick`, which rejects an
  element that cannot replace the final bar.
- **→ Pass 24d.** A fermata may not be placed inside a tuplet, by a decision of the user (*Settled promises*, *Tuplets*).
  `Tuplet.removeFermatas` (`dom/Tuplet.java`) takes them out when `MusicEditOperations.makeTuplet` makes a tuplet, with no report.
  `SpanAttachmentRule` does it after every other edit and in a load, with a report. `TupletAction` therefore offers the same
  numbers for a run with a fermata as for that run without one.
- **→ Pass 24j.** `Actions.BARLINE_ACTIONS` is a `StickyUIAction[]`, because it holds `FinalDoubleBarlineAction`, which chooses
  nothing for the next click and is no `ElementTypeAction`. The duration entries are held as `ElementTypeAction`, because the
  grace note entry, `GraceNoteAction`, never acts on a selection and is no `DurationTypeAction`.
- **→ Pass 24d, Pass 25r.** Pass 24b added these e2e tests, which are untriaged:
  `SelectionActionStatesTest.testATripletOverAFermataRemovesItDisablesTheFermataAndOneUndoRestoresIt` (24d), and, in
  `BarlineClickTest` (25r), `testARightRepeatClickedOnTheFinalBarlineReplacesItAndOneUndoRestoresIt`,
  `testTheSelectedFinalBarlineBecomesARightRepeatAndBackAndTwoUndosRestoreIt`,
  `testARightRepeatClickedOnTheFinalBarlineOfAFullLineShowsAnAlertAndChangesNothing` and
  `testABarlineAppliedToANoteAndABarlineNamesItsUndoStepAsAChangeOfBarline`.
- **→ Any pass that runs `GraceEntryTest`.** `e2e/GraceEntryTest.testAPlacedHostFormsAPairAndTheToolbarShowsTheQuarterNote` failed
  one time during pass 24b (seed -6490431443965265596): the grace note button was not checked after the click on it. The test
  then passed alone, and passed in the same order with the same seed. The cause is not known. `ScoreDriver.selectWith` now
  asserts that the button is enabled before the click, so the next failure tells a disabled button from a lost click.
- **→ Any pass that changes `EntryGesture`.** `EntryGesture.install` (`ui/component/score/EntryGesture.java`) adds one
  application-wide listener that ends a click gesture. Refused: an end when a dialog closes, because an alert and a file dialog
  post no `DialogVisibilityDidChangeNotification`; and a comparison of press times, because on macOS Java stamps a press when it
  handles it, so a slow double-click could enter two notes. The class stays static, because the toolkit counts clicks for one
  pointer.
- **→ Any pass that runs `ClickGestureTest`.**
  `e2e/ClickGestureTest.testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne` failed one time during
  pass 19b (seed -3666209204793921821): for 10 seconds after the click no component had the focus, or the glass pane still
  blocked clicks. The cause is not known. The timeout message of `AppDriver.awaitReturn` names the focus owner, the focused
  window, the active window and the state of the glass pane, so read it at the next failure.
