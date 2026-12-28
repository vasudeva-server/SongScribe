# Design Pass — the preview element of `ui/component/score`

Run by `/design-pass 25r` — register row `25r`, *Preview element*.

**Status:** 🔄 in progress

**Target.** Production, all in `src/main/java/songscribe/ui/component/score/`: `PreviewElementManager.java`,
`PreviewElementInserter.java`, `AcceptedInsertion.java`, `PreviewFollower.java`, `PreviewEffect.java`,
`PreviewCursorHider.java`, `RecordedInkOverlay.java`, `PreviewElementOverlay.java`, `GraceGlissandoPreviewOverlay.java`.

Tests: the one unit test class of the target is
`src/test/java/songscribe/ui/component/score/PreviewEffectTest.java`. The e2e tests are in `src/test/java/songscribe/e2e/`:
`PreviewTest.java`, `LineOverlayTest.java`, `StaffHeaderPointerTest.java`, and the methods of `BarlineClickTest.java`,
`GraceEntryTest.java` and `ScoreMarkSelectionTest.java` that *Findings claimed* names. Their drivers are
`ScoreDriver.java`, `HitRegionDriver.java` and `PixelCapture.java`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | `findings-2.md` covers step 2 alone: its items change types, so step 3 has its own document. |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ✅ | n/a | — | |
| 5 Tests and test-only surface | ✅ | n/a | — | |
| 6 Coverage and mutation | ✅ | n/a | — | |
| 7 Review | ✅ | n/a | — | *Changed:* one question, `isPreviewAllowed`, decides whether a preview may show, and `placeAt` alone decides whether the ghost shows; the effect rule knows the grace note, and its press asks that rule; the names, contracts and lifecycle rules of the preview classes; the e2e checks for "shows" now check the ghost. *User:* the preview hides where nothing can be inserted, so a grace note is entered only from a gap; a clicked breath mark removes a glissando (both in *Settled promises*). *The main session* applied the first to every element, not to notes alone. *The advisor declined:* a full overlay update made by hand in two places (it is always necessary); static methods on `ScoreDriver` (the window is one for the process); a test that reads the expected shift from `GraceEntry` (a public contract value). No fix is a workaround, and nothing is open. The review ran no test. |
| 8a Suite gate | ✅ | n/a | — | |
| 8b Visual gate | ✅ | n/a | — | For the harvest: the e2e tests that this gate added or changed are in `PreviewTest`, `DialogDriver` and the fixture `REST_AND_QUARTER_NOTES`. The preview after a window of the app closes uses `PointerLookup.BLOCKED_BY_APP_WINDOWS`, and `OptionDialogs` posts `PromptDidCloseNotification`. |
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
each turned out to be. Deleted from that file when claimed. An item that names another pass too
stays in that file for that pass, without the tag of this one.

### Ownership and the message bus

- The overlays, held by `PreviewOverlayRegistry`, and the preview state, held by `PreviewElementManager`, are
  process-global. Move the ownership of the overlays onto `ScoreView`, so that a discarded view takes its overlays with
  it.
- `PreviewElementManager` subscribes in its constructor, and `SongScribe.buildMainWindow` (`SongScribe.java:246`)
  constructs the one instance and drops it, since the bus holds it strongly. A headless conversion never calls
  `buildMainWindow`, so it subscribes no preview handler. The instance exists only to be subscribed: all of its state
  about the preview — `previewElement`, `previewElementIsVisible`, `hover`, `currentMouseLine`, `currentMouseXSs` — is
  `private static`, and 41 static methods, which 12 other files call, read and write it. That is the state of a
  singleton with no singleton to own it. Make it instance state of one owned instance, per
  `guides/conventions/singletons.md`, or move it to the owner the overlay finding above names, so a discarded view takes
  its hover state with it.
- (also 25v) `PreviewElementManager` follows a zoom because its constructor observes `ScoreView.zoomPercent()`
  (`ui/component/score/PreviewElementManager.java:109-110`). Keep that observation out of `ScoreView`: a `ScoreView` with
  no main window, as a headless conversion makes it, must subscribe no preview handler. Design pass 26b put it there on
  purpose.
- (also 24j, 25z, 26f11) Each of these rows owns a static sender on the message bus (see the **→ Pass 28e** entry of
  `carry-forward.md` on the bus as an object): `Actions` (24j), `PreviewElementManager` (25r), `MainFrame`'s
  `InstanceHolder` (25z), `PlaybackController` (26f11). Decide whether the class is an object; if so, hand it its
  collaborators through its constructor, the `MessageCenter` among them.
