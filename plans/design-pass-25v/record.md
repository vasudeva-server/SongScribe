# Design Pass — `ui/component`: score view

Run by `/design-pass 25v` — register row `25v`, *Score view*.

**Status:** 🔄 in progress

**Target.** Production:

- `src/main/java/songscribe/ui/component/ScoreView.java`
- `src/main/java/songscribe/ui/component/ScoreViewController.java`
- `src/main/java/songscribe/ui/component/ScoreViewRefresh.java`
- `src/main/java/songscribe/ui/component/ScoreInputHandler.java`
- `src/main/java/songscribe/message/notification/MusicSelectionDidChangeNotification.java`

Tests: no test class is named for a type of the target. A unit test of the target goes in
`src/test/java/songscribe/ui/component/`. The e2e tests whose subjects are in the target, with the
untriaged ones that *Findings claimed* names:

- `src/test/java/songscribe/e2e/ZoomTest.java`
- `src/test/java/songscribe/e2e/OpenFileTest.java`
- `src/test/java/songscribe/e2e/ScoreModeKeysTest.java`
- `src/test/java/songscribe/e2e/CommandUndoTest.java`
- `src/test/java/songscribe/e2e/PasteTest.java`
- `src/test/java/songscribe/e2e/PasteBreathMarkPromptTest.java`
- `src/test/java/songscribe/e2e/LastInsertionTest.java`

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 alone, because its items create and dissolve types. Step 3 gets its own document. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | The review is complete, and it leaves no finding open. 16 findings and one found defect were fixed; none was declined, and the advisor and the user decided nothing. `SelectionCoordinator.setSelection` now announces each change of the selection, which replaces the decision of pass 20a in *Findings claimed*: the toolbar and the menus follow the band during a drag selection, and not only at the release. `EditModeManager.isGraceEntryOrPlacementInProgress` is the one answer to whether an entry or a placement waits. |
| 8a Suite gate | ⏳ | n/a | — | |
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
each turned out to be. Deleted from that file when claimed. An item whose tag also names
another pass stays in that file for the other pass.

- **→ Pass 25v.** Pass 26f8 dissolved `ZoomController`. `ScoreView` owns the zoom of its view: a control calls
  `zoomTo(ZoomPercent)` (`ui/component/ScoreView.java:819`), and only the wheel and the pinch give a point, through
  the private `zoomTo` (`:817`). The rule for a turn of the wheel is `ViewScale.ZoomPercent.scaledByWheel`. The
  layout alone places the overlays on a zoom (`validateTree`), and `fitLyricEditorToZoom` (`:835`) moves the
  lyric editor. `ScoreInputHandler.mouseWheelMoved` keeps its own form of the test that
  `UIUtils.isMenuShortcutKeyDown` (`ui/UIUtils.java:122`) holds, because the user said not to change that code.
- **→ Pass 25v.** Pass 26f8 added two e2e tests to `e2e/ZoomTest`, which are untriaged:
  `testAZoomWhileAPlacementWaitsKeepsItWaiting` and `testANewDocumentStartsAtTheNaturalZoom`. No test covers
  the pinch.
