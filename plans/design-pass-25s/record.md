# Design Pass — the line component of `ui/component/score`

Run by `/design-pass 25s` — register row `25s`, *Line component*.

**Status:** 🔄 in progress

**Target.** Production, all in `src/main/java/songscribe/ui/component/score/`: `LineComponent.java`,
`LineRenderer.java`, `LineSelectionHandler.java`, `LinePointer.java`, `LintMarkHit.java`, `Press.java`.

Tests: no unit test covers a type of the target. The e2e tests are in `src/test/java/songscribe/e2e/`:
`MouseSelectionTest.java`, `ScoreMarkSelectionTest.java`, `StaffHeaderPointerTest.java`, and the methods of
`SongSettingsDialogTest.java`, `AttachmentDialogTest.java` and `OpenFileTest.java` that *Findings claimed* names. Their
drivers are `HitRegionDriver.java` and `ScoreDriver.java`. `GraceEntryTest.java` and `MessagesPanelTest.java` also read
`LineComponent`.

| Step | Status | Gate | Plan | Notes |
|---|---|---|---|---|
| 1 Map | ✅ | ✅ | — | |
| 2 Class design | ✅ | ✅ | — | |
| 3 Unrepresentable states and placement | ✅ | ✅ | — | |
| 4 Contracts | ⏳ | n/a | — | |
| 5 Tests and test-only surface | ⏳ | n/a | — | |
| 6 Coverage and mutation | ⏳ | n/a | — | mutation is opportunistic |
| 7 Review | ⏳ | n/a | — | |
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
each turned out to be. Deleted from that file when claimed. An item that names another pass too
stays in that file for that pass, without the tag of this one.

### Untriaged e2e tests

- `e2e/SongSettingsDialogTest.testADoubleClickOnTheBlockOpensTheAttributionTab` is untriaged: its subject is the
  double-click on the attribution block, which opens Song Settings.
- `MouseSelectionTest.testAClickOnANoteOfASelectedRangeSelectsOnlyThatNote`, an e2e test of pass 23h, is untriaged.
- Pass 25k added the e2e class `MouseSelectionTest`, which is untriaged, with
  `testAShiftPressedAfterTheMouseButtonDoesNotExtendTheSelection`, whose subject is the promise on
  `LineSelectionHandler.handlePress`.
- `e2e/StaffHeaderPointerTest` was added by pass 18h and is untriaged: its subject is a pending paste and a drag over
  the staff header.
- `e2e/ScoreMarkSelectionTest`, the driver `e2e/HitRegionDriver`, and `testABelowStaffAnnotationMovesTheNextLineDown`
  and `testTwoLinesTypedWithBelowStaffSelectedAreKeptAsTwoLines` of `e2e/AttachmentDialogTest` are untriaged: their
  subject is the press on a mark of the score.
- Pass 18m added to `e2e/ScoreMarkSelectionTest` the two tests of a click between a mark and what it clears. Both are
  untriaged. The fixtures `moved-marks.musicxml` and `articulation-below-note.musicxml` serve
  `scripts/compare-rendering.sh` too.
- Pass 18q added `e2e/ScoreMarkSelectionTest.testAClickOnAGlissandoSelectsItAndDrawsItSelected`. It is untriaged. The
  fixture `beams-stems-and-slides.musicxml` serves `scripts/compare-rendering.sh` too.
- Pass 25g added `OpenFileTest.testTheWarningThatALineDoesNotFitShowsOneTimeForASong`, which is untriaged.

### The press, the click and the drag