- (also 25v to 25z) The bus holds a process listener strongly, and a subscription made with
  `MessageSubscription.addProcessListener` cannot be ended (`message/MessageSubscription.java:53-64`). A pass that judges
  one of its callers decides only whether the listener has an owner, not whether it stays reachable. The caller of this
  pass: `ui/component/score/PreviewElementManager.java:104`.
- `PreviewElementManager.songDidChange` (`ui/component/score/PreviewElementManager.java:170-171`) runs at
  `HandlerPriority.BELOW_LOW` through `AFTER_LAYOUT_INVALIDATION_PRIORITY` (`:96`), and its Javadoc (`:92-95`) needs only
  "after `ScoreViewController`'s handler", which runs at `ABOVE_HIGH` (`ui/component/ScoreViewController.java:118`,
  `:243`). Pass 14a checked `reanchorPreviewElement` and the handler that is now `LastInsertion.songDidChange`: nothing
  the reanchor read was written by a `LOW` handler there. Pass 22 did not repeat the check, and the reanchor now also
  reads `GraceEntry.hostPreviewOn`. These `SongDidChangeNotification` handlers were not traced:
  `ui/component/TupletPopupButton.java:69` (`LOW`), `ui/action/SelectionMirroredUIAction.java:49` (`LOW`) and
  `ActionReflector.songDidChange` (`ui/action/ActionReflector.java:142`, `LOW`). At one level their order is undefined.
  `BELOW_LOW` has no other production use, so a move to `LOW` deletes the level.

### Rules that bind the design

- (also 25v) The name of an undo step is an `OpName` (`dom/OpName.java`), made only from a `Strings` key. A key is turned
  into an `OpName` where the edit is named. `Song.edit(@Nullable OpName, Runnable)` takes nothing else, so a pass that
  moves one of these keeps the type. The producer of this row: `PreviewElementInserter.java:191`.
- (also 25v) A decision of pass 13 binds the score components. The previews write their detached copies through
  `ElementWrite.writeDetached` (`ui/component/score/PreviewElementInserter.java:278-279`,
  `ui/component/score/PreviewElementManager.java:788`, `ui/action/NoteEntrySelection.java:59`, `:61`).
- A drag of notes does not take down or restore the preview. A drag opens only in select mode, where no preview shows,
  and the mode cannot change while it is open. Do not add a call from `NoteDragHandler` to `PreviewElementManager`.
- `layout/LayoutElementMemo` is the one holder of a measured place, for one layout and one element.
  `PreviewElementOverlay` and `InsertionMarkerOverlay` each hold one of `layout/PreviewPlacement`, and
  `ui/edit/GraceEntry` holds one of `layout/InsertionPlacement`. Add no other cache of a place, in `LayoutHitTester` or in
  `LayoutResult`. A change of the preview element in place must reach the overlays as a change that calls
  `RecordedInkOverlay.markInkStale()`, never as a move alone, or the held place is stale. An override of `markInkStale()`
  calls super. `PreviewElementOverlay` places its element in the layout that its preview holds, not in the current layout
  of the line. `InsertionMarkerOverlay` never invalidates, because nothing changes its crotchet.
- `layout/PreviewSlot` names where a preview is: `OnElement` or `Beside`. `LayoutHitTester.previewSlotAt` answers it one
  time for each mouse event, and `PreviewElementManager` stores it in the hover, so the click changes the element that the
  preview is drawn on. Do not search for the element again at a click or in an overlay. The slot belongs to the layout of
  the last mouse event. `PreviewElementManager.reanchorPreviewElement` must therefore drop the hover before its
  `validate()`, which places the overlays on the new layout. The press on a grace note asks for no room check of its own:
  the check in `PreviewElementInserter` is the only one.
- (also 25s) `LineComponent.mouseMoved` and `PreviewElementManager.placeUnderPointer` both decide whether the line under
  the pointer shows a preview. A new condition in one must be in the other.
- (also 25s) Measure the ink of text with `TextMeasurement.inkBounds`, never with `getVisualBounds` of a glyph vector,
  which rounds to 1/64 of a unit. `RecordingGraphics2D.drawGlyphVector` records the rounded outline. That is correct only
  while a preview records no text but Bravura glyphs.