- **→ Pass 25v.** The name of an undo step is an `OpName` (`dom/OpName.java`), made
  only from a `Strings` key. A key is turned into an `OpName` where the edit is named.
  `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so a pass that moves one of these
  keeps the type. Pass 24d made each edit of `ui/MusicEditOperations.java` name its own step from `undo/OpNames`, so
  `ScoreViewController.editLastInsertion` (`ui/component/ScoreViewController.java:185`) takes no action to borrow a name
  from. Do not give it one again. `UIAction.getUndoOpName` (`ui/action/UIAction.java:479`) remains for an action whose edit
  names nothing. The producers of these rows: `ScoreViewController.java:523` makes a name from a key, and `:511` and
  `:549` to `:625` take theirs from `OpNames` (25v).
- **→ Pass 25v.** `PreviewFollower` makes the preview follow a zoom: its constructor observes
  `ScoreView.zoomPercent()` (`ui/component/score/PreviewFollower.java:71-74`). Keep that observation out of
  `ScoreView`: a `ScoreView` with no main window, as a headless conversion makes it, must subscribe no preview
  handler, so only `SongScribe.buildMainWindow` builds a follower. Design pass 26b put it there on purpose.
- **→ Pass 25v.** `ScoreView.applyZoomPercentAndReanchor` (`ui/component/ScoreView.java:883`) reads the
  largest scroll position after the new layout, because a zoom can show or hide a scroll bar. No test covers
  that: `ZoomAnchorTest` gives the largest scroll position to `ZoomAnchor` directly.
- **→ Pass 25v.** `ScoreView.setActiveScript` (`ui/component/ScoreView.java:606`) has no caller, so
  nothing posts `ActiveScriptDidChangeNotification`. It is not dead: the user plans a control that
  changes the script shown. `SongDocument` holds the active script.
- **→ Pass 25v.** A decision of pass 13 binds the score components. The previews write their
  detached copies through `ElementWrite.writeDetached`
  (`ui/component/score/PreviewElementInserter.java:227-228`,
  `ui/component/score/PreviewElementManager.java:706`, `ui/action/NoteEntrySelection.java:59`, `:61`), and
  `ScoreViewController.invalidateMetadataViews` (`ui/component/ScoreViewController.java:346`) is
  an exhaustive switch over the `DocumentMutation` records, so the planned editor for the under,
  Bangla and translated lyrics (`TODOS.md`) classifies its record there, as will an editor of the
  footnotes or the row height adjustment, which no plan names yet. `LyricsChange`, `FootnotesChange`
  and `RowHeightAdjustmentChange` have no edit that makes them today. The only reader of the row
  height adjustment is `HeaderBuilder` (`io/musicxml/HeaderBuilder.java:208`), so it changes nothing
  on screen; *Settled promises* (*Spacing*) states that it stays so until a UI edits it.
- **→ Pass 25v.** Pass 23h gave the drag of notes one owner. `ScoreView` holds the only
  `NoteDragHandler` (its field `noteDragHandler`), and `NoteDragHandler.end`
  (`ui/component/score/NoteDragHandler.java`) is the one end of a drag. The release calls it, and so does
  `ScoreView.finishPendingEntry`. A listener that exists only during a drag calls it when Swing did not deliver the
  release (`NoteDragHandler.endIfReleaseWasLost`); no test covers that case, because no gesture reaches it.
  While a drag is open, a command does nothing. Two places keep that rule, and both ask `ScoreView.isDraggingNotes`:
  `ScoreView.processKeyEvent` for each key, and `UIAction.actionPerformed`
  (`ui/action/UIAction.java:491`) for each action. Do not add the drag to the enabled state of an action, because each press
  on a note would then make the toolbar flicker. A quit is the exception, because the app cannot tell Cmd+Q from a logout: it
  ends the drag, records the move and asks whether to save. *Settled promises* (*Dragging notes*) holds this decision.
- **→ Pass 25v.** The up and down arrow keys move the selected notes through `ScoreViewController.shiftSelectionPitch(Direction)`,
  which refuses the edit with a beep during playback, by the same test as `editLastInsertion`
  (`refusesEditDuringPlayback`), and then calls `MusicEditOperations.shiftPitch(Direction)`. The class `PitchShifter`
  is deleted. Keep the refusal in the controller, and not in `ScoreInputHandler`. Two other keys of `ScoreInputHandler`
  change the song without that test: Enter, through `InsertionPointMode.place()`, and Escape, through `GraceEntry.cancel()`.
  Pass 25q did not examine if either can happen during playback.
- **→ Pass 25v.** `Insertion` (`ui/edit/Insertion.java`) holds the placed
  `StaffElement` and derives the line and the index from it, because a modification rule can delete an element
  beside it when the edit closes. `LastInsertion.songDidChange` (`ui/edit/LastInsertion.java`) keeps a pending
  insertion only while its element has a parent line. The four edits at the last insertion are statics of `MusicEditOperations` that take an `Insertion`:
  give none of them a line with an index. `e2e/LastInsertionTest` tests the keys that make these edits.
- **→ Pass 25v.** The state of the tuplet menu is in a `SelectionCache` of `SelectionCoordinator`
  (`ui/selection/SelectionCoordinator.java:76`, `:464`), and `invalidateSelectionCaches` (`:468`) clears it. Hold no
  answer about the selection in a field of `ScoreViewController`. `SELECTION_REVALIDATION_PRIORITY`
  (`ui/component/ScoreViewController.java:116`) is there only so that the selection is corrected before any other
  handler of a song change reads it.
- **→ Pass 25v.** Two decisions of pass 20a bind the callers of `SelectionCoordinator`.
  - A caller of a selecting operation announces the change with `ScoreView.selectionChanged()`. Only
    `revalidate` announces for itself. The operations do not announce, because a drag assigns at each mouse
    move and announces once at the release, and because `ScoreViewController.editSelection`
    (`ui/component/ScoreViewController.java:479`) clears the selection in a `whenAccepted` follow-up, which runs
    before the handlers of `SongDidChangeNotification` invalidate the layouts. It announces with
    `score.clearSelection()` after the edit (`:488`). No handler that fails on an earlier announcement was
    looked for.
  - What a mouse press leaves for the click is one sealed value, `Press` of `LineComponent`, and the rubber
    band is one sealed value, `bandState`. `LineComponent` starts each press with `beginPress` and ends the
    band at every release.
- **→ Pass 25v.** `e2e/ScoreModeKeysTest` and
  `e2e/CommandUndoTest.testTheCommandAddsItsMarkOverTheSelectionAndOneUndoRemovesIt`, with its cases for a tie, a first and
  second ending, a crescendo and a beam, are untriaged: their subjects are the mode keys of the score, and the span and tie
  edits that the score's actions request.
- **→ Pass 25v, Pass 25w, Pass 25x, Pass 25y, Pass 25z.** The bus holds a
  process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`).
  A pass that judges one of its callers decides only whether the listener has an owner, not
  whether it stays reachable. The callers:
  `ui/component/ScoreViewController.java:141` and `ui/component/ScoreView.java:232` (25v),
  `ui/component/StatusBar.java:89` (25w), `ui/component/TupletPopupButton.java:55` (25x),
  `ui/component/ModeCycleButton.java:62` (25y), `ui/component/MainFrame.java:230` (25z).
