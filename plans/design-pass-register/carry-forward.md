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
- **→ Pass 23a.** `ui/dialog/ResolutionDialog.form` is orphaned: no
  `ResolutionDialog` exists in Java anywhere in `src`, and the 9KB GUI-designer
  file was last touched by `6c849acd`, the pre-2.0 legacy import. Dead through
  the entire rewrite.
- **→ Pass 28a.** `Prefs.resetAll()` has no production caller and is the only
  producer of `PrefsKey.ALL`; delete both, with `PrefsTest.testResetAllNotifiesEveryView`, the
  `PrefsKey.ALL` branches in `UIAction.prefsDidChange` and `ScoreViewController.prefsDidChange` that
  exist only to catch it, and the comment in `ScoreViewController.prefsDidChange` that names `resetAll()`.
  `Prefs.reset` has no production caller either. The load pipeline is part of `Prefs`'s constructor, so a
  test cannot build one: extract a `PrefsStore`, constructed from a path, that the pipeline runs against.
  `Prefs.reset` goes when tests can build their own store, together with the word `reset` in the class
  Javadoc of `Prefs` and in the Javadoc of `putMap`. Until then the clean-up of tests calls it. The store
  needs a test of an empty file, of text that is not JSON, and of JSON that is not an object: each starts
  with no stored values.
- **→ Pass 28a.** Pass 29 sealed the value types of `binding` (`binding/ObservableValue.java:29`,
  `binding/Property.java:25`, `binding/StoredProperty.java:29`), so the `PrefsStore` that this row
  extracts cannot implement one. It offers its values as `ViewProperty`, and `ViewProperty.stored()`
  gives the `StoredProperty` that `Prefs.intProperty`, `booleanProperty` and `choiceProperty` return.
  The compiler does not enforce one rule: every property of one key comes from one `ViewProperty`
  (`Prefs.storedView`, `prefs/Prefs.java`), so that a write through one notifies the others. Keep one
  view for each key however the values are stored.
- **→ Pass 28a.** `prefs/JsonValuesTest` was added by pass 29, for a list with an item that is not a JSON
  primitive, and `prefs/PrefsTest` was changed by it. Both are untriaged.
- **→ Pass 25.** `ui/component/InputUtilsTest` was added by pass 29, for the two-line filter of the title
  field (`ui/component/InputUtils.java`), and is untriaged. The pass also changed `e2e/AppDriver` (the
  simulated click releases the mouse button) and `e2e/ScoreDriver` (it reads the selection).
- **→ Pass 28a.** A value of the wrong kind in a `prefs.json` that was edited by hand, such as text
  where a number belongs, loads. The first read of it through `Prefs.getInt`, `getBoolean`,
  `intProperty` or `booleanProperty` then throws `ClassCastException`, which can be at the start of
  the application. `Prefs.loadStore` must leave such a value out, so that the preference reads as its
  default, as it does for a damaged list. It waits because the load cannot tell the right kind: a
  `PrefsKey` does not carry the type of its value, and whether it does is this row's decision. The
  kind of the default does not give it either: the default of `playbackVolume` is a number, while
  `Prefs.choiceProperty` stores the choice as text. A reader of a choice preference must also supply
  the type of the value, as in `Prefs.choiceProperty(PrefsKey.APPEARANCE, Appearance.class)` and
  `Prefs.getChoice(PrefsKey.APPEARANCE, Appearance.class)`. `AppearanceManager`, `PreferencesDialog`
  and the e2e helper `AppearanceDriver` read `PrefsKey.APPEARANCE` in this way.
- **→ Pass 28a.** `RecentDocumentsManager.resetForTest`/`reloadForTest` are
  deleted — both had zero callers once the test vault was retired. What remains
  is the shaping: `loadFromPrefs`'s logic (stored strings in, existing paths
  out) wants to be a static `readRecents` function, not a constructor step. The
  extraction is still there, now with its test justification removed from the
  Javadoc rather than acted on.
- **→ Pass 25r.** The overlay state of `PreviewElementManager` and
  `PreviewOverlayRegistry` is process-global. Move its ownership onto
  `OverlayHost` or `ScoreView`, so that a discarded view takes its overlays with
  it.
- **→ Pass 25r.** `PreviewElementManager` subscribes in its constructor, and
  `SongScribe.buildMainWindow` (`SongScribe.java:211`) constructs the one
  instance and drops it, since the bus holds it strongly. A headless conversion
  never calls `buildMainWindow`, so it subscribes no preview handler. The
  instance exists only to be subscribed: all of its state — `hover`,
  `currentMouseLine`, `currentMouseXSs` — is `private static`, and 31 static
  methods, which 11 other files call, read and write it. That is the state of a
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
- **→ Pass 21.** `ui/clipboard/FragmentTest` (the glissando of a copied note, and the bar in front of
  a key change that restates the key) and `ui/clipboard/PasteSpanReconciliationTest` (one test of
  an accepted span in place of two) were changed by pass 12c and are untriaged. Pass 12d also
  changed `FragmentTest`, for the leading barline that a reduced fragment drops.
- **→ Pass 23e, Pass 23g.** `ui/dialog/KeyChangeDialogControllerTest` (23e) was changed by pass 12d, and
  `ui/dialog/SongSettingsControllerTest` (23g) by pass 12e. Pass 15b changed both again. Both are
  untriaged.
- **→ Pass 25o.** `ui/component/ReportPanelStatusTest` was changed by pass 15b and is untriaged.
- **→ Pass 25o.** `EditWasReplayedNotification(Song, MutationBatch)` is one type for undo and for
  redo, and `ReportPanel.editWasReplayed` (`ui/component/ReportPanel.java:193`) is its only handler.
  It reads neither the song nor the batch: it clears the change report. A direction (undo or redo)
  on the message is state with no reader, so pass 15b refused it. Add one only together with a
  handler that branches on it. The poster is `EditSession.deliver` (`dom/EditSession.java:209`); both
  replays reach it through `DeliveredEdit.undo` and `DeliveredEdit.redo` (`dom/DeliveredEdit.java:63`,
  `:76`).
- **→ Pass 25i, Pass 25z.** `SongDocument` (`SongDocument.java:69`) (25i) builds the song's one `UndoHistory`.
  `MainFrame.java:873` (25z) and `RevertToSavedAction.java:62` (row 24g) are the only handlers of
  `ModifiedStateDidChangeNotification`.