- (also 25s) `TextMeasurement.inkBounds` answers a `font/InkBounds` (`InkBounds.java:29`), the extent of the ink of one
  line of text, and not a rectangle. `InkBounds.toRectangle()` is for a reader that joins the ink with other geometry.
  `BeatUnitCellRenderer` and `KeyCellRenderer` read it.
- (also 25s) `TextMeasurement.glyphVector` (`font/TextMeasurement.java:99`) applies the kerning of the font, as
  `drawString` does. A font whose glyphs must keep their own spacing turns kerning off, as
  `EndingBracketGeometry.ENDING_FONT` (`layout/EndingBracketGeometry.java:66`) does.
- (also 25s, 26f11) The color of a mark comes from one set of facts. `LineHighlights.decorationFacts` collects them, a
  caller can add its own, and `LineHighlights.colorFor` applies the order of `ColorPriority`: playing, selected, insertion
  preview, lint. Return no color on the first fact. By a decision of the user (*Settled promises*, *Attachments and
  playback*), the playing color wins over the selection color for each mark that lights up with a note.
- (also 25v) `PreviewElementManager` owns the whole preview: the element, its place, whether it shows, and the report to
  the status bar (`PositionedPreviewDidChangeNotification`). Put none of it back into `EditModeManager` or `ScoreView`.
  Three rules bind the class. `setPreviewElement` (`ui/component/score/PreviewElementManager.java:161`) discards the
  measured place of a grace note's host before it places the preview. Each path that changes the preview tells the
  overlays exactly once. `renewPreviewElement` (`:182`) stays apart and places nothing, because after an insertion the
  layout does not hold the placed element yet. A visible preview is not always placed, so derive no place from the
  visibility.
- (also 25s) `GraceEntry.hostPreviewOn(LineComponent)` (`ui/edit/GraceEntry.java:280`) is the one question about the
  preview of a host. It answers null for a line that does not hold the grace note. Do not split it into questions for the
  index, the place and the line.
- (also 25v) What the next click enters has one owner, `EntryState` (`ui/edit/EntryState.java`), which
  `EditModeManager.getEntryState()` answers. It holds an immutable `EntryChoices`: the element type, rest mode, the dots,
  the accidental and the articulations. An action that chooses a part of it implements `UIAction.EntryChooser`
  (`ui/action/UIAction.java:181`) and calls `choose()`, which posts `EntryStateDidChangeNotification`
  (`ui/edit/EntryState.java:62`). `ScoreViewController` (`:149`) rebuilds the preview element from it, and
  `ActionReflector` (`:80`) the check marks. A check mark only shows the entry state or the selected run: never read one
  to find what the next click enters. A new decoration of a new note goes into `EntryChoices`, and
  `NoteEntrySelectionTest` takes its cases from the enums.
- (also 25s) `LayoutEngine.displaced(LayoutResult, ColumnDisplacement)` takes no entering lyric mark, because the
  `HorizontalPlacement` of the committed layout holds the mark that the line was laid out with. Its one caller is
  `LineComponent.drawnLayoutResult` (`ui/component/score/LineComponent.java:869`). Do not pass the mark beside a committed
  layout: the two could differ. `LineComponent.setEnteringLyricMark` still drops the committed layout when the mark
  changes, because a new layout needs the new mark.
- `PreviewElementManager.mouseInputDidBecomeAvailable` (`ui/component/score/PreviewElementManager.java:262`) places the
  preview under a pointer at rest. The message also comes 0.3 seconds after the first raise at launch, and
  `settled-promises.md` keeps the preview at launch as it is: do not place the preview in `LineComponent.entered` or in
  `MainFrame.showWindow`, because each can change the launch.
- (also 25v) Pass 25k settled the overlays above the score. `ScoreView` is their only host: the interface `OverlayHost`
  and the move of an overlay to another host are deleted, because nothing used them, and `specs/184-pagination.md` says
  what the pages must write. The constructor of `LineOverlayComponent` (`ui/component/score/LineOverlayComponent.java`)
  adds the overlay to its score view as its last statement, so a creator adds nothing, and an overlay is a child of one
  view for its whole life. The base class keeps the last placement as one value, `Shown`, which is null while the overlay
  is hidden, and tells a subclass of a change between hidden and shown through `visibilityDidChange()`. Do not override
  `setVisible`: the constructor calls it before the fields of the subclass exist. `ScoreView.addOverlay` always puts the
  component that is added last on top.