- **→ Pass 25v.** Pass 28a made the property of a preference the only report of its
  change, so no notification on the bus names a preference. `ScoreViewController` follows
  `PAGE_SIZE` (`ui/component/ScoreViewController.java:143`) through a process `Bindings` of its own.
- **→ Pass 25v.** `ScoreViewController.songDidChange` collects the lines a change reaches in its
  own loop over `batch.mutations()` (`ui/component/ScoreViewController.java:304`), and
  `invalidateLyricTextViews` filters the batch in its own loop (`:375`). Pass 14b refused a
  method on `MutationBatch` that folds a caller's function over the mutations: its whole
  contract would come from the function, so the batch would own no invariant in it. The
  per-mutation reaches have their owners, `dom/TieReach.reach` and `KeyInheritance.keyMoveReach`.
  `MutationBatch` takes a query only when it can be stated without a caller, as `linesTouched`,
  `deletes` and `hasMutationOf` are.
- **→ Pass 25v, Pass 25x, Pass 25z.** The types of these rows that read the
  notifications below are `ScoreView` and
  `ScoreViewController` (25v), `TupletPopupButton` (25x) and `MainFrame` (25z).
  `DocumentDidLoadNotification` and `ActiveScriptDidChangeNotification` hold no
  song, and `LintInputsDidChangeNotification` holds no state
  (`message/notification/LintInputsDidChangeNotification.java:26-28`). Pass 14b removed the
  song because no handler of the three read it; the song is on `SongDidChangeNotification`,
  which is posted with the mutations of that song. A handler of a load reaches the new song
  through the view. A pass gives either notification a song only together with a handler that
  reads it.