- (also 25v) Pass 23h gave the drag of notes one owner. `ScoreView` holds the only `NoteDragHandler` (its field
  `noteDragHandler`), and `NoteDragHandler.end` (`ui/component/score/NoteDragHandler.java`) is the one end of a drag.
  The release calls it, and so does `ScoreView.finishPendingEntry`. A listener that exists only during a drag calls it
  when Swing did not deliver the release (`NoteDragHandler.endIfReleaseWasLost`); no test covers that case, because no
  gesture reaches it. While a drag is open, a command does nothing. Two places keep that rule, and both ask
  `ScoreView.isDraggingNotes`: `ScoreView.processKeyEvent` for each key, and `UIAction.actionPerformed`
  (`ui/action/UIAction.java:491`) for each action. Do not add the drag to the enabled state of an action, because each
  press on a note would then make the toolbar flicker. A quit is the exception, because the app cannot tell Cmd+Q from
  a logout: it ends the drag, records the move and asks whether to save. *Settled promises* (*Dragging notes*) holds
  this decision.
- The end of a pitch move can delete an element of the line, because a grace note at the pitch of its host is deleted.
  So a holder that lives across the end of a drag keeps the note and not its index. `Press.NoteDrag` holds the note,
  and `LineComponent.editLyricOnDoubleClickedElement` tests `line.contains(note)` before it asks for the index. Keep
  that test. `NoteDragHandler.handleDrag` answers whether a drag took the event, so `LineComponent` does not ask
  `isDragActive()` before it.
- (also 25v) Two decisions of pass 20a bind the callers of `SelectionCoordinator`.
  - A caller of a selecting operation announces the change with `ScoreView.selectionChanged()`. Only `revalidate`
    announces for itself. The operations do not announce, because a drag assigns at each mouse move and announces once
    at the release, and because `ScoreViewController.editSelection` (`ui/component/ScoreViewController.java:479`)
    clears the selection in a `whenAccepted` follow-up, which runs before the handlers of `SongDidChangeNotification`
    invalidate the layouts. It announces with `score.clearSelection()` after the edit (`:488`). No handler that fails
    on an earlier announcement was looked for.
  - What a mouse press leaves for the click is one sealed value, `Press`, and the rubber band is one sealed value,
    `bandState`. `LineComponent` starts each press with `beginPress` and ends the band at every release.
- The press decides who gets the click. `Press` (`ui/component/score/Press.java`) is `GraceNote`, `Host`,
  `Placement` or `Ordinary`. `LineComponent` holds its last press, and `LineComponent.clicked` gives the click to the
  owner of that press only. When the interaction of the owner is over, the click does nothing. Both
  `LineComponent.handlePress` and `clicked` ask whether the score plays before the event reaches an entry or a
  placement. Add no flag for this to `GraceEntry` or `InsertionPointMode`.
- `LineComponent.handlePress` calls `mouseMoved` first, because after a window
  closes over a pointer at rest, no move arrives before the press, so the preview, or the target of a pending placement,
  can be missing or at an old place.
- Only `SweepRange.band` makes the band of a drag (`layout/SweepRange.Band`). The band gives its two ends and the
  elements that it touches, so `ui` clamps and orders nothing. `LineRenderer` and `LineComponent` read it.
- (also 25v) `ScoreView` owns which lyric editor is open, by a decision of pass 25p. Every way to open the editor goes
  through `ScoreView.openLyricEditor`, which does nothing while one is open. Only `addLyricEditor` and
  `removeLyricEditor` of `ScoreView` write its field and its overlay child, and always together. Put no test for an open
  editor back into the double-click paths of `LineComponent`. A press on the score or in the Messages panel while the
  lyric does not fit closes the editor at the press and shows the alert at the release, so that the component under the
  pointer gets the whole click. A press anywhere else does not end the edit: only a loss of focus does.
- `SongSettingsOpenAction.openAt` (`ui/action/SongSettingsOpenAction.java`) is the only way in for a double-click on a
  part of the header. It asks the enabled state of the command, opens nothing when that is off, and answers whether it
  opened the dialog. So `ScoreComponent.clicked` and `TitleComponent.openEditor` state no condition, and
  `LineComponent.editDoubleClickedSongMark` answers what `openAt` answers. Add no condition beside a mouse handler.
  `LineComponent.clicked` keeps its playback check, for the editors, the other dialogs and the insertion. The factory of
  the action (24f) reads the song and the active script and gives them to `SongSettingsController`, which holds no
  `MainFrame`.