- (also 25v) `retarget()` is on `RecordedInkOverlay` alone, with no default on `LineOverlayComponent`, because only those
  overlays take their line from the preview. `ScoreView.retargetOverlays` calls it after the line components are made
  again. `PreviewElementOverlay` alone holds the hidden cursor and sets the cursor of the score view: put no cursor code
  into the base class. `HIDDEN_CURSOR` stays `@Nullable`, because a headless toolkit makes no cursor.
- (also 25s) `MiddleLine` (`ui/renderer/MiddleLine.java`) is the one conversion between a Y of the layout or a staff
  position and a Y of the line component, in both directions. `LineComponent.getMiddleLine()` answers it, and
  `LineInvariants` holds one. Add no staff position to the Y of the middle line by hand.
- (also 25v) `ScoreViewController.setMode` (`ui/component/ScoreViewController.java:390`) is the one change of mode. It
  writes the mode, clears the selection and rebuilds the preview element in edit mode, and then posts
  `ModeDidChangeNotification`, so that every handler reads the new mode. `ScoreView.setMode`
  (`ui/component/ScoreView.java:702`) records the mode alone, and the controller is its only caller. Do not make the
  notification a request again.
- In `PreviewElementInserter.handleClick` (`ui/component/score/PreviewElementInserter.java`), a click on the final bar of
  the song has a branch of its own. It builds one new bar, judges its room, and lands that same bar with
  `Line.setElement`. Do not send it down the general replacement: `ElementSubstitution` refuses the place of the final
  bar, and `EditModeManager.elementWasPlaced` would arm `LastInsertion` with it. The branch relies on `resolveClick`,
  which rejects an element that cannot replace the final bar.

### Tests

Each test named here is untriaged, unless the item says otherwise.

- `BarlineClickTest`: `testAnOpeningRepeatClickedOnTheNoteAfterAClosingRepeatLeavesOneSignAndOneUndoRestoresTheNote` and
  `testTheFallKeyAfterAJoinInASpaceLeavesTheNextNoteAsItWas`. Their subject is the click of `PreviewElementInserter`.
- `BarlineClickTest.testAClickReplacesTheBarlineBeforeACautionaryWithADoubleOneAndBack`. Its subject is the click that
  replaces the barline of a cautionary.
- `BarlineClickTest`, added by pass 24b: `testARightRepeatClickedOnTheFinalBarlineReplacesItAndOneUndoRestoresIt`,
  `testTheSelectedFinalBarlineBecomesARightRepeatAndBackAndTwoUndosRestoreIt`,
  `testARightRepeatClickedOnTheFinalBarlineOfAFullLineShowsAnAlertAndChangesNothing` and
  `testABarlineAppliedToANoteAndABarlineNamesItsUndoStepAsAChangeOfBarline`.
- `PreviewTest.testThePreviewFollowsThePointerWithItsDotAndSignAndTheStatusBarNamesEachPitchOnce`. Its subject is the
  hover preview.
- `LineOverlayTest` was added by pass 19b. It checks that the component of an overlay covers every pixel that the overlay
  paints, which is the contract of `LineOverlayComponent.PlacedInk.boundsSs`, for the preview element and the preview
  glissando. The pass also changed `PixelCapture` (it paints a component into an image with a margin) and `ScoreDriver`:
  `awaitHostCanBePlaced` waits until a grace note can take its host.
  `LineOverlayTest.testTheGlissandoRunsFromTheGraceNoteToTheHost` failed one time before that wait existed (seed
  -1016183275521521532): no glissando overlay showed. The cause is not confirmed. One state fits it: the release of the
  mouse button had not reached the application, and no glissando shows while the button is down.
  `ScoreDriver.isGraceEntryInProgress` is true also while the button is down. If the method fails again at the overlay,
  its message says whether a host can be placed, whether the preview is visible, and where it is.
- (also 25s) `StaffHeaderPointerTest` was added by pass 18h. Its subject is the preview, a pending paste and a drag over
  the staff header.
- `PreviewTest.testThePreviewStandsUnderThePointerAfterADialogCloses`, of pass 23a. It failed once in pass 23a and then
  passed twice, with no change to the app. In the failed run the dialog closed and no line showed a preview. The cause is
  not known: a movement of the real mouse, or `PreviewElementManager.dialogVisibilityDidChange`, which reads
  `scoreView.getMousePosition()` immediately after the window is disposed. That method answers null when the system still
  places the closed window under the pointer, and the preview is then taken down until the mouse moves. When the test
  fails again, log the pointer in that handler and each enter and exit of a line, before any change.