- **→ Pass 25v (Score view).** `ScoreView.openFile` (`ui/component/ScoreView.java:288-354`) is the one
  place that turns a `SongLoadResult` into an alert: one exhaustive `switch` over the ten results, each case
  writing its own log line and yielding `refuse(...)` (`:370`), which shows the error alert under
  `Strings.ALERT_TITLE_FILE_ERROR` and returns `false`. Pass 16e kept it so, and rejected two alternatives: a
  wrapper type around the load result (only this method would read it, and it would dispatch the same cases
  again), and a result variant for a line wider than every page (`PageModel.fitsEveryPageSize`, tested in the
  `Success` case at `:291`), which would give `io` its first dependency on `layout`. `Success` means "the file
  reads", not "the file opens". Do not add a second switch, a wrapper, or an alert with its own title: the
  title is a settled promise (see *Files that cannot open* in *Settled promises*). `OpenFileTest` holds
  three methods for a refused file on purpose: one that proves the wiring (an invalid MusicXML file), the line too wide for every
  page (the one refusal of a file that loaded), and a foreign file that names no software (the one case that
  chooses its text). `SongFileLoaderTest` proves which result each file gives. Add no e2e method for another
  result, and no unit test that lists the alert of each result: choosing a message for a result is display
  wiring.
- **→ Pass 25v.** *Settled promises* (*Page and display*) says that a score at 100% is life-size on
  every display. Each conversion of `ViewScale` (`ui/ViewScale.java`) holds `DISPLAY_FACTOR`, which comes
  from `GraphicUtils.physicalDpi()`, the physical dpi of the main display when the app started. A window on
  another display, or a main display changed while the app runs, is not life-size. The score view
  decides whether its scale follows the screen that holds its window, as MuseScore's does
  (`QScreen::physicalDotsPerInch` of the window's screen).
- **→ Pass 25v.** `hit/HitTarget` is the one name of a thing on a staff line,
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

- **→ Pass 25v, Pass 25z.** Pass 26c added e2e tests that are untriaged, because their subjects belong
  to these rows: `e2e/PasteBreathMarkPromptTest`, for the
  question of a paste that starts with a breath mark (25v); and the cases of `e2e/SaveFileTest` for Cancel
  and Escape on Revert to Saved, for Cancel on the question of File > New, and for the refusal of Print (25z).
- **→ Pass 25v.** `LintMarkWasHoveredNotification`, which `LinePointer.lookUp` posts, stays an event
  on the bus. Pass 25n refused a direct call from `LineComponent` to `LintCalloutController`: `ScoreView` makes that
  controller in its constructor and does not hold it, and the hover is no request to one receiver. The hover tooltip and
  the callout (the tooltip that a selected lint row shows) get no common type, because Swing's `ToolTipManager` owns the
  popup of the first and `LintCallout` that of the second. Both take their place and text from
  `LineComponent.placeLintToolTip` (`ui/component/score/LineComponent.java`). Add no second path to either.
  `LinePointer.lookUp` (`ui/component/score/LinePointer.java`) posts it one time when the pointer enters a mark. A post on
  every move would make `LintCalloutController.lintMarkWasHovered` (`ui/component/score/LintCalloutController.java:90`)
  dismiss an open callout on each move inside the mark. `LinePointerTest` states this.
- **→ Pass 25v.** `LineComponent.requireLayoutResult` is the one read of the layout of a line, and it lays the line out when
  it must. Pass 25s deleted the read that answered null for a line that is out of date, because each caller then did
  nothing. Add no partial read back.
- **→ Pass 25v.** `Press` (`ui/component/score/Press.java`) is decided at the press and kept for the click. So a drag that
  `ScoreView.finishPendingEntry` ends before the release changes nothing for the click: it still names the pressed note.
  A press during playback is `Press.Refused`, and its click does nothing also when playback ends before the release.
- **→ Pass 25v.** Pass 18m moved the scroll helper of `e2e/ZoomTest` to
  `ScoreDriver.scrollToAQuarterOfTheViewWidth`. The change is untriaged.
- **→ Pass 25v.** Pass 21 put every rule of what a paste lands in `dom`. `Fragment.preparePasteAt`
  (`dom/Fragment.java:131`) gives a `FragmentPaste.Outcome`, and `FragmentPaste.prepare` (`dom/FragmentPaste.java:181`)
  decides both halves of the breath-mark rule from what the paste replaces. Put no such rule back into
  `ScoreViewController.preparePaste` (`ui/component/ScoreViewController.java:678`), which keeps only the alerts, the
  confirm, the fit gate and the question about the starting mark.
- **→ Pass 25v.** `FragmentPaste.land` and the landing of `ScoreViewController.PastePreparation.Ready`
  (`ui/component/ScoreViewController.java:648`) run once, on the line as it was. Pass 21 kept this as a contract, with no
  flag: each caller lands in the edit that follows the preparation. Fresh clones inside `land` are refused, because the
  step that sets the starting mark holds an element that the preparation saw.
- **→ Pass 25v.** `PasteAction` (`ui/action/PasteAction.java:65`) asks `ScoreView.hasClipboardContent`
  (`ui/component/ScoreView.java:923`), a yes or no. An empty clipboard has one form, a clipboard with no fragment, and
  `ClipboardManager.requireFragment` throws on it. No `Fragment` is empty.
- **→ Pass 25v.** Pass 26e added `testADurationChosenForASelectedNoteReplacesItAndOneUndoBringsItBack` to
  `e2e/CommandUndoTest`. It is untriaged.
- **→ Pass 25v.** `LineInvariants.editedLyricElement()` (`ui/renderer/LineInvariants.java`) is the one answer to which
  syllable the open lyric editor hides. It is `null` also when the editor holds another script than the one shown. The two
  scripts cannot differ now, because `ScoreView.setActiveScript` has no caller. The pass that gives it one must
  decide what an open editor does when the shown script changes, because `setActiveScript` does not close it.
  `LyricEditor` keeps the script that it opened on, by a decision of pass 25p.
- **→ Pass 25v.** `ScoreView` owns which lyric editor is open, by a decision of pass 25p. Every way to open
  the editor goes through `ScoreView.openLyricEditor`, which does nothing while one is open. Only `addLyricEditor` and
  `removeLyricEditor` of `ScoreView` write its field and its overlay child, and always together. Put no test for an open
  editor back into the double-click paths of `LineComponent`. A press on the score or in the Messages panel while the
  lyric does not fit closes the editor at the press and shows the alert at the release, so that the component under the
  pointer gets the whole click. A press anywhere else does not end the edit: only a loss of focus does.
- **→ Pass 25v.** `PreviewElementManager` owns the whole preview of one score view: the element, its place, whether it shows,
  and the report to the status bar (`PositionedPreviewDidChangeNotification`). Put none of it back into
  `EditModeManager` or `ScoreView`. Three rules bind the class. `setPreviewElement`
  (`ui/component/score/PreviewElementManager.java:142`) discards the measured place of a grace note's host before
  it places the preview. Each path that changes the preview tells the overlays exactly once.
  `renewPreviewElement` (`:161`) stays apart and places nothing, because after an insertion the layout does not
  hold the placed element yet.
- **→ Pass 25v.** What the next click enters has one owner, `EntryState` (`ui/edit/EntryState.java`),
  which `EditModeManager.getEntryState()` answers. It holds an immutable `EntryChoices`: the element type, rest mode, the dots, the
  accidental and the articulations. An action that chooses a part of it implements `UIAction.EntryChooser`
  (`ui/action/UIAction.java:181`) and calls `choose()`, which posts `EntryStateDidChangeNotification` (`ui/edit/EntryState.java:62`).
  `ScoreViewController` (`:148`) rebuilds the preview element from it, and `ActionReflector` (`:76`) the check marks. A check
  mark only shows the entry state or the selected run: never read one to find what the next click enters. A new
  decoration of a new note goes into `EntryChoices`, and `NoteEntrySelectionTest` takes its cases from the enums.
- **→ Pass 25v, Pass 25z.** `MainFrame` builds `Actions` after the `ScoreView`, because an action reads the score view
  in its constructor, and hands it on through constructors. A
  reader that needs one command takes that command, and not `Actions`. The score view cannot take it through a constructor, so `ScoreComponent.openSongSettingsAt` is the one route
  from the score to a command, through `MainFrame.getInstance().getActions()`. That call fails while the constructor of
  `MainFrame` runs. The constructor of `Actions` gives `ActionReflector` its list, because `ScoreView` builds the
  reflector first.
- **→ Pass 25v.** `ScoreView.startDocument` puts the view into edit mode and resets the entry choices before it posts
  `DocumentDidLoadNotification`. Do not move this into a handler of that notification: the other handlers must run after it.
- **→ Pass 25v, Pass 25z.** The `Actions` constructor (`ui/action/Actions.java:146`) needs
  `EditModeManager.init` to be complete. `ScoreView` calls that in its constructor
  (`ui/component/ScoreView.java:222`), after the overlay of the preview is installed, because
  `InsertionPointMode` adds its marker to the view when it is built.
- **→ Pass 25v.** Pass 22 added these e2e tests, which are untriaged: in `PasteTest`,
  `testAReleaseAfterEscapeCancelsAPasteEntersNothingInEditMode` and
  `testTheModeButtonIsDisabledWhileAPasteWaitsForItsPlace` (25v).
- **→ Pass 25v.** Pass 26f2 added this e2e test, which is untriaged:
  `OpenFileTest.testAFileThatNoLongerExistsShowsTheFileNotFoundAlertAndTheOpenSongStays` (25v).
- **→ Pass 25v.** Pass 25g added the e2e test
  `PasteTest.testASwitchToAnotherApplicationCancelsAPasteThatWaitsForItsPlace`, which is untriaged.
- **→ Pass 25v.** Pass 25k settled the overlays above the score. `ScoreView` is their only host: the interface
  `OverlayHost` and the move of an overlay to another host are deleted, because nothing used them, and
  `specs/184-pagination.md` says what the pages must write. The constructor of `LineOverlayComponent`
  (`ui/component/score/LineOverlayComponent.java`) adds the overlay to its score view as its last statement, so a creator
  adds nothing, and an overlay is a child of one view for its whole life. The base class keeps the last placement as one
  value, `Shown`, which is null while the overlay is hidden, and tells a subclass of a change between hidden and shown
  through `visibilityDidChange()`. Do not override `setVisible`: the constructor calls it before the fields of the subclass
  exist. `ScoreView.addOverlay` always puts the component that is added last on top.
- **→ Pass 25v.** Nothing retargets an overlay after the line components are made again:
  `LineOverlayComponent.followTargetLine` hides an overlay whose line component left the score view, and
  `PreviewFollower` places the preview again after a song change and after a load. `PreviewElementOverlay` alone holds the
  hidden cursor and sets the cursor of the score view: put no cursor code into the base class. `HIDDEN_CURSOR` stays
  `@Nullable`, because a headless toolkit makes no cursor.
- **→ Pass 25v.** `MainPanel` (`ui/component/score/MainPanel.java`) is the one way from `ScoreView`, `ScoreViewController`
  and `PreviewElementManager` to the staff lines and the text blocks. It has an operation for each change
  (`songDidChange`, `fontsDidChange`, `titlesDidChange`, `lyricsDidChange`, `footnotesDidChange`,
  `rebuildLineComponents`, `invalidateLineLayouts`, `invalidateFirstLineLayout`, `setPlayingNote`), and
  `findLineComponent` finds the component of a line by the identity of the line. `StaffPanel` is package-private. Add no
  getter for a child panel, no lookup of a component by index, and no index stored beside a line:
  `specs/184-pagination.md` replaces the one stack of lines behind these operations.
- **→ Pass 25v.** A text block reads its font from the song each time it builds its content, through
  `TextBlockComponent.viewFont` or the `FontKey` of `TitleKind`. No component holds a copy of a font of the song, so a font
  change has no order to keep in `ScoreViewController.songDidChange`. The under-lyrics, the Bangla lyrics and the translation
  are one component, `LyricBlocksComponent`, because they share one left edge. A change of the metadata refreshes it too,
  because the header of the translation says whether the translation is official.
- **→ Pass 25v.** `StaffPanel` builds its line components in its constructor, so it is never empty. `ScoreView.showDocument`
  then builds them a second time while the score view is constructed. Pass 25t accepted this, because the alternatives were
  a panel that can be empty or a spacing of no lines, and each needs null tests.
- **→ Pass 25v.** `ScoreViewController.setMode` (`ui/component/ScoreViewController.java:407`) is the one change of
  mode. It writes the mode, clears the selection and rebuilds the preview element in edit mode, and then posts
  `ModeDidChangeNotification`, so that every handler reads the new mode. `ScoreView.setMode` (`ui/component/ScoreView.java:734`)
  records the mode alone, and the controller is its only caller. Do not make the notification a request again.
- **→ Pass 25v.** Each `ScoreView` builds the `PlaybackController` of its own score
  (`ui/component/ScoreView.java:179`) and gives it out with `playback()` (`:237`). The parts of the view ask
  `score.playback().isPlaying()`: `ScoreViewController` (`:177`, 25v), `PreviewElementManager` (`:431`),
  `LineComponent` (`:378`, `:562`) and `LineSelectionHandler` (`:263`). Put no static back. The constructor of the
  controller only stores the view, because the view is still in its own constructor: call nothing on the view there.
  Only while a song plays does the controller observe the preferences, so a dropped view stays reachable from no preference.
- **→ Pass 25v.** `ScoreView.setPlayingNote` (`ui/component/ScoreView.java:593`) alone shows which note plays, and
  null clears the highlight. It does not start or stop a playback. It gives each line panel its value, with no lookup of a
  line component by line, and it asks `LineHighlights.Playing.linesReached()` one time for each note. Keep no second record
  of the lit lines.
- **→ Pass 25v.** `PlaybackState` holds only `PLAYING` and `STOPPED`. A rewind clears the selection with a direct call of
  `ScoreView.clearSelection()` (`PlaybackController.rewindToBeginning`), and only when something is selected, because
  `clearSelection` announces also when nothing is. `ScoreViewController.playbackStateDidChange` repaints the score at a stop:
  pass 26f11 kept that repaint on purpose, although a review called it wasted work.
- **→ Pass 25v.** Each `ScoreView` builds one `PreviewElementManager` (`ui/component/ScoreView.java:219`), after its layout
  and its main panel, because the manager adds the overlays to the view, and gives it out with `getPreviewManager()`
  (`:414`). The overlays and the state of the preview live and end with the view. Put no static back. The next statement
  calls `EditModeManager.init` (`:222`), which says *Call once*, so a second view replaces the grace entry, the
  insertion-point mode and the paste placement of the first. That class is still one for the process, because `ActionReflector`
  reaches it with no view. Decide who owns it.
- **→ Pass 25v.** `ScoreInputHandler` tells the preview about Alt: its key events call `altDidChange`, and `focusLost`
  (`ui/component/ScoreInputHandler.java:105`) calls `forgetAlt`, because the release of the key then goes to another
  component. `forgetAlt` places nothing, because the app can be on its way to the background.
- **→ Pass 25v, Pass 25z.** There are two lookups of a pointer at rest, `ui/component/score/PointerLookup`.
  `BLOCKED_BY_APP_WINDOWS` (`:56`) is for the moment after a window of the app closes and for the return to the app. There
  `getMousePosition()` can answer null, because macOS can still name the closed window as the one under the pointer.
  `BLOCKED_BY_ANY_WINDOW` (`:44`) is for every other path, by a decision of the user (*Settled promises*). Do not replace the
  first with `getMousePosition()`. `ActivationGate` (`ui/component/ActivationGate.java:112`, `:140`) gives
  `MouseInputDidBecomeAvailableNotification` its cause, so that the first raise at launch keeps the second lookup.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 8.** `e2e/GraceEntryTest.testPlayAndTheModeButtonAreDisabledUntilGraceEntryEnds` is new and has not run.
- **→ Step 8.** `e2e/MouseSelectionTest.testDeleteIsDisabledWhenADragIsTakenBackOffEveryNote` is new and has not run.
- **→ Step 8.** Page Up and Page Down left the key codes of `ScoreInputHandler`, so that the scroll pane takes them.
  Only the sources of FlatLaf show that they reach it, and no e2e test presses them.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