- `LineComponent.editDoubleClickedAttachment` calls `AttachmentDialogController.edit`, which answers `false` for a
  fermata and a dynamic, because they have no dialog. A mark dialog is opened on a `StaffElement` alone, which must be
  on a line. There is no type for the pair of a line and its element, because the element answers its line.

### The pointer, the preview and the lint hover

- `PreviewElementManager.placeAt` alone decides whether the line under the pointer shows a preview, for a mouse move and
  for a refresh. A new condition goes into `isPreviewAllowed` or `LineComponent.refusesPreviewAt`.
- `LineComponent.refusesPreviewAt` reads the target that the last lookup of the pointer stored, through
  `LinePointer.targetAt`. It must not call `LinePointer.lookUp`, which can post
  `LintMarkWasHoveredNotification`. `mouseMoved` and `mouseDragged` report each position through
  `PreviewElementManager.pointerDidMove` before any early return, because `PreviewCursorHider` reads a return to the
  last reported position as no move.
- (also 25v, 25z) There are two lookups of a pointer at rest, `ui/component/score/PointerLookup`.
  `BLOCKED_BY_APP_WINDOWS` (`:56`) is for the moment after a window of the app closes and for the return to the app.
  There `getMousePosition()` can answer null, because macOS can still name the closed window as the one under the
  pointer. `BLOCKED_BY_ANY_WINDOW` (`:44`) is for every other path, by a decision of the user (*Settled promises*). Do
  not replace the first with `getMousePosition()`. `ActivationGate` (`ui/component/ActivationGate.java:112`, `:140`)
  gives `MouseInputDidBecomeAvailableNotification` its cause, so that the first raise at launch keeps the second lookup.
- What the preview element does at a slot has one rule, `PreviewEffect.of` (`ui/component/score/PreviewEffect.java`),
  for the ghost, the replacement highlight and the click. A grace note is entered only from a gap, and `GraceEntry` asks
  the manager and has no test of its own. Add no second rule at a press.
- `GraceEntry.hostPreviewOn(LineComponent)` (`ui/edit/GraceEntry.java:252`) is the one question about the preview of a
  host. It answers null for a line that does not hold the grace note. Do not split it into questions for the index, the
  place and the line.
- `LintMarkGeometry.boundsSs` (`layout`) is the one rule for the rectangle of a lint mark, and the e2e driver of the
  Messages panel calls it. `LintMarkHit` stays package-private.
- (also 25v) `LintMarkWasHoveredNotification`, which `LinePointer.lookUp` posts, stays an event on the bus.
  Pass 25n refused a direct call from `LineComponent` to `LintCalloutController`: `ScoreView` makes that controller in
  its constructor and does not hold it, and the hover is no request to one receiver. The hover tooltip and the callout
  (the tooltip that a selected lint row shows) get no common type, because Swing's `ToolTipManager` owns the popup of
  the first and `LintCallout` that of the second. Both take their place and text from `LineComponent.placeLintToolTip`
  (`ui/component/score/LineComponent.java`). Add no second path to either.

### Hit targets and the layout of the line

- (also 25v) `hit/HitTarget` is the one name of a thing on a staff line, for a click and for the selection.
  `Selection.Target` stores its `Selectable` part and the line, and `Selectable.isLiveOn` stays on the target. A
  selected line is the shape `Selection.WholeLine`, and `HitTarget.StaffLine` is not `Selectable`. Do not add a second
  hierarchy in `ui/selection`: each kind would repeat the components of a `HitTarget` kind, with a conversion at each
  boundary. The five span kinds (`Hairpin`, `Ending`, `Beam`, `Trill`, `Tuplet`) and the four kinds that name a place on
  an element (`Lyric`, `Slide`, `Articulation`, `Attachment`) have no common supertype below `Selectable`, so that a new
  kind does not compile until each consumer decides what to do with it. What a press, a double-click or Delete does
  stays a switch at the consumer, because `hit` imports no UI type. A slide target is made only by
  `HitTarget.ofSlide(note)`: the constructor of `Slide` is private, and the glissando of a grace note is a
  `GraceGlissando`, which is not `Selectable` and holds no note. `HitRegistry.hitTest(Point2D.Double)` is the one point
  query; the pair of a shape and a target is private to the registry, so no caller holds a region. A "?" is the kind
  `MissingLyric`, not `Selectable`. `Slide.requireSlide` and `Attachment.requireAttachment` hold the one throw for a
  target whose occupant is gone; a consumer writes none.