- Pass 18o added two e2e tests of an edit on a line with no room:
  `PreviewTest.testAClickOnALineWithNoRoomShowsAnAlertAndEntersNothing` and
  `GraceEntryTest.testAPressOnALineWithNoRoomForTheGraceNoteShowsAnAlertAndEntersNothing`. Each opens the fixture
  `overfull-line.musicxml`, which shows a modal warning when it opens, so a test on it calls
  `DialogDriver.dismissOverflowWarning` first.
- `GraceEntryTest.testAnEndingFollowsItsNotesWhileTheHostIsPreviewed` was added by pass 19c, which also changed
  `ScoreDriver` and `HitRegionDriver`. Pass 22 triaged `GraceEntryTest`; the changes to the two drivers are untriaged. The
  preview under the pointer, for which the line is drawn displaced, is the subject of 25r.
- `LineOverlayTest.testThePreviewArticulationsStandWhereTheInsertedNoteDrawsThem`, added by pass 19e.
- Pass 19d added the hairpin case to
  `ScoreMarkSelectionTest.testAClickOnAMarkThatSpansNotesSelectsItAndDrawsItSelected`, which now also checks the color of
  the selection, and `HitRegionDriver.hairpinTarget`.
- (also 25s) Pass 18m added `PreviewTest.testAClickOnANoteThatAnOffsetMovedAnotherNotePastReplacesThatNote`, and to
  `ScoreMarkSelectionTest` the two tests of a click between a mark and what it clears. The fixtures `moved-marks.musicxml`
  and `articulation-below-note.musicxml` serve `scripts/compare-rendering.sh` too.
- `PreviewTest`, added by pass 22: `testAChoiceMadeByKeyShowsInThePreviewUnderThePointer` and
  `testTheStatusBarNamesNoPitchOnceThePointerEntersTheHeader`.
- `PreviewTest.testAPointerAtRestOverThePreviewIsHiddenUntilItMoves`, added by pass 26f2 and changed by pass 25k.
- `PreviewTest.testAPreviewThatGoesAwayUnderAPointerAtRestShowsThePointer`, added by pass 25k.
- `LineOverlayTest.testThePreviewOfAnEighthNoteCarriesItsFlag`, added by pass 18q. The fixture
  `beams-stems-and-slides.musicxml` serves `scripts/compare-rendering.sh` too.
- `PreviewTest`, added by pass 25g: `testThePreviewStandsUnderThePointerAfterTheApplicationComesBackWithoutAClick`,
  `testThePreviewStandsUnderThePointerAfterAKeyClosesTheAboutWindow` and
  `testThePreviewStandsUnderThePointerAfterAClickOnTheMainWindowClosesTheAboutWindow`.
- Pass 24a added these for the entry state and the preview:
  `PreviewTest.testANewDocumentPutsTheToolbarAndThePreviewBackToTheirStartState`,
  `PreviewTest.testADurationARestAndABarlineChosenInTurnShowInTheToolbarAndThePreview`,
  `GraceEntryTest.testAGraceNoteDraggedOntoAnAccentedNoteShowsItsAccentInTheToolbarAndThePreview` and
  `GraceEntryTest.testAGraceNoteDraggedOntoANoteWithAFermataLeavesTheFermataItemUnchecked`.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Pass 25v.** `EditModeManager.init` says *Call once*, and each `ScoreView` calls it
  (`ui/component/ScoreView.java:217`), so a second view replaces the grace entry, the insertion-point mode and the
  paste placement of the first. It is one for the process because the actions of `ui/action` reach it with no view
  (`ui/action/ActionReflector.java:129`, `:158`). Whether an action is an object that is given its collaborators is the
  open question of row 24j, so the owner of the edit mode waits for it.
- **→ Pass 25v.** Replaces the `carry-forward.md` entry on the zoom observation of `PreviewElementManager`:
  `PreviewFollower` observes `ScoreView.zoomPercent()` and is the process listener of the preview. Where another entry
  of that file names `PreviewElementManager` as a process listener, read `PreviewFollower`. The manager still posts on
  the bus through the static `MessageCenter.post`.

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