- **→ Pass 22, 23b, 23d, 23e, 23g, 24a, 24b, 24c, 24d, 24e, 25p, 25r, 25v.** The name of an undo step is an `OpName` (`dom/OpName.java`), made
  only from a `Strings` key. A key is turned into an `OpName` where the edit is named.
  `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so a pass that moves one of these
  keeps the type. The producers outside `undo` and `dom`:
  - rows 24a to 24e, actions (24a holds `UIAction`; 24b holds `ElementTypeAction`; 24c holds the
    accidental, articulation, dynamic, fermata and dot actions; 24d holds the trill, ending,
    notation, stem and tuplet actions; 24e holds the paste, cut and line actions):
    `UIAction.setUndoOpName(@Nullable OpName)` (`ui/action/UIAction.java:425`) and
    its 13 callers (`TrillAction.java:59`, `ElementTypeAction.java:239`, `PasteAction.java:48`,
    `FirstSecondEndingAction.java:42`, `InsertLineAction.java:62`, `ToggleNotationAction.java:160`,
    `AccidentalAction.java:161`, `ArticulationAction.java:85`, `StemDirectionAction.java:75`,
    `CutAction.java:50`, `DynamicMarkingAction.java:104`, `FermataAction.java:49`,
    `DotAction.java:92`); the `getUndoOpName` overrides `TupletAction.java:122` and
    `ElementTypeAction.java:288`; `TupletAction.baseAddKey()` (`:127`) holds a key until then.
  - rows 23b, 23d, 23e and 23g, dialog controllers: `AnnotationController.java:49`,
    `BeatChangeController.java:44`, `TempoChangeController.java:48`, `SongTempoController.java:58`
    and the abstract `AttachmentDialogController.opName(AttachmentOp)` (`:74`) (23d);
    `KeyChangeDialogController.java:140-152` (23e); `SongSettingsController.java:101` (23g); and
    `DocumentDialogController.edit(OpName, …)` (`:69`) (23b).
  - rows 25p, 25r and 25v: `ScoreViewController.java:549`, `:582`, `:621` (25v);
    `LyricEditor.java:826` (25p); `PreviewElementInserter.java:191` (25r).
  - row 22: `ui/edit/PasteModeManager.java:92`.
- **→ Pass 25r, Pass 25v.** `PreviewElementManager` follows a zoom because its constructor observes
  `ScoreView.zoomPercent()` (`ui/component/score/PreviewElementManager.java:109-110`). Keep that observation
  out of `ScoreView`: a `ScoreView` with no main window, as a headless conversion makes it, must subscribe no
  preview handler. Design pass 26b put it there on purpose.
- **→ Pass 25v.** `ScoreView.applyZoomPercentAndReanchor` (`ui/component/ScoreView.java:858`) reads the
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
- **→ Pass 21.** `Fragment.Reduction.withoutLeadingBreathMark` (`ui/clipboard/Fragment.java`) was
  added by pass 31 and has no test.
- **→ Pass 22.** `EditModeManager.renewPreviewElement` (`ui/edit/EditModeManager.java`) renews the
  preview note after an insertion through `ScoreActions.replacePreviewElement`, which does not ask
  what is under the pointer, because the layout does not hold the placed element yet. Pass 31
  made this change. `e2e/GraceEntryTest.testAGraceNotePressedBetweenTwoNotesWaitsThereForItsHost`
  covers the provisional placement; no test covers the renewal after an edit.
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
- **→ Pass 23d, Pass 23e, Pass 23g, Pass 23h.** These e2e tests were promoted from manual dialog
  checks and are untriaged: `AttachmentDialogDriver` (the driver) and
  `AttachmentDialogTest` (23d); `KeyChangeDriver` (the driver) and `KeyChangeTest` (23e);
  `SongSettingsDialogTest` (23g); `PreferencesDialogTest` (23h). Pass 27 added
  `PreferencesDialogTest.testAClickOnAnInstrumentStoresItAndTheScalePlaysOnIt`, which is untriaged too.
- **→ Pass 22.** `e2e/GraceEntryTest` was promoted from a manual grace-mode check and is
  untriaged. Pass 13 added the grace pitch cases, and pass 18c2 the case of a grace note pressed
  between two notes; they are untriaged too.
- **→ Pass 23c, Pass 23d.** Pass 18c2 added two cases to `e2e/SongTempoDialogTest` (23d), for when
  the checkbox is enabled and when the (none) row can be chosen, and changed
  `ui/dialog/TempoSectionTest` (23d) and `ui/dialog/OtherValueComboBoxTest` (23c). All three are
  untriaged.
- **→ Pass 28b.** The *Notes* cells of rows 25b and 25c say that `NonBlankGuard` and `InputUtils` read
  `StringUtils`, and each row waits for row 28b for that reason. The close out of pass 28b corrects
  the two cells for what the two types read after the pass. It also adds each type that the pass
  created in `ui/component/score` to *Reviewed*, because rows 25f to 25v name the types of that
  package one by one.
- **→ Pass 29.** The *Notes* cell of row 29 says that `Controls` reads `TickSlider` (25d) and that
  `Widgets` reads `TitlePreview` (25f), and row 25d is *Independent*. The close out of pass 29
  corrects the cells of rows 29, 25a, 25c and 25d for which type reads which after the pass: a
  widget of row 25c or 25d that reads a `binding` type waits for row 29. It also adds each type that
  the pass created in `ui/playback` to *Reviewed*, because rows 26f10 and 26f11 name the types of that
  package one by one.
- **→ Pass 25x.** `MenuWillOpenNotification` is posted by `BasePopupButton.popupMenuWillBecomeVisible`,
  and no handler takes it as its parameter type. Unless a catch-all handler reads it, it is dead.
- **→ Pass 24a, Pass 24c.** An action never writes the live element. `UIAction.ElementModifiable.writeFor`
  (`ui/action/UIAction.java:186`) answers an `ElementWrite<? super E>` for an element; `plan`
  applies it to a stand-in clone through `ElementWrite.applied`, and the plan's mutation lands it
  through `Line.write`. The six implementers (`DotAction`, `NoteOnlyAction`, `ArticulationAction`,
  `DynamicMarkingAction`, `AccidentalAction`, `FermataAction`) hold no `ElementField` set. An
  action the actions pass adds answers a write: the element setters are package-private in `dom`,
  so a direct write does not compile outside `dom`.
- **→ Pass 24c.** `e2e/CommandUndoTest.testOneUndoTakesBackTheChangeToTheNoteAndRedoMakesItAgain` is
  untriaged: its subject is the undo of a note command of the toolbar.
- **→ Pass 25q, Pass 25r, Pass 25v.** Two decisions of pass 13 bind the score components. The
  first binds row 25q. The second binds rows 25r and 25v.
  - The live pitch drag is `dom/ProvisionalPitchShift`: `moveBy` writes staff positions only, so
    no accidental sign changes while the mouse moves, and `commit()` records one undo step across
    every line of the group. `commit()` records nothing and leaves no undo step when the last
    `moveBy` distance is zero, so a caller commits at every release and never tests for movement
    itself. It has no `abort()`, because nothing cancels a drag. It has two callers:
    `NoteDragHandler` holds one from the press to the release
    (`ui/component/score/NoteDragHandler.java:143`, `:250`), and `PitchShifter.shiftPitch`
    (`ui/component/score/PitchShifter.java:62`) makes, moves and commits one for an arrow key. A
    cancelable drag adds the abort to the type, never a second live-write path in the UI.
  - The previews write their detached copies through `ElementWrite.writeDetached`
    (`ui/component/score/PreviewElementInserter.java:278-279`,
    `ui/component/score/PreviewElementManager.java:723`, `ui/edit/EditModeManager.java:245`), and
    `ScoreViewController.invalidateMetadataViews` (`ui/component/ScoreViewController.java:425`) is
    an exhaustive switch over the `DocumentMutation` records, so the planned editor for the under,
    Bangla and translated lyrics (`TODOS.md`) classifies its record there, as will an editor of the
    footnotes or the row height adjustment, which no plan names yet. `LyricsChange`, `FootnotesChange`
    and `RowHeightAdjustmentChange` have no edit that makes them today. The only reader of the row
    height adjustment is `HeaderBuilder` (`io/musicxml/HeaderBuilder.java:208`), so it changes nothing
    on screen; *Settled promises* (*Spacing*) states that it stays so until a UI edits it.
- **→ Pass 25q, Pass 25r.** `e2e/PitchMoveSignsTest` and
  `e2e/PreviewTest.testThePreviewFollowsThePointerWithItsDotAndSignAndTheStatusBarNamesEachPitchOnce` are
  untriaged: their subjects are the signs after a pitch drag or an arrow-key move (25q), and the hover
  preview (25r).
- **→ Pass 22.** `ui/edit/EditModeManager.java:245-246` writes the renewed preview element through
  `ElementWrite.writeDetached`. `ui/edit/GraceModeManager` holds the live grace note as a
  `dom/ProvisionalInsertion` (`ui/edit/GraceModeManager.java:88`), which commits or aborts it, and
  writes the glissando of a paired grace note through `Line.write` inside one modification bracket
  (`:612-628`). The edit-mode pass keeps the three routes: an element setter is package-private in
  `dom`, so no other one compiles.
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
  `prefs/Prefs` and `prefs/RecentDocumentsManager` (row 28a), `ui/playback/PlaybackController`
  (row 26f11), `ui/dialog/BaseDialog`'s visible-dialog counter (row 23a), `ui/action/Actions`
  (row 24j) and `MainFrame`'s `InstanceHolder` (row 25z). `dom/Song` builds its own `EditSession`
  (`dom/Song.java:106`, `:136`), so the instance reaches `EditSession` through `Song`. "A handler
  that throws is fatal" is one line of wiring and gets no test. Pass 30's entry on the fatal-error
  path is unaffected.
- **→ Pass 23a, Pass 24j, Pass 25z, Pass 26f11, Pass 28a.** Each of these rows owns a static sender on
  the message bus (see the **→ Pass 28e** entry on the bus as an object): `BaseDialog`'s
  visible-dialog counter (23a), `Actions` (24j), `MainFrame`'s `InstanceHolder` (25z),
  `PlaybackController` (26f11), `Prefs` and `RecentDocumentsManager` (28a). Decide whether the class is
  an object; if so, hand it its collaborators through its constructor, the `MessageCenter` among
  them.
- **→ Pass 25z.** `MainFrame.performStartupAction` (`ui/component/MainFrame.java:420`) is `static`,
  and its one caller is the static `MainFrame.main` (`:293`). It reaches the frame through
  `getInstance()` at `:429` and `:435`, to call `showOpenDialog()` and
  `openFile(File)`. Whether the startup action belongs to the frame object, and with it this
  `getInstance()` route, is the question of `MainFrame`'s `InstanceHolder` (`:440`) in the entry
  above.
- **→ Pass 24a.** `ui/action/PreferenceToggleActionTest` and
  `e2e/PlaybackTest.testTheButtonTogglesItsSelectedState` are untriaged: their subject is an action bound to a preference.
- **→ Pass 24a, Pass 24d.** Pass 20a gave the selection two queries for its elements, both on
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
- **→ Pass 22, Pass 25v.** `EditModeManager.Insertion` (`ui/edit/EditModeManager.java:58`) holds the placed
  `StaffElement` and derives the line and the index from it, because a modification rule can delete an element
  beside it when the edit closes. `songDidChange` (`:332`) keeps a pending insertion only while its element has a
  parent line. The four edits at the last insertion are statics of `MusicEditOperations` that take an `Insertion`:
  give none of them a line with an index. `e2e/LastInsertionTest`, added by pass 20b, tests the keys that make these
  edits and is untriaged.
- **→ Pass 25v.** The state of the tuplet menu is in a `SelectionCache` of `SelectionCoordinator`
  (`ui/selection/SelectionCoordinator.java:82`, `:500`), and `invalidateSelectionCaches` (`:513`) clears it. Hold no
  answer about the selection in a field of `ScoreViewController`. `SELECTION_REVALIDATION_PRIORITY`
  (`ui/component/ScoreViewController.java:116`) is there only so that the selection is corrected before any other
  handler of a song change reads it.
- **→ Pass 25o.** Pass 20b added `testADynamicNotePastedInsideAHairpinArrivesWithoutItAndOneUndoRemovesTheNote` and
  `testATupletOverTwoTupletsReplacesThemReportsItAndOneUndoRestoresThem` to `e2e/ChangeReportTest`. They are
  untriaged, as the rest of that class is.
- **→ Pass 18n.** No edit and no load leaves a dynamic strictly inside a hairpin: `dom/HairpinDynamicRule`
  (`dom/HairpinDynamicRule.java:30`) removes and reports it for both. The case of `DynamicGrouper` for such a
  dynamic (`layout/stacking/DynamicGrouper.java`) can therefore be unreachable. Pass 20b did not trace it.
- **→ Pass 25s, Pass 25v.** Two decisions of pass 20a bind the callers of `SelectionCoordinator`.
  - A caller of a selecting operation announces the change with `ScoreView.selectionChanged()`. Only
    `revalidate` announces for itself. The operations do not announce, because a drag assigns at each mouse
    move and announces once at the release, and because `ScoreViewController.editSelection` must clear
    the selection in silence: an announcement there restores old action states.
  - What a mouse press leaves for the click is one value, `LineSelectionHandler.extensionTarget`, and the
    rubber band is one sealed value, `bandState`. `LineComponent` starts each press with `beginPress`, before
    every early return, and ends the band at every release. A new early return in the press goes after
    `beginPress`.
- **→ Pass 20c.** `SelectionActionApplier.apply` clears the selection caches
  (`SelectionCoordinator.invalidateSelectionCaches`) and the guard of the reflection
  (`ActionReflector.invalidateReflectionGuard`) inside its bracket. The `SongDidChangeNotification` of the same
  edit clears both again. Pass 20a kept the calls so that no behavior changed, and nobody showed that a
  reader needs them before the notification. Decide whether they go; the two methods are package-private.
- **→ Pass 25v.** `e2e/ScoreModeKeysTest` and four methods of `e2e/CommandUndoTest`
  (`testMakeFirstSecondEndingAddsTheEndingOverTheSelectionAndOneUndoRemovesIt`,
  `testACrescendoOverThreeNotesAddsTheHairpinAndOneUndoRemovesIt`,
  `testToggleBeamOverTwoEighthNotesBeamsThemAndOneUndoRemovesTheBeam` and
  `testToggleTieOnTwoNotesOfOnePitchTiesThemAndOneUndoRemovesTheTie`) are untriaged: their subjects are the mode keys of the score, and the span and tie
  edits that the score's actions request.
- **→ Pass 25r.** `PreviewElementManager.songDidChange` (`ui/component/score/PreviewElementManager.java:170-171`)
  runs at `HandlerPriority.BELOW_LOW` through `AFTER_LAYOUT_INVALIDATION_PRIORITY` (`:96`), and
  its Javadoc (`:92-95`) needs only "after `ScoreViewController`'s handler", which runs at
  `ABOVE_HIGH` (`ui/component/ScoreViewController.java:123`, `:305`, `:310`). Pass 14a checked
  `reanchorPreviewElement` and `EditModeManager.songDidChange`: nothing the reanchor reads is
  written by a `LOW` handler there. These `SongDidChangeNotification` handlers were not traced:
  `ui/component/TupletPopupButton.java:78` (`LOW`), `ui/action/TrillAction.java:91` (`LOW`),
  `ui/action/TupletAction.java:105` (`LOW`)
  and `ActionReflector.songDidChangeReflectSelection` (`LOW`, and `message/HandlerPriority.java:13-14`
  names it as relying on `LOW`). At one level their order is undefined. `BELOW_LOW` has no other
  production use, so a move to `LOW` deletes the level.
- **→ Pass 20c.** `ActionReflector` looks like a process-lifetime class implementing `Disposable`
  (`lifecycle/Disposable.java:26-27` bars that): `ScoreView`, which constructs and holds it, is a
  process listener (`MessageSubscription.addProcessListener` in its constructor). Decide whether
  `ActionReflector` has an owner, and whether it stays reachable.
- **→ Pass 22.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. This row's caller: `ui/edit/EditModeManager.java:110`.
- **→ Pass 24b, Pass 24j.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers: `ui/action/Actions.java:406` (24j),
  `ui/action/NonDurationActionGroup.java:43` and `ui/action/DurationActionGroup.java:36` (24b).
- **→ Pass 25n, Pass 25o, Pass 25r, Pass 25v, Pass 25w, Pass 25x, Pass 25y, Pass 25z.** The bus holds a
  process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers: `ui/component/score/LintCalloutController.java:75` (25n),
  `ui/component/ReportPanel.java:179` (25o), `ui/component/score/PreviewElementManager.java:104` (25r),
  `ui/component/ScoreViewController.java:152` and `ui/component/ScoreView.java:223` (25v),
  `ui/component/StatusBar.java:91` (25w), `ui/component/TupletPopupButton.java:48` (25x),
  `ui/component/ModeCycleButton.java:61` (25y), `ui/component/MainFrame.java:241` (25z).
- **→ Pass 26f9, Pass 26f11.** The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers: `ui/menu/MenuController.java:82` and
  `ui/platform/mac/MacNativeMenuController.java:56` (26f9), and
  `ui/playback/PlaybackController.java:125`, the nested `PrefsListener` (26f11).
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
- **→ Pass 28d.** `DocumentFonts` (`font/DocumentFonts.java`) was changed by the `/check` of pass 16d1. For
  each `FontKey` it holds the `DocumentFont` that the document states (a name and a `FontSize`) and the
  installed `Font` that draws it, resolved once when it is built: `get` answers the stated font, which a
  save writes, and `getFont` the drawing font, a substitute where the name is not installed. Equality is
  of the stated fonts. `stating(Map<FontKey, DocumentFont>)` builds it from what a file states and takes
  `defaultFont(FontKey)` for a role the map lacks. `HeaderBuilder` writes the name and the size from
  `get`, and bold and italic from `getFont`. `withFont(FontKey, DocumentFont)` has six callers, two in
  each song settings tab. `DocumentFont` and `FontSize` are reviewed; the row reviews the rest of
  `DocumentFonts` against that split.
- **→ Pass 23f, Pass 23g.** The `/check` of pass 16d1 (commit d88aa4fb1) changed `ui/dialog/FontSettingRow`
  and the three song settings tabs (`SongSettingsTitleTab`, `SongSettingsFontTab`,
  `SongSettingsAttributionTab`), which are in row 23g, and `ui/dialog/fontchooser/panes/SizePane`, which
  is in row 23f. Each tab holds a `DocumentFont` for each role.
  `FontSettingRow` writes the chooser's font only when it differs from the font the chooser opened with,
  so a name that is not installed survives OK and a cancelled chooser. `SizePane` takes its bounds from
  `FontSize.MIN` and `FontSize.MAX`. `ui/dialog/SongSettingsControllerTest` was changed again and is
  untriaged.
- **→ Pass 25v (Score view).** `ScoreView.openFile` (`ui/component/ScoreView.java:281-347`) is the one
  place that turns a `SongLoadResult` into an alert: one exhaustive `switch` over the ten results, each case
  writing its own log line and yielding `refuse(...)` (`:349`), which shows the error alert under
  `Strings.ALERT_TITLE_FILE_ERROR` and returns `false`. Pass 16e kept it so, and rejected two alternatives: a
  wrapper type around the load result (only this method would read it, and it would dispatch the same cases
  again), and a result variant for a line wider than every page (`PageModel.fitsEveryPageSize`, tested in the
  `Success` case at `:289`), which would give `io` its first dependency on `layout`. `Success` means "the file
  reads", not "the file opens". Do not add a second switch, a wrapper, or an alert with its own title: the
  title is a settled promise (see *Files that cannot open* in *Settled promises*). `OpenFileTest` holds
  three methods for a refused file on purpose: one that proves the wiring (an invalid MusicXML file), the line too wide for every
  page (the one refusal of a file that loaded), and a foreign file that names no software (the one case that
  chooses its text). `SongFileLoaderTest` proves which result each file gives. Add no e2e method for another
  result, and no unit test that lists the alert of each result: choosing a message for a result is display
  wiring.
- **→ Pass 25z (Main window).** `MainFrame.openFilters` builds the Open dialog's filters from
  `SongFormat.values()` and labels each through an exhaustive `switch`, so a format the loader reads cannot
  be missing from the dialog; the labels stay in `MainFrame` because the user reads them, and the save
  dialog keeps `FileExtensions.MUSICXML`, which is what a save appends. A failed save stays one
  `IOException` out of `SongFileWriter.write` with one handler in `MainFrame.writeSong`: pass 16e refused a
  sealed result for the save, because a caller that ignores a returned value compiles and would go on to
  `document.markSavedTo`.
- **→ Pass 24g (File commands), and pass 25z for `MainFrame`.** No code asks whether a file exists before it
  opens it. `OpenRecentAction.performAction` (`ui/action/OpenRecentAction.java`) and the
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
- **→ Pass 18l, 18n.** `Footprint` (`layout/Footprint.java:28`) is absolute on the
  line; `StaffExtents.ySet` and `yGet` clamp it to the line as it is. `CollisionRegion`
  (`layout/CollisionRegion.java:27`) is an offset from its mark's top-left corner;
  `CollisionRegion.footprintAt(markXSs)` converts. `CollisionRegion` holds no `Footprint`, because a
  relative X would then sit in a type that every reader takes as absolute. Do not merge them, and do
  not make `CollisionRegion` a `BBox`: `BBox` is glyph ink about a glyph origin, and a region is a
  reservation that need not be ink, such as a text line box. Settled at pass 18c1.
- **→ Pass 18l, 18n.** The components of `Footprint` and `CollisionRegion` stay bare
  `double`s with the `Ss` suffix. Operations that build one from another value are on the records:
  `Footprint.spanning(leftXSs, rightXSs)`, `expandedBy` and `rightXSs`; `CollisionRegion.footprintAt`,
  `bottomYSs`, `rightXSs` and `translateYSs`. The sites that remain construct from named locals or
  constants (for example `NoteAttachedStacker.java:230,301`, `StackingLayer.java:78`,
  `VerticalStackingCalculator.java:100,149`, `DynamicGeometry.java:93`). A role type for each component
  was refused because each construction site would wrap a bare `double` in place (for example
  `StackingLayer.java:78`), so a transposed argument still compiles: the role types prevent nothing.
  Do not reopen it for a call site that transposes two arguments.
- **→ Pass 18n.** `NoteGeometry.centeredOverNotehead` (`NoteGeometry.java:107`) and `ElementAtColumn`
  move to `NoteAttachedStacker`'s package: `NoteAttachedStacker` is the only caller (`:379`, `:410`,
  `:455`), and `ElementAtColumn` exists for this operation alone. `getNoteheadCenterXSs` and
  `centeredOffsetSs` stay in `NoteGeometry`, because `DynamicGeometry.java:77` and
  `TrillGeometry.java:39` call `centeredOffsetSs`. Settled at the map of pass 18c.
  `guides/subsystems/line-layout.md:31` lists `ElementAtColumn` under its membership; delete that line
  when the type moves. Until then `ElementAtColumn` sits in `songscribe.layout` unchanged: a record of
  `E extends StaffElement element` and `double columnXSs`, with two users, `NoteGeometry.java:107` and
  `NoteAttachedStacker`.
- **→ Pass 18m.** Each record of `LayoutResult.DecorationLayout` has a second method beside `shiftedBy`,
  `movedTo`, which keeps the vertical values and takes a new horizontal place. `DisplacedDecorations`
  (`layout/stacking/DisplacedDecorations.java`) is its caller. A type for the box must keep both methods.
- **→ Pass 18m.** `layout/EndingInkRectTest` belongs to Layout result: no type of the row carries its
  name, and it is not a test of `EndingBracketGeometry` (18i5).
- **→ Pass 18m.** `SlideLayout` and `TieLayout` (`layout/TieLayout.java`) are top-level types, and each is
  both the computed geometry of its mark and the result that `LayoutResult` stores. Do not nest either in
  `LayoutResult`: the two would then depend on each other. Do not move the computation of either to a class
  of its own. The constructor of `SlideLayout.Glissando` is private, and only the factory beside it stops a
  glissando that is too short to draw. The constructor of `TieLayout` is private, and only `TieLayout.of`
  (`:116`) seats a tie and refuses one with no room. A public record `TieLayout` beside a class that computes
  it was refused: every reader and test could then build a tie that no rule seated.
  `LayoutResult.tieLayouts()` therefore holds no layout for a tie that `of` refused.
- **→ Pass 18o, 18q.** `LineColumns.displacedBy` constructs copies from placed columns, and is not a writer of a
  column's X. Keep it a construction, outside the placing operation `HorizontalPlacement.of`. The shift is in
  the spaced X, because `HairpinEndpoints.footprint` compares the spaced X with the drawn one.
- **→ Pass 18o.** `LineColumns` is the columns of a committed line, or displaced copies of them. The projected columns of
  `MeasuredLine` stay a `List<ElementColumn>`: the column of a key change there holds the line's own element
  with its projected width (`ElementColumn.MeasuredElement`, `layout/ElementColumn.java:104`), which can differ from
  the width that the element answers. `StaffElementRun.glyphWidthSs(index, startKey)`
  (`dom/StaffElementRun.java:779`) gives that width; add no substitute element. Spacing and lyric code that reads columns by index takes the list of
  `LineColumns.columns()`.
- **→ Pass 18m.** `LayoutResult` (`layout/LayoutResult.java`) owns the floor that makes a line's painted
  extents reach every staff position, as two private constants, and `paintLineHeightSs` is the one line
  height, which `StaffLinesLayout` and `LineComponent` read. Pass 18e refused `engraving/Staff` as the home
  of the floor, because only the painted extents apply it.
- **→ Pass 18l.** `layout/stacking/InnerEdge.java:24` imports `LayoutResult`, and nothing in the file uses it.
- **→ Pass 18l.** `StaffExtents.yGet` (`StaffExtents.java:216`) returns `0.0` for "nothing reserved", a
  sentinel that its own Javadoc names as the identity for the `min`/`max` every caller folds it into; it
  points to `clearance` for a caller that must tell the two apart.
- **→ Pass 18m.** `LayoutResult` holds the `HorizontalPlacement` (the columns, with their nudges applied, the `StaffHeader`,
  the `StaffFit`, the pinned element and the placed cautionary; `HorizontalPlacement.Placed` hands out the nudges). A reader that holds a layout asks it (`staffHeader()`,
  `cautionaryPlacement()`, `isPinnedAtStaffEnd`) and derives none of them.
- **→ Pass 18m.** `LayoutResult` delegates to `LayoutHitTester` (`LayoutResult.java:112,133`, seven
  delegates at `:340-412`). Remove the delegation, so that its callers hold a tester:
  `LineComponent.java:616,623,630`, `PreviewElementOverlay.java:82`, `InsertionMarkerOverlay.java:82`,
  `PreviewElementManager.java:455,456`, `InsertionPointMode.java:338`. The tester reads the line from the
  result; give no method a line of its own again. Hit resolution (18p) comes after
  Layout result. `LayoutResult.elementHitRectSs` (`:190-192`)
  delegates in the same way to `ElementHitGeometry`, a type of Hit resolution. Its callers are
  `HitRegionBuilder.java:95`, `LineSelectionHandler.java:175`, and in the e2e tree
  `ScoreDriver.java:659`, `MessagesPanelTest.java:523` and `MessagesPanelDriver.java:309`.
- **→ Pass 18n.** `StackingUtils.STAFF_TOP_Y_SS` and `STAFF_BOT_Y_SS` (`layout/stacking/StackingUtils.java`)
  derive from `StaffPosition.OUTERMOST_STAFF_LINE_SP * Staff.HALF_SPACE_SS` the Y that `Staff.STAFF_HALF_SS`
  gives. `TupletGeometry` and `OpticalSpacing` read `Staff.STAFF_HALF_SS`.
- **→ Pass 18n.** `StructuralStacker.stackTuplets` gathers what each column presents
  (`TupletGeometry.ColumnObstacle`) and passes the list to `BracketExtent.clearanceChord`, which owns the slope
  and the clearance together. Do not split it into two operations: a rise computed from other obstacles or over
  another width would then compile. The list leaves out rests only. A barline, a breath mark or a key change
  inside a loaded tuplet stays in it, because the bracket clears it; the slope reads the notes only. The list
  always holds a note, because `TupletValidator` requires one, so add no guard for an empty list.
- **→ Pass 18p, Pass 19g.** The ink of a span mark has one owner in `layout`, and the renderer and the hit region
  both read it: `TupletGeometry.BracketExtent.inkFootprint`, `BracketFrame.armInkBottomYAtSs` and
  `numberCenterXSs`; `BracketRange.outlineSs` and `labelOriginSs`; `BracketRange.Pair.inkFootprint`; and
  `BeamEnds`, which gives the extent of a beam from the outer edge of its first stem to that of its last. Add no
  half stroke, arm depth or stem offset in a reader.
- **→ Pass 18p.** `LayoutHitTesterTest.testABeamIsHitFromTheOuterEdgeOfItsFirstStemToThatOfItsLast` was added by
  pass 18i3 and is untriaged.
- **→ Pass 18m, and 18n.** The tuplet's layout entry stores its arm edges, as
  `LayoutResult.DecorationLayout.Volta` holds `BracketRange.Pair` (`LayoutResult.java:629`), and
  `TupletGeometry.BracketFrame.from(…, LayoutResult)` goes. Until then `BracketFrame` is a class with a private
  constructor, because its extent and its layout both state the anchor X and the width.
  `TupletGeometry.BracketExtent`, with its producer `of(…)`, stays in Tuplet geometry (reviewed) and is the type
  that the layout entry stores. It is a class with a private constructor too: a record would accept a run
  narrower than the least width, by which `clearanceChord` and `Sloped.topYAtSs` divide. The stacker (18n) writes the edges when it places the tuplet, and the
  renderer and the hit region read them.
  The entry takes its highest Y over the ink of the bracket (`BracketExtent.inkFootprint`).
  `LayoutResult.DecorationLayout.Sloped.highestYSs` reads the height only over the run, so for a steep rising
  bracket the height of the line's content misses the top of the right arm by about 0.25 staff spaces.
- **→ Pass 18n.** `layout/stacking/StackingUtils` is a `final` class of 13
  constants and 6 static methods over stacking geometry — the `*Utils` shape
  `design.md` names wherever it's found.
- **→ Pass 18n.** `layout/stacking/StackingContext` carries `botContentExtentSs`, a
  running maximum that only `NoteAttachedStacker` writes (`seedNoteBounds`,
  `seedTieArcIntoExtents`, `updateBelowStaffContentExtent`) and only
  `VerticalStackingCalculator.calculate` reads, once, after the note-attached and structural
  stackers and before `SystemStacker`.
  The note-attached stacker owns the value, so it reports it itself and
  `StackingContext` holds only the read-only inputs: the `LineColumns` of the line and the builder.
  `NoteAttachedStacker` seeds and stacks in two calls, `seedNotesAndTies` and `stackArticulations`, and
  `VerticalStackingCalculator.calculate` copies the layer between them, so that the height of a line counts
  an articulation only where it is drawn. Do not merge the two. The content below the staff holds an
  articulation at its natural place.
- **→ Pass 18n.** `AnnotationPlacementTest` (an annotation on a bar) was changed by pass 12c, and
  `layout/MovedMarkHeightTest` (the height of a line whose marks stand away from their natural place)
  by pass 12e. Both are untriaged. Pass 18e added rows to the second for a dynamic, a fermata, a tempo
  change, a beat change and each articulation; they are untriaged.
- **→ Pass 18n.** `StackingLayer` reserves the `MarkRegions` of a mark in two ways.
  `reserveAbove(MarkRegions regions, double xSs, int staffPosition, double marginSs)`
  (`StackingLayer.java:184`) is the one way that reserves each region separately, so that the space
  beside a shorter region stays open to later marks. `reserveAtAnchor(MarkRegions regions, double xSs,
  StaffAnchor anchor)` (`:75`) reserves one flat box that bounds the regions, above or below the staff;
  its one caller places an annotation (`SystemStacker.java:187`), which has one region. Each takes the
  regions of the mark and the X of its left edge, and nothing else about its footprint: the X of the
  returned placement is `xSs`, its Y is the top edge of the mark, and its width and height are
  `MarkRegions.widthSs()` and `heightSs()`. A caller passes no separate footprint or width beside the
  regions, because the two could disagree. Callers of `reserveAbove`: `StructuralStacker.java:297`,
  `SystemStacker.java:110,128,213`. In `reserveAbove`, the `int staffPosition` sits between `xSs` and
  `marginSs` on purpose, so that the two `double`s are not adjacent and cannot be swapped silently; do
  not reorder.
- **→ Pass 18o.** The preview and marker X, `LayoutHitTester.previewXSs` and
  `LayoutHitTester.insertionMarkerXSs`, move with the private methods they share into the edit-placement
  type, with no change of behavior. `LayoutHitTester.besideElementsXSs` calls
  `InsertionSpacingCalculator.calculateInsertion` for the first and the appended element. `LayoutHitTester` keeps the hit tests and `findInsertionIndex`.
  - Give the measured place of the preview one owner, which serves both of these. `LayoutHitTester.insertion`
    projects the song and measures the whole line again each time the insertion index, the staff position or the
    hover state changes while the mouse is past the last element. `GraceModeManager.HostPlace` holds the same
    measurement for the host of a grace note until the layout or the preview changes. Do not add a cache to
    `LayoutHitTester`, and do not take the place from the columns of the old layout, because the new element can
    change the room that the line needs.
  - `LayoutHitTester.besideElementsXSs` reaches through the `InsertionResult` into the columns of its
    `MeasuredLine` for the inserted column. Make the result offer that column.
  - No caller reads all three values of `InsertionResult`.
  - `LayoutHitTester.centeredInRoomSs` takes the start and the end of the room as two adjacent `double`s that can
    be swapped.
  - Build no column for an element that is on no line. The preview before the first element and after the last
    takes its column from the projection of the insertion, so that its lyric slot comes from
    `StaffElementRun.isSyllableMissingAt`, as the slot of the committed element does. A column built for the
    preview alone would state that rule a second time. `LayoutHitTester.onHoveredElementXSs` needs only the
    reach, and reads `ElementColumn.Extents.of` with a `MeasuredElement` of the preview element and
    `Beaming.UNBEAMED`.
- **→ Pass 18o, 18p, 25.** `Beaming` is passed beside its `NoteElement`. Do not add a type that pairs the
  two, and do not pass `@Nullable Beam` in its place. A caller that holds a note on no line states the answer
  itself (`LayoutHitTester.onHoveredElementXSs`, `layout/LayoutHitTester.java:221`;
  `ui/component/score/GraceGlissandoPreviewOverlay.java:61`; the preview note, for which
  `ElementFrame.Preview.joiningBeamLayout` answers none), so a pair would have to accept any `Beaming` for any note,
  and a wrong pairing would still compile.
- **→ Pass 18o.** `dom/ProvisionalInsertion` keeps its own list of provisional accidental states and does
  not use `dom/ProvisionalStamps`, because it holds the states from one user action to the next, and a
  `ProvisionalStamps` lives only inside one try-with-resources statement. Do not merge them.
- **→ Pass 18o.** `layout/LayoutHitTesterTest` was added by pass 18c2 and is untriaged: its subject is the
  place of the insertion preview. Pass 18f added cases to it and to `layout/InsertionSpacingCalculatorTest`, for a
  note with a stored sideways offset, a missing lyric and a line with no room; they are untriaged too. Pass 18h
  changed both, for the preview and the appended element at the end of a line; the changes are untriaged.
  Pass 18i2 added `testANoteInsertedInsideACrescendoBetweenDynamicsLandsWhereTheCommittedLayoutPutsIt` and
  `testANoteInsertedBetweenADynamicAndTheCrescendoAfterItLandsWhereTheCommittedLayoutPutsIt` to
  `InsertionSpacingCalculatorTest`; they are untriaged.
- **→ Pass 18o.** `InsertionSpacingCalculator.calculateInsertion` measures from where the element in front of
  the inserted one stands before the edit, and its contract promises nothing when that element moves. A
  hairpin can move it. With *mf* on the first note of a two-note crescendo and *ff* on the note after the
  crescendo, a crotchet inserted in front of the *ff* lands 0.73 staff space right of its preview, together
  with the last note of the crescendo, because the wedge then needs its room between its own two notes.
- **→ Pass 18o.** An insertion reads the line's cautionary and the X of a bar before it from
  `MeasuredLine.solve()`, and the springs too: build no springs over a part of the line, because the lyric lift of
  the line depends on every gap. It matches only the case `LastColumnPin.BarBeforeCautionary` of the pin. The pin
  of the song's terminal is not the place of an inserted element, so the pin offers no X without its case.
  `solve()` solves again at each call; do not store a solution in `MeasuredLine`.
  `InsertionSpacingCalculator.hasRoomForSlides` checks none of its indices: its one caller, `ui/MusicEditOperations.applySlides`,
  passes only notes that do not have that slide. `LineKeys` is built only by its two `from` factories: keys that the song does not
  hold come from a `ProjectedLine`.
- **→ Pass 19d, Pass 19g, Pass 19h, Pass 19i, Pass 19j.** Paint
  state has two scopes in `util`, by decision of pass 19a. `GraphicsState.save(g2)`
  (`util/GraphicsState.java:53`) restores the paint, font, stroke and transform. It takes no list of
  properties, and gets none. `ClipScope.narrow(g2, shape)` (`util/ClipScope.java:51`) narrows the clip for a
  block, never replaces it, and restores the clip and the transform. A scope that hands its block a
  `g2.create()` child was refused, because a call on the parent still compiles: add none. Neither scope
  restores rendering hints or the composite. A block that must hand those back paints on a copy of the
  graphics, as `LineOverlayComponent.paintComponent` does.
- **→ Pass 22, Pass 25l, Pass 25r.** `e2e/LineOverlayTest` was added by pass 19b. It checks that the
  component of an overlay covers every pixel that the overlay paints, which is the contract of
  `LineOverlayComponent.PlacedInk.boundsSs`, for the insertion marker (25l) and for the preview element and
  the preview glissando (25r). The pass also changed `e2e/PixelCapture` (it paints a component into an image
  with a margin) and `e2e/ScoreDriver`: `awaitHostCanBePlaced` waits until a grace note can take its host,
  and `e2e/GraceEntryTest` and `e2e/ClickGestureTest` now call it (22). Those two are untriaged.
  `LineOverlayTest.testTheGlissandoRunsFromTheGraceNoteToTheHost` failed one time before that wait existed
  (seed -1016183275521521532): no glissando overlay showed. The cause is not confirmed. One state fits it:
  the release of the mouse button had not reached the application, and no glissando shows while the button
  is down. `ScoreDriver.isGraceEntryInProgress` is true also while the button is down. If the method fails
  again at the overlay, its message says whether a host can be placed, whether the preview is visible, and
  where it is.
- **→ Pass 25r.** `PreviewElementManager.trackMouse` clears the preview when a grace entry is in progress and
  no host can be placed (`ui/component/score/PreviewElementManager.java:438`). No test reaches that exit:
  pass 19b found no sequence of user actions that arrives there with a visible preview.
- **→ Pass 25g.** `e2e/ClickGestureTest.testTheClickThatBringsTheApplicationBackEntersNoNoteAndTheNextClickEntersOne`
  (`src/test/java/songscribe/e2e/ClickGestureTest.java:108`) failed one time during pass 19b (seed
  -3666209204793921821) and passed on the next run. The click reached the application and brought it to
  the front, and then for 10 seconds no component had the focus or the glass pane still blocked clicks:
  the run did not say which. The cause is not known. The timeout message of `AppDriver.awaitReturn`
  (`src/test/java/songscribe/e2e/AppDriver.java:749`) now names the focus owner, the focused window, the
  active window and the state of the glass pane, so read it at the next failure.
- **→ Pass 25r, 25s.** `e2e/StaffHeaderPointerTest` was added by pass 18h and is untriaged: its subject is
  the preview, a pending paste and a drag over the staff header.
- **→ Pass 25r.** `e2e/BarlineClickTest.testAClickReplacesTheBarlineBeforeACautionaryWithADoubleOneAndBack`
  is untriaged: its subject is the click that replaces the barline of a cautionary.
- **→ Pass 23e.** Pass 18h added the double-click on a cautionary to `e2e/KeyChangeTest` and changed
  `e2e/KeyChangeDriver`; the changes are untriaged.
- **→ Pass 18q, 19g.** `StemGeometry.computeBaseStem`, `unbeamedStemLengthSs` and `stemCenterXSs`
  require a note whose type has a stem, as `NoteElement.stemmedNotehead()` states. A note with no stem
  must not reach them: `ElementColumn.Extents`, `LayoutEngine.calculateUnbeamedStems` and
  `NoteRenderer.renderNoteHead` (before `renderStem` and `ElementFrame.stemLayoutOf`) check for a stem,
  `StemGeometry.flagBBoxLocalSs` checks for a flag, and the beam code of `LayoutEngine` and `BeamEnds` passes only
  members of a beam.
  Do not add a `StemmedNoteElement` subtype to carry the fact: which types have a stem would then be stated
  by the element type and again by the class that its factory builds, and every `isNoteWithStem()` check
  would stay, as an `instanceof`.
- **→ Pass 18o.** `layout/MeasuredLineTest` (a rest in the place of the second note of a glissando)
  holds a case that pass 12c changed, and `layout/EditFitGateTest` (named `AccidentalFitGateTest` until
  pass 18d) and `layout/KeyEditFitCalculatorTest` (whether an edit fits on a line) were changed by pass
  12d. Pass 18d added cases to the last two and to `layout/InsertionSpacingCalculatorTest`, and added
  `layout/LyricEditFitCalculatorTest`. All five are untriaged. Pass 18e added cases to
  `KeyEditFitCalculatorTest`, for which refusal names a key change that overfills two lines.
- **→ Pass 18q.** `LayoutEngine` holds beam, stem and slide work together. The placing work is in
  `HorizontalPlacement.of`, the one operation that solves, pins and nudges the columns of a line; no other production code writes
  `ElementColumn.setSpacedXSs`. Inside it, the cautionary is placed twice on purpose: the first place only gives the
  nudges the limits of the ties, and the second stands on the final X. With one place, before the nudges, a last note
  that is nudged right on a line that is too full would be under the accidentals. The computation of a tie is
  `TieLayout.of`, and `calculateTies` keeps only the loop.
- **→ Pass 18q.** `LayoutEngine` has two entry points, `layout` and `displaced`, that share the tie, slide,
  unbeamed stem and lyric passes and the operation that makes a `BeamLayout` from a `BeamLine`. Keep them
  shared when the class is divided. `horizontalNudges`, which limits the sideways offsets of a file at the load,
  uses the same lyric pass (`buildLyricLayout`), because the limit of a melisma needs the mark that the line
  before hands on, and the lyrics of a line alone do not always say that a melisma enters it.
- **→ Pass 18q.** The test helper `LineLayouts` drives `LayoutEngine` through `layOut` for seventeen test
  classes (`AnnotationPlacementTest`, `BeamLayoutTest`, `CautionaryKeySignatureTest`,
  `DisplacedLayoutTest`, `ElementColumnBuilderTest`, `EndingInkRectTest`, `HorizontalNudgesTest`, `HorizontalSpacingCalculatorTest`,
  `InsertionSpacingCalculatorTest`, `LayoutEngineTest`, `LayoutHitTesterTest`, `LineCrossingLimitsTest`, `MovedMarkHeightTest`,
  `NoteOffsetReadTest`, `StaffHeaderTest`, `StemGeometryTest`, `TieLayoutTest`). Pass 18h
  added `ClosedLine`, `linesClosedByABar`, `atOverfullWidth` and `barTypesBeforeTheSongsEnd` to the test
  helpers; every list of bar types stays in `dom/StaffElementFactory`. Its
  `narrowestSongToFit`, `committedLineFits` and `assertAcceptedExactlyWhereTheLineLeftFits` drive no
  engine: they serve the fit tests (`CautionaryKeySignatureTest`, `EditFitGateTest`, `InsertionSpacingCalculatorTest`,
  `KeyEditFitCalculatorTest`, `LyricEditFitCalculatorTest`, `MeasuredLineTest`,
  `KeyChangeDialogControllerTest`, `SongSettingsControllerTest`) and `LayoutHitTesterTest`.
- **→ Pass 18m.** The constructor of `LayoutResult` uses `HitRegistry.EMPTY` (`layout/LayoutResult.java:111`)
  as a placeholder until `withHitRegistry` (`:136`) attaches the registry of the line. A built line always
  has the region of its staff line, so nothing else needs an empty registry. Without the placeholder,
  `HitRegistry.EMPTY` has no reader: delete it.
- **→ Pass 18p.** Until pass 18m removes it, the delegate `LayoutResult.elementHitRectSs`
  (`layout/LayoutResult.java:190-192`) is the one caller of `ElementHitGeometry.elementHitRectSs`
  (`layout/ElementHitGeometry.java:44`, package-private). Decide where the click rectangle of an element is
  built. It is the region of an element (`layout/HitRegionBuilder.java:95`) and also the box of a flagged
  lint mark (`ui/component/score/LineSelectionHandler.java:175`), so `HitRegionBuilder` is not its only
  reader. It cannot move to `hit`, which may not import `layout`.
- **→ Pass 18p, Pass 19g, Pass 19h, Pass 25q, Pass 25s, Pass 25v.** `hit/HitTarget` is the one name of a thing on a staff line,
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

- **→ Pass 18m.** `LayoutResult.DecorationLayout.Plain` (`LayoutResult.java:526`) and `Sloped` (`:585`)
  need a type for the box. `Typeset` stores no width or height: it answers both from
  `content.regions()`, so that the box of a typeset decoration is the box of its content. A box type
  must not give `Typeset` stored dimensions. The constructors of `Plain` and `Sloped` pass the limit of four
  parameters (`.claude/rules/java.md`), and the review of pass 18k left them to this row for that reason.
- **→ Pass 18m.** `LayoutResult` holds the lyric layout of the line whole, as one `LyricLayoutBuilder.Result`,
  and its builder takes that `Result` as a parameter of `build`. Add no lyric field, setter or default to the
  builder: a call that leaves one out compiles, and the line then silently has no lyrics.
- **→ Pass 18m.** `LayoutResult` reserves `AnnotationSquiggle.depthBelowBaselineSs()` below the bottom of the
  box of every annotation (`LayoutResult.java:91`). That is an upper bound: the squiggle hangs from the
  last baseline, which is higher. Do not tighten it as a cleanup. `paintBelowMidlineSs` returns the value,
  and it sets the spacing between staff lines (`ui/component/score/StaffLinesLayout.java:100`), so a change
  alters how songs are laid out and is a question for the user.
- **→ Pass 19h.** `DecorationContentRenderer.draw` is the one loop that draws every `DecorationContent`; it
  switches on `TextItem` and `GlyphItem`. Do not merge the two into one record of a string and a font: the
  `SMuFLGlyph` would become a private-use `String` inside `layout`, and the music font would be a second
  producer of `DocumentScale.SsFont`. Do not merge `TextBlock` and `MetronomeContent`: only a text block has a
  last baseline (`TextBlock.lastBaselineOffsetSs`), which `AnnotationSquiggle.centerline(TextBlock)` reads.
  `AnnotationRenderer` builds the path of the squiggle on each paint, and only for an annotation with a lint
  finding; add no cache.
- **→ Pass 26f3.** Pass 26a rewrote `ui/AppearanceManager` and `util/SystemShadeDetector` in its check,
  without a review of them as a system. It refused a recovery when a theme change fails
  (`AppearanceManager.applyShade`, `:92`): a write of the old preference left the preference and the windows
  in disagreement, so the failure goes to the handler for uncaught exceptions. It wrote no unit test for the
  order of registration and read (`trackPreferredShade`, `:74`) or for a failed native read
  (`SystemShadeDetector.readShade`, `:140`), because neither can be arranged through the public API.
  `e2e/SystemAppearanceTest` and its driver `e2e/AppearanceDriver` were changed by pass 26a and are untriaged.
- **→ Pass 23h.** `e2e/PreferencesDialogTest.testTheScaleButtonKeepsItsPlayingColorAfterAThemeChange` was
  added by pass 26a and is untriaged.
- **→ Pass 25p, Pass 25l.** Pass 26a added `e2e/ThemeChangeTest`.
  `testTheOpenLyricFieldLooksTheSameAfterAThemeChange` (25p) and
  `testTheInsertionPointMessageLooksTheSameAfterAThemeChange` (25l) are untriaged.
- **→ Pass 25d.** Pass 26a gave `ui/component/ThemeAwareMatteBorder` one constructor (`:48`), which
  takes a set of `Side` (`:38`) and a `FlatLafKey<Color>`. It refused an `Insets` parameter, because
  its four `int`s can still be transposed, and a constructor that takes the name of a stock FlatLaf
  color, because that color has a custom key in `FlatLaf.properties` instead.
- **→ Pass 25f.** Pass 26a refused a unit type on `FlatLafKey`. Every numeric theme value but one is a
  pixel count that goes to a Swing `int` parameter, and `TitleKind`
  (`ui/component/score/TitleKind.java:90`) wraps that one, `SCORE_SUBTITLE_GAP`, in `Ss`.
- **→ Pass 26f4.** Pass 26a kept `UIUtils.spacingBorder(FlatLafKey<Insets>)` (`util/UIUtils.java:316`) in
  `UIUtils`, because Java cannot declare a member of `FlatLafKey<T>` for one `T` only.
- **→ Pass 28e.** A key of the generated `songscribe.Strings` is a `String`. Literal text passed as a title
  key to `OptionDialogs` or as the key of a `LocalizedMessage` compiles, and so does a message with more or
  fewer arguments than its pattern has placeholders. Only the generator of `Strings`
  (`build.gradle.kts:131-133`) can make a key type that no call site can construct. Pass 26c refused a key
  type declared in `ui`, because its constructor would accept any text.
- **→ Pass 25i.** `StartingMarkPrompt` answers its question with an `Optional<StartingMark.Answer>`, which is
  empty for Cancel, by decision of pass 26c: `StartingMark.Answer` holds only what `apply` can do.
- **→ Pass 22, Pass 25v, Pass 25z.** Pass 26c added e2e tests that are untriaged, because their subjects belong
  to these rows: the drag of a grace note onto the next note, and the click that places the host after a
  small movement of the mouse, in `e2e/GraceEntryTest` (22); `e2e/PasteBreathMarkPromptTest`, for the
  question of a paste that starts with a breath mark (25v); and the cases of `e2e/SaveFileTest` for Cancel
  and Escape on Revert to Saved, for Cancel on the question of File > New, and for the refusal of Print (25z).
- **→ Pass 28e.** The build finds a key of `Strings` that nothing reads by a search of `src/main/java` for the
  text `Strings.<CONSTANT>` (`codegen/src/main/java/songscribe/codegen/CheckConstantUse.java`). The match is
  textual on purpose: javac inlines the constants, and an annotation processor sees only the units that are
  compiled again.
- **→ Pass 18n.** `NoteAttachedStacker.seedTieArcIntoExtents` (`layout/stacking/NoteAttachedStacker.java:309`)
  reserves `TieLayout.outerCurve()` (`layout/TieLayout.java:198`), which leaves out the outline. The painted
  ink of a tie reaches `TieLayout.OUTLINE_THICKNESS_SS / 2` past that curve. State in the contract of
  `NoteAttachedStacker` that a tie reserves its painted ink, outline included, and make the reservation do
  so. A mark over a tie then stands 0.025 staff space farther away, so the visual gate of the pass covers it.
  State in the same contract that a mark clears the tie of its note by its padding. Move
  `testAFermataRestsOnTheTieOfItsNote` and `testTheInkOfAnAccentClearsTheTieOfItsNoteByItsPadding`
  (`src/test/java/songscribe/layout/TieLayoutTest.java:461,483`) to a new `NoteAttachedStackerTest`, measure
  them from the edge of the ink, and add rows for a staccato and for a trill, which clear a tie by the same
  rule and have no test.
- **→ Pass 18n.** `DynamicGrouper.Member.OfDynamic` stays a class with a private constructor: a record's
  public constructor would take a geometry and an index of different elements. `StructuralStacker` places a
  dynamics group of any size by one path, `resolvePlacement` and `DynamicPlacement`; add no path for a group
  of one, because a change of a wedge's anchor or of a dynamic's side would then move a lone mark and not a
  grouped one.
- **→ Pass 18n.** `ArticulationRenderer` takes `layout.xSs()` as the left edge of the ink, which
  is right only while the width of an articulation's layout is `ArticulationInk.widthSs()`. No
  type carries that: a change of the width that the stacker gives an articulation must change the renderer.
  `ArticulationInk` answers its size with no side, and its box, `boundsSs(Direction)`, with one: the two
  staccato glyphs have one size, and boxes at different heights.
- **→ Pass 19g.** `HairpinShape.Tip` stays in `shape`, apart from `layout`'s `SpanEnd`: `shape` imports no
  project package. `Hairpin.Kind.closedTip()` returns it.
- **→ Pass 19g.** `src/test/resources/fixtures/hairpins.musicxml` is the only fixture with a
  hairpin, so `scripts/compare-rendering.sh` sees a hairpin only there. It is written by hand. Its last two
  lines show a wedge shorter than the minimum only while their notes fill a line of the fixture's page
  width; a change of spacing that gives those lines room makes them show a full wedge, and nothing reports
  it.
- **→ Pass 19d, Pass 19g, Pass 19h.** A renderer draws `LineInvariants.layoutResult()`, which in the
  grace-note preview is the displaced one (`LayoutEngine.displaced`, `ui/component/score/LineRenderer.java:115`).
  So no renderer moves a mark for the preview: add no shift to `ElementFrame` (`ui/renderer/ElementFrame.java:35`,
  sealed: `InLine`, `Preview`), which also answers the stem and the joining beam of the note that is drawn
  (`stemLayoutOf`, `joiningBeamLayout`). The attachment renderers and `LyricTextRenderer` take `InLine` only.
- **→ Pass 19d, Pass 19g, Pass 19h.** `ui/renderer/LineHighlights` owns every highlight: `null` means
  none, and each caller has its own fallback. `decorationColor` takes the index of the owner element (`:345`) or
  none (`:334`). Every ink color of the score is in `ScoreColors`. By decision, the beam and the slide decide their
  own fact and ask `LineHighlights.colorOf` for its color (`BeamGroupRenderer.java:117,121`,
  `SlideRenderer.java:106`): do not move their rules there.
- **→ Pass 19d, Pass 19g.** `ui/renderer/ScaledGlyph` holds the drawing of a glyph at a scale (`draw`, `:74`) and
  the two origin conversions (`originXSs`, `:58`; `originYSs`, `:67`), and `BravuraFont.fontAt` caches the scaled
  font. `RenderingUtils` is deleted: add no static bag again. Pass 19c changed `ui/renderer/GlyphRunTest`, which
  is untriaged.
- **→ Pass 19i.** `LyricConnectorLayout` (`layout/LyricConnectorLayout.java:29`) is an extent, a kind
  and an `AnchorSyllable`: `OnThisLine(elementIndex)` or `OnEarlierLine`; `between` (`:51`) keeps its width from
  being negative. Pass 19c added `syllableRunningInto` and `nextSyllableOfWord(LyricPosition)` to
  `dom/LyricChain`, and `LineHighlights` reads both. `Kind` has one value for each rule of drawing: `HYPHEN`,
  `DANGLING_HYPHEN` (a hyphen that waits for a syllable on this line) and `EXTENDER`. Add no kind for a mark that
  leaves the line: `LyricLayoutBuilder.Result.markIntoNextLine` states that. The box of a syllable and the box of
  a "?" stay two lookups of `LayoutResult`, `getLyricBox` and `getLyricPlaceholder`, because each reader asks one
  of the two questions.
- **→ Pass 25s, Pass 26f11.** `LineHighlights.Playing(line, noteIndex)` (`ui/renderer/LineHighlights.java:56`) is
  kept across paints, so the index can be stale: keep the `hasIndex` tests (`:66`, `:179`). `Playing.linesReached`
  (`:102`) is the one statement of the lines to repaint in playback (`PlaybackController.java:161`), and must grow
  with the color rule. `LineComponent.drawnLayoutResult`, which can be displaced, is for painting alone
  (`LineRenderer.java:115`); hit tests, insertion measuring, overlays and `LyricEditor` read `getLayoutResult`.
- **→ Pass 25p, Pass 26f11.** Pass 19c added `testTheHyphenThatEntersALineLightsWithTheSyllableOnTheLineAbove` and
  `testTheSyllableStaysLitWhileATiedNoteOnTheNextLinePlaysAndItsFirstNoteDoesNot` to `e2e/LyricEditorTest`, and
  changed the playback helpers of that class. Pass 18k changed `LyricEditorDriver.openLyricEditorOn`, which now
  asserts that the click selected a note and that Edit Lyric is enabled. All are untriaged. The class and its lyric fixtures are the subject
  of 25p; what stays lit during playback, which the two cases and the helpers test, is the subject of 26f11.
- **→ Pass 22, Pass 25r.** `e2e/GraceEntryTest.testAnEndingFollowsItsNotesWhileTheHostIsPreviewed` was added by
  pass 19c, which also changed `e2e/ScoreDriver` and `e2e/HitRegionDriver`. All are untriaged. The grace entry
  that waits for its host is the subject of 22; the preview under the pointer, for which the line is drawn
  displaced, is the subject of 25r.
- **→ Pass 19d, Pass 19g, Pass 19h, Pass 19i, Pass 19j.** The renderers of these rows are stateless
  singletons with a public `getInstance()`, a form that `guides/conventions/singletons.md` forbids. Pass 19e made
  its renderers classes of static methods with a private constructor, `NoteRenderer` for example. Give each
  renderer that the class design of the row keeps the same form. The renderers get no common interface: no code
  would call through it, and their entries take different subjects. An entry takes its parameters in the order
  invariants, frame, subject, graphics. The rule on color is stated once, in `ui/renderer/package-info.java`, and
  the rule on recording once, on `ElementFrame.Preview`: do not repeat either on a renderer.
- **→ Pass 19d, Pass 19g, Pass 19h, Pass 19i.** `LineInvariants.staffPositionToComponentYSs(StaffPosition)`
  (`ui/renderer/LineInvariants.java:66`) is the one conversion of a staff position to a Y of the component. A
  renderer adds no position to `middleLineYSs` by hand. `ElementFrame.setPartColor` (`ui/renderer/ElementFrame.java:59`)
  sets the color of a part of an element, and does nothing in the preview: write no `instanceof` on the frame.
- **→ Pass 25l.** `InsertionMarkerOverlay` (`ui/component/score/InsertionMarkerOverlay.java:85-88`) adds staff
  positions to `LineComponent.getMiddleLineYSs()` by hand. It holds no `LineInvariants`, which owns that conversion
  for the renderers.
- **→ Pass 18l, Pass 18n.** The constructor of `StaffExtents` takes the span of its line as one `Footprint`
  (`layout/StaffExtents.java:165`), and clamps every X into it. The insertion preview has a span that reaches past
  the notehead on both sides, so a span need not start at 0. `add` (`:368`) appends the reservations of another
  instance, and `without` (`:379`) answers a copy less them. `without` is exact only because the class keeps a
  list of reservations and computes the extreme at each query. A change to a stored extreme breaks it.
  `layout/StaffExtentsTest` was added by pass 19e for that promise and is untriaged.
- **→ Pass 18n.** The signs of a key change inside a line and of a cautionary reserve room for marks only, by a
  decision of the user (*Settled promises*, *Spacing*). `VerticalStackingCalculator`
  (`layout/stacking/VerticalStackingCalculator.java:66-68,90-93`) collects them apart, adds them to the layers of
  the marks after it takes the content that sets the height of the line, and `SystemStacker`
  (`layout/stacking/SystemStacker.java:127`) leaves them out for the credits. Do not merge them into the content of
  the notes, as the accidentals of notes are. `layout/KeySignatureClearanceTest` and `layout/PreviewArticulationTest`
  were added by pass 19e and are untriaged. `src/test/resources/fixtures/marks-over-key-changes.musicxml` is the
  only fixture whose marks stand over key signs, so `scripts/compare-rendering.sh` sees them only there.
- **→ Pass 18m.** `LayoutResult.BeamLayout.stemInsetSs` (`layout/LayoutResult.java:467`) answers how far short of
  its tip the stem of a member of a beam is drawn. It reads only the two layout records, so it stays there and not
  on `BeamMetrics`. A reader computes no inset of its own.
- **→ Pass 18m, Pass 18o, Pass 18q, Pass 25e.** `Key.AccidentalRun` (`dom/Key.java:171`) is the one model of a drawn key
  signature: each sign with its X from the left edge of the run, and the width of the run. `KeySignatureExtent` is
  deleted. Walk no list of signs to add up a width or an X, and store no pair of keys to ask for them again.
- **→ Pass 25r.** `e2e/LineOverlayTest.testThePreviewArticulationsStandWhereTheInsertedNoteDrawsThem` was added by pass
  19e and is untriaged.