- `LineComponent` holds its layout and the hit registry of that layout as one value, `CommittedLayout`, so neither can be
  of an older layout than the other. A null one means that the line must be laid out, and `requireCommittedLayout` is
  the one read that makes it. Add no flag for a layout that is out of date.
- `LayoutEngine.displaced(LayoutResult, ColumnDisplacement)` takes no entering lyric mark, because the
  `HorizontalPlacement` of the committed layout holds the mark that the line was laid out with. Its one caller is
  `LineComponent.drawnLayoutResult` (`ui/component/score/LineComponent.java:766`). Do not pass the mark beside a
  committed layout: the two could differ. `LineComponent.setEnteringLyricMark` still drops the committed layout when the
  mark changes, because a new layout needs the new mark.
- `MiddleLine` (`ui/renderer/MiddleLine.java`) is the one conversion between a Y of the layout or a staff position and a
  Y of the line component, in both directions. `LineComponent.getMiddleLine()` answers it, and `LineInvariants` holds
  one. Add no staff position to the Y of the middle line by hand.

### Playback

- `LineHighlights.Playing(line, noteIndex)` (`ui/renderer/LineHighlights.java:56`) is kept across paints, so the index
  can be stale: keep the `hasIndex` tests (`:66`, `:179`). `Playing.linesReached` (`:102`) is the one statement of the
  lines to repaint in playback (`ScoreView.setPlayingNote`), and must grow with the color rule.
  `LineComponent.drawnLayoutResult`, which can be displaced, is for painting alone (`LineRenderer.java:111`); hit tests,
  insertion measuring, overlays and `LyricEditor` read the committed layout (`requireLayoutResult`,
  `requireHitRegistry`).
- (also 25v) Each `ScoreView` builds the `PlaybackController` of its own score (`ui/component/ScoreView.java:179`) and
  gives it out with `playback()` (`:237`). The parts of the view ask `score.playback().isPlaying()`:
  `ScoreViewController` (`:176`, 25v), `PreviewElementManager` (`:434`), `LineComponent` (`:377`, `:578`) and
  `LineSelectionHandler` (`:298`). Put no static back. The constructor of the controller only stores the view, because
  the view is still in its own constructor: call nothing on the view there. Only while a song plays does the controller
  observe the preferences, so a dropped view stays reachable from no preference.
- (also 25v) `ScoreView.setPlayingNote` (`ui/component/ScoreView.java:593`) alone shows which note plays, and null
  clears the highlight. It does not start or stop a playback. It gives each line panel its value, with no lookup of a
  line component by line, and it asks `LineHighlights.Playing.linesReached()` one time for each note. Keep no second
  record of the lit lines.

### Rendering

- Every renderer that `LineRenderer` calls is now a class of static methods. `AttachmentRenderer.render` and
  `LyricTextRenderer.render` take no element: the frame names it, and `ElementFrame.InLine.element(invariants)` answers
  it, so an element and an index cannot disagree. `ArticulationRenderer.render` keeps its note, because its frame can be
  a `Preview`, which has no index: do not give the three calls in `LineRenderer.renderAttachmentsOf` one form.
- The color of a mark comes from one set of facts. `LineHighlights.decorationFacts` collects them, a caller can add its
  own, and `LineHighlights.colorFor` applies the order of `ColorPriority`: playing, selected, insertion preview, lint.
  Return no color on the first fact. By a decision of the user (*Settled promises*, *Attachments and playback*), the
  playing color wins over the selection color for each mark that lights up with a note.
- A renderer asks a frame only whether a beam joins the note, with `ElementFrame.beaming`, and reads where a stem is
  drawn from `LayoutResult.StemLayout`: its tip, and `drawnInsetSs`, how far short of the tip it stops. Look up no
  `BeamLayout` to draw a stem.
- Measure the ink of text with `TextMeasurement.inkBounds`, never with `getVisualBounds` of a glyph vector, which rounds
  to 1/64 of a unit. `RecordingGraphics2D.drawGlyphVector` records the rounded outline. That is correct only while a
  preview records no text but Bravura glyphs.
- `TextMeasurement.inkBounds` answers a `font/InkBounds` (`InkBounds.java:29`), the extent of the ink of one line of
  text, and not a rectangle. `InkBounds.toRectangle()` is for a reader that joins the ink with other geometry.
  `BeatUnitCellRenderer` and `KeyCellRenderer` read it.
- `TextMeasurement.glyphVector` (`font/TextMeasurement.java:99`) applies the kerning of the font, as `drawString` does. A
  font whose glyphs must keep their own spacing turns kerning off, as `EndingBracketGeometry.ENDING_FONT`
  (`layout/EndingBracketGeometry.java:66`) does.

## Findings raised

Anything surfaced that was not this target's to fix, and anything a step turned
up that belongs to a later step's axis — the latter is picked up by that step's
findings document rather than argued where it was found. Harvested at step 9 to
`plans/design-pass-register/carry-forward.md`, before this file is deleted.

- **→ Step 3.** The conversion between a point of the line component in view pixels and a point of the layout has no
  one owner. `LineSelectionHandler` holds it (`toSs`, `layoutXSs`, `layoutYSs`, `layoutPointSs`,
  `ui/component/score/LineSelectionHandler.java:102`–`:114`), `PreviewElementManager.placeAt` repeats the Y half by hand
  (`ui/component/score/PreviewElementManager.java:455`–`:459`), and `LineComponent.toBoundsViewPx`
  (`ui/component/score/LineComponent.java:699`) is the other direction. `LineComponent` owns the view scale and the
  middle line that the conversion reads.
- **→ Step 3.** `LineSelectionHandler.hitTestViewPoint` has its callers in `LineComponent` and `LinePointer` only,
  and it reads the registry back from `LineComponent`
  (`requireHitRegistry`). `LineComponent` owns `CommittedLayout`, which holds the registry.
- **→ Step 3.** `LineComponent` forwards to other owners for one caller each, all in `LineRenderer`:
  `isPendingCancelElement`, `isPendingConnectElement`, `hasPendingConnect` (`LineComponent.java:734`–`:744`, to
  `GraceEntry`) and `getSelectionBand` (`:811`, to the selection handler). `getStaffTopYSs` and `getStaffBottomYSs`
  (`:162`, `:166`) are public with one caller, `LineRenderer.renderSelectionBand`.
- **→ Step 3.** The field `lc` of `LineSelectionHandler` and `LineRenderer` is an abbreviation that
  `.claude/rules/java.md` does not allow.
- **→ Step 4.** The comment `// Disambiguates from org.w3c.dom.events.MouseEvent (java.xml module)` stands above the
  class Javadoc, apart from the import that it is about (`LineComponent.java:77`, `LineSelectionHandler.java:40`). The
  class Javadocs of `LineSelectionHandler` (`:42`) and `LineRenderer` (`LineRenderer.java:57`) summarize what the
  class does.
- **→ Step 5.** `LineComponent.requireHitRegistry` is public with one production caller, in the declaring class
  (`LineComponent.hitTest`, `LineComponent.java:309`), and one test caller (`src/test/java/songscribe/e2e/HitRegionDriver.java:210`).

## Domain promises decided

Every domain promise step 4 wrote that no earlier decision settles, grouped by class, in the
five-line form of `reference/classification.md`. Step 7 asks the user about this
list before the review starts.
