/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.component.score;

import java.awt.Point;
import java.awt.event.MouseEvent;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementLocation;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.ProvisionalInsertion;
import songscribe.dom.StaffElement;
import songscribe.engraving.StaffPosition;
import songscribe.layout.LayoutHitTester;
import songscribe.layout.LayoutResult;
import songscribe.layout.PreviewSlot;
import songscribe.message.MessageCenter;
import songscribe.message.notification.PositionedPreviewDidChangeNotification;
import songscribe.ui.Mode;
import songscribe.ui.action.NoteEntrySelection;
import songscribe.ui.component.ScoreView;

/**
 * The preview element of note input on one score view: what it is, where it is, and whether it
 * shows. Only one preview element can be active across all the LineComponents of the view at a
 * time. After each change of the song, the preview stands where a mouse move to the pointer's
 * present position would put it, or nowhere if the pointer is on no line.
 */
public final class PreviewElementManager {

    /**
     * Where the preview element is hovering.
     */
    public record PreviewHover(
        LineComponent line,
        PreviewSlot slot,
        StaffPosition staffPosition) {
    }

    /**
     * The preview that a line shows, with what is needed to draw it there.
     */
    record ShownPreview(StaffElement element, PreviewHover hover, LayoutResult layoutResult) {
    }

    /** A click that the preview element owns, with what it does there. */
    record PreviewClick(Line line, PreviewHover hover, StaffElement previewElement, PreviewEffect effect) {

        int insertionIndex() {
            return hover.slot().index();
        }
    }

    /** What the overlays must do after the preview was placed or taken down. */
    private enum OverlayUpdate {

        NONE,

        /** Only the insertion index changed, so the recorded ink is still right. */
        MOVE,

        RECORD
    }

    /** The preview element, with its place on a line when it has one. */
    private sealed interface Preview {

        StaffElement element();
    }

    private record Unplaced(StaffElement element) implements Preview {
    }

    /** {@code shown} is false where the preview draws no ghost. */
    private record Placed(StaffElement element, PreviewHover hover, boolean shown) implements Preview {
    }

    private final ScoreView scoreView;

    private final MessageCenter messageCenter;

    private final PreviewElementOverlay elementOverlay;

    private final GraceGlissandoPreviewOverlay graceGlissandoOverlay;

    private final PreviewCursorHider cursorHider;

    /** Null when no preview element is set. */
    private @Nullable Preview preview = null;

    /**
     * Null when the mouse is over none. Independent of whether a preview element is shown there.
     */
    private @Nullable LineComponent currentMouseLine = null;

    private boolean isAltDown = false;

    /**
     * @param scoreView already has its layout and its main panel, because this adds overlays to it
     */
    public PreviewElementManager(ScoreView scoreView, MessageCenter messageCenter) {
        this.scoreView = scoreView;
        this.messageCenter = messageCenter;
        elementOverlay = new PreviewElementOverlay(scoreView, this);
        graceGlissandoOverlay = new GraceGlissandoPreviewOverlay(scoreView, this);
        cursorHider = new PreviewCursorHider(elementOverlay);
    }

    /** Null if no preview element is set. */
    public @Nullable StaffElement getPreviewElement() {
        return preview == null ? null : preview.element();
    }

    private void setPreviewElement(StaffElement element) {
        replaceElement(element);
        placeUnderPointer(currentMouseLine, PointerLookup.BLOCKED_BY_ANY_WINDOW);
        showElementChange();
    }

    void clearPreviewElement() {
        preview = null;
        reportElementChange();
        showElementChange();
    }

    /**
     * Call after an insertion put the preview element on a line. The preview is not placed again:
     * inside an edit, the change of the song does that. Elsewhere, discard the layout of the changed
     * line, then call {@link #refreshPreview()}.
     */
    public void renewPreviewElement() {
        // Nothing here may ask what is under the pointer: the layout of the line does not hold the
        // placed element yet.
        replaceElement(newEntryElement());
        repaintScoreView();
    }

    /**
     * The new element takes the staff position of the preview note that it replaces, until it is
     * placed. The preview is placed under the pointer at once, so after a change of a line, discard
     * the layout of that line first.
     */
    public void rebuildPreviewElement() {
        setPreviewElement(newEntryElement());
    }

    private StaffElement newEntryElement() {
        return NoteEntrySelection.newElement(scoreView.editMode().getEntryState().choices());
    }

    private void replaceElement(StaffElement element) {
        if (preview != null && preview.element() instanceof NoteElement currentNote) {
            moveToStaffPosition(element, currentNote.getStaffPosition());
        }

        if (preview instanceof Placed placed) {
            preview = new Placed(element, placed.hover(), placed.shown());
        } else {
            preview = new Unplaced(element);
        }

        reportElementChange();
    }

    private void reportElementChange() {
        messageCenter.post(new PositionedPreviewDidChangeNotification(null));
        scoreView.editMode().getGraceEntry().previewDidChange();
    }

    private void showElementChange() {
        previewDidChange();

        // A line paints an element red while the preview would replace it, and the new preview may
        // not be allowed to.
        repaintScoreView();
    }

    /**
     * Leaves the element set, with no place.
     *
     * @return the line that the preview was on, or null
     */
    private @Nullable LineComponent dropPlace() {
        if (!(preview instanceof Placed placed)) {
            return null;
        }

        preview = new Unplaced(placed.element());

        if (placed.shown()) {
            messageCenter.post(new PositionedPreviewDidChangeNotification(null));
        }

        return placed.hover().line();
    }

    private void reportPlacedPreview() {
        if (preview instanceof Placed placed && placed.shown()) {
            messageCenter.post(new PositionedPreviewDidChangeNotification(placed.element()));
        }
    }

    private void updateOverlays(OverlayUpdate update) {
        switch (update) {
            case NONE -> {
            }
            case MOVE -> previewDidMove();
            case RECORD -> previewDidChange();
        }
    }

    /** Call whenever anything the renderers read has changed, whichever preview is showing. */
    private void previewDidChange() {
        var previewLine = placedLine();
        elementOverlay.previewDidChange(previewLine);
        graceGlissandoOverlay.previewDidChange(previewLine);
    }

    /**
     * Only legal when the glyphs the renderers would emit are unchanged and just the insertion X
     * moved. Never while a grace note awaits its host, whose slot is fixed.
     */
    private void previewDidMove() {
        elementOverlay.previewDidMove(placedLine());
    }

    private void repaintScoreView() {
        scoreView.repaint();
    }

    /**
     * Call after a load, and after a change of a line that posts no
     * {@link songscribe.message.notification.SongDidChangeNotification}. The layout of each changed
     * line must already be invalidated.
     */
    public void reanchorPreviewElement() {
        // The slot of the hover names indices of the line as it was, which can be past its end now,
        // and the validation below lays the line out again and places the overlays on it.
        var previousPreviewLine = dropPlace();

        if (previousPreviewLine != null) {
            previousPreviewLine.repaint();
        }

        // The staff's place in a line comes from the new layout at once, but the line's own bounds
        // are the old ones until Swing validates it. A pointer converted with both gets a wrong
        // staff position.
        scoreView.getScrollPane().validate();
        findMouseLineAndPlace(PointerLookup.BLOCKED_BY_ANY_WINDOW);
        previewDidChange();
    }

    /**
     * For an external change after which the mouse may be over different content without having
     * fired an AWT mouse event.
     */
    public void findMouseLineAndRefreshPreview(PointerLookup lookup) {
        updateOverlays(findMouseLineAndPlace(lookup));
    }

    private OverlayUpdate findMouseLineAndPlace(PointerLookup lookup) {
        currentMouseLine = findMouseLine(lookup);

        return placeUnderPointer(currentMouseLine, lookup);
    }

    /** Null if the mouse is over no line. */
    private @Nullable LineComponent findMouseLine(PointerLookup lookup) {
        var pointerInViewPx = pointerInScoreView(lookup);

        if (pointerInViewPx == null) {
            return null;
        }

        // Not from currentMouseLine, which is the state this method recovers from.
        for (var lineComponent : scoreView.getMainPanel().getLineComponents()) {
            if (pointOnLine(pointerInViewPx, lineComponent) != null) {
                return lineComponent;
            }
        }

        return null;
    }

    /** Null when {@code lookup} answers null, and over the active lyric editor. */
    private @Nullable Point pointerInScoreView(PointerLookup lookup) {
        var pointerInViewPx = lookup.positionIn(scoreView);

        if (pointerInViewPx == null) {
            return null;
        }

        // Unlike the other overlays, the lyric editor takes the mouse events of the line beneath it.
        var lyricEditor = scoreView.getActiveLyricEditor();

        return lyricEditor != null && lyricEditor.getBounds().contains(pointerInViewPx) ? null : pointerInViewPx;
    }

    /**
     * @param pointInScoreViewPx in the coordinates of the score view
     * @return the point in the coordinates of {@code lineComponent}, or null when
     *     {@code lineComponent} does not contain it
     */
    private @Nullable Point pointOnLine(Point pointInScoreViewPx, LineComponent lineComponent) {
        var pointInLineViewPx = SwingUtilities.convertPoint(scoreView, pointInScoreViewPx, lineComponent);

        // Tests the line's own bounds, because an overlay is a sibling of every LineComponent and stands
        // in front of it: LineComponent.getMousePosition() answers null under one, and
        // SwingUtilities.getDeepestComponentAt answers the overlay.
        return lineComponent.contains(pointInLineViewPx) ? pointInLineViewPx : null;
    }

    /**
     * The overlays are siblings of the {@link LineComponent}, so updating their bounds never
     * repaints the highlighted element the line paints.
     */
    private void repaintHighlightedElements(@Nullable LineComponent previousLine) {
        var currentLine = placedLine();

        if (previousLine != null && previousLine != currentLine) {
            previousLine.repaint();
        }

        if (currentLine != null) {
            currentLine.repaint();
        }
    }

    /** Null when {@code lineComponent} shows no preview. */
    @Nullable ShownPreview shownPreviewOn(LineComponent lineComponent) {
        if (!(preview instanceof Placed placed) || placed.hover().line() != lineComponent) {
            return null;
        }

        if (scoreView.isInSelectMode() || !placed.shown()) {
            return null;
        }

        return new ShownPreview(placed.element(), placed.hover(), lineComponent.requireLayoutResult());
    }

    public void takeDownPreview() {
        updateOverlays(takeDown());
    }

    /** The element stays set. */
    private OverlayUpdate takeDown() {
        // The element that was the hover target is still painted red on the line it lives on,
        // and nothing is tracking it anymore to repaint it later.
        repaintHighlightedElements(dropPlace());

        // Unconditional: the caller can have dropped the place already, and the overlay must still be
        // taken down.
        return OverlayUpdate.RECORD;
    }

    /** Null when the preview has no place. A placed preview can draw no ghost. */
    @Nullable LineComponent placedLine() {
        var hover = hover();

        return hover == null ? null : hover.line();
    }

    /** Null when the preview has no place. A placed preview can draw no ghost. */
    public @Nullable PreviewHover hover() {
        return preview instanceof Placed placed ? placed.hover() : null;
    }

    /** Null when a click would replace no element. */
    public @Nullable ElementLocation replacementTargetLocation() {
        if (!(preview instanceof Placed placed)
            || !(placed.hover().slot() instanceof PreviewSlot.OnElement onElement)) {

            return null;
        }

        var line = placed.hover().line().getLine();

        return switch (PreviewEffect.of(line, onElement, placed.element())) {
            case REPLACES, REPLACES_FINAL_BAR -> new ElementLocation(line.index(), onElement.elementIndex());
            case BLOCKED_ON_FINAL_BAR, NO_INSERTION, REFUSED, INSERTS -> null;
        };
    }

    boolean isPreviewPlacedOn(LineComponent lineComponent) {
        return placedLine() == lineComponent;
    }

    /** Call for every mouse move and drag on a line, also one that must place no preview. */
    void pointerDidMove(MouseEvent e) {
        isAltDown = e.isAltDown();
        cursorHider.cursorDidMove(e.getLocationOnScreen());
    }

    void trackMouse(LineComponent lineComponent, MouseEvent e) {
        updateOverlays(placeAt(lineComponent, e.getPoint()));
    }

    public void altDidChange(boolean isDown) {
        if (isAltDown == isDown) {
            return;
        }

        isAltDown = isDown;
        refreshPreview();
    }

    /**
     * Call when the score loses the keyboard focus, because the release of Alt then goes to another
     * component or window. Places nothing, because the application can be on its way to the
     * background, where nothing may claim an insertion position.
     */
    public void forgetAlt() {
        isAltDown = false;
    }

    private boolean isPreviewAllowed() {
        return scoreView.getMode() == Mode.EDIT
            && !isAltDown
            && !scoreView.playback().isPlaying()
            && !scoreView.editMode().getInsertionPointMode().isInProgress();
    }

    private OverlayUpdate placeAt(LineComponent lineComponent, Point pointViewPx) {
        if (!isPreviewAllowed()) {
            return takeDownIfPlaced();
        }

        if (preview == null) {
            return OverlayUpdate.NONE;
        }

        if (lineComponent.refusesPreviewAt(pointViewPx)) {
            return takeDown();
        }

        var element = preview.element();

        var resolvedPosition = StaffPosition.atSs(lineComponent.layoutYSs(pointViewPx.y));

        if (resolvedPosition == null) {
            return takeDownIfOn(lineComponent);
        }

        var staffPosition = resolvedPosition;

        var layoutResult = lineComponent.requireLayoutResult();
        var line = lineComponent.getLine();
        var graceEntry = scoreView.editMode().getGraceEntry();

        // The answer needs the layout, which is made above.
        var hostPreview = graceEntry.hostPreviewOn(lineComponent);

        if (hostPreview == null && graceEntry.isInProgress()) {
            return takeDown();
        }

        PreviewSlot slot;

        if (hostPreview != null) {
            // A host note belongs in the slot immediately after its grace note, wherever the
            // pointer is and whatever stands there now: a breath mark that trails the grace note
            // must not come between the pair. An element at that slot is shifted, not replaced, so
            // the slot is never on it, which would paint it red as if it were the replacement target.
            slot = new PreviewSlot.Beside(hostPreview.hostIndex());
        } else {
            slot = new LayoutHitTester(layoutResult)
                .previewSlotAt(lineComponent.layoutXSs(pointViewPx.x));
        }

        var effect = PreviewEffect.of(line, slot, element);

        switch (effect) {
            case BLOCKED_ON_FINAL_BAR -> {
                return takeDown();
            }
            case NO_INSERTION -> {
                return takeDownIfOn(lineComponent);
            }
            case REFUSED, REPLACES_FINAL_BAR, REPLACES, INSERTS -> {
            }
        }

        var candidate = new PreviewHover(lineComponent, slot, staffPosition);
        var previous = hover();

        if (candidate.equals(previous)) {
            return OverlayUpdate.NONE;
        }

        // Split the hover's components by what they affect. The insertion index alone is
        // position: the glyphs the renderers would emit are identical, so the overlay only needs
        // a new translate. Everything else changes the drawn ink — the staff position flips the
        // stem direction and crosses the ledger-line threshold, and the hover flag changes what
        // is drawn at all — so the display list has to be rebuilt. Both are step functions, so
        // rebuilds stay rare even though the mouse moves continuously.
        var onElement = slot instanceof PreviewSlot.OnElement;
        var configurationChanged = previous == null
            || lineComponent != previous.line()
            || !staffPosition.equals(previous.staffPosition())
            || onElement != previous.slot() instanceof PreviewSlot.OnElement;

        var previousPreviewLine = previous == null ? null : previous.line();
        var wasShown = preview instanceof Placed placed && placed.shown();

        // The ghost shows also over an existing element, to show the pitch and type that would
        // replace it. A refused slot keeps the hover and shows no ghost.
        var isShown = effect != PreviewEffect.REFUSED;
        preview = new Placed(element, candidate, isShown);

        // Not between two shown places, because the status bar must not be cleared between two pitches.
        if (wasShown && !isShown) {
            messageCenter.post(new PositionedPreviewDidChangeNotification(null));
        }

        // The grace-note paths read the hovered pitch from the preview element itself.
        moveToStaffPosition(element, staffPosition);
        graceEntry.previewDidChange();
        reportPlacedPreview();

        repaintHighlightedElements(previousPreviewLine);

        return configurationChanged ? OverlayUpdate.RECORD : OverlayUpdate.MOVE;
    }

    private OverlayUpdate takeDownIfOn(LineComponent lineComponent) {
        return isPreviewPlacedOn(lineComponent) ? takeDown() : OverlayUpdate.NONE;
    }

    private OverlayUpdate takeDownIfPlaced() {
        return preview instanceof Placed ? takeDown() : OverlayUpdate.NONE;
    }

    /** {@code null} when the preview element owns no click there. */
    private @Nullable Placed placedOn(LineComponent lineComponent) {
        if (preview instanceof Placed placed && placed.hover().line() == lineComponent && isPreviewAllowed()) {
            return placed;
        }

        return null;
    }

    /** {@code null} when the final bar blocks the click. */
    private static @Nullable PreviewClick resolveClick(Placed placed) {
        var hover = placed.hover();
        var line = hover.line().getLine();
        var effect = PreviewEffect.of(line, hover.slot(), placed.element());

        if (effect == PreviewEffect.BLOCKED_ON_FINAL_BAR) {
            return null;
        }

        return new PreviewClick(line, hover, placed.element(), effect);
    }

    public void handleClick(LineComponent lineComponent) {
        var placed = placedOn(lineComponent);

        if (placed == null) {
            return;
        }

        // Also for a click that enters nothing: otherwise the second click of a double-click could
        // enter at a neighboring slot.
        EntryGesture.take();
        var click = resolveClick(placed);

        if (click != null) {
            PreviewElementInserter.handleClick(lineComponent, click);
        }
    }

    public boolean clickInserts(LineComponent lineComponent) {
        return insertingClickOn(lineComponent) != null;
    }

    /** {@code null} when a click on {@code lineComponent} would insert nothing. */
    private @Nullable PreviewClick insertingClickOn(LineComponent lineComponent) {
        var placed = placedOn(lineComponent);
        var click = placed == null ? null : resolveClick(placed);

        return click != null && click.effect() == PreviewEffect.INSERTS ? click : null;
    }

    /**
     * @param previewNote the note that is the current preview element
     * @return {@code null} when a click on {@code lineComponent} would insert nothing, or when there is no room,
     *     of which the user has then seen the alert
     */
    public @Nullable AcceptedInsertion<NoteElement> acceptGraceNote(
        LineComponent lineComponent, NoteElement previewNote) {

        var click = insertingClickOn(lineComponent);

        if (click == null) {
            return null;
        }

        return takingGesture(PreviewElementInserter.acceptGraceNote(lineComponent, click, previewNote));
    }

    /**
     * For the host of the grace note that {@code graceInsertion} put on the line.
     *
     * @return {@code null} when the line, or another line that the edit changes, has no room; the
     *     user has then seen the alert
     */
    public @Nullable AcceptedInsertion<NoteElement> acceptHost(
        LineComponent lineComponent, ProvisionalInsertion graceInsertion, NoteElement previewNote) {

        return takingGesture(PreviewElementInserter.acceptHost(lineComponent, graceInsertion, previewNote));
    }

    private static @Nullable AcceptedInsertion<NoteElement> takingGesture(
        @Nullable AcceptedInsertion<NoteElement> accepted) {

        if (accepted != null) {
            EntryGesture.take();
        }

        return accepted;
    }

    void mouseEnteredLine(LineComponent lineComponent) {
        currentMouseLine = lineComponent;
    }

    void mouseExitedLine(LineComponent lineComponent) {
        // After a zoom puts another line under a resting pointer, AWT reports the exit of the old
        // line only when the preview is already placed on the new one.
        if (currentMouseLine == lineComponent) {
            currentMouseLine = null;
        }

        updateOverlays(takeDownIfOn(lineComponent));
    }

    /**
     * True when the preview owns the click: a competing gesture must stand down, although the click
     * may still insert nothing. False for a point outside {@link StaffPosition#MIN} to
     * {@link StaffPosition#MAX}.
     */
    public boolean isPreviewClickTarget(LineComponent lineComponent) {
        return placedOn(lineComponent) != null;
    }

    /** Safe to call at any time: where no preview is allowed, it takes the preview down. */
    public void refreshPreview() {
        updateOverlays(placeUnderPointer(currentMouseLine, PointerLookup.BLOCKED_BY_ANY_WINDOW));
    }

    /** @param lineComponent the line that the pointer is on, or null when it is on none */
    private OverlayUpdate placeUnderPointer(@Nullable LineComponent lineComponent, PointerLookup lookup) {
        // A view with no main window has no line under the pointer, and in a process with no display
        // the question for the pointer position throws.
        if (lineComponent == null) {
            return takeDownIfPlaced();
        }

        var pointerInViewPx = pointerInScoreView(lookup);

        if (pointerInViewPx == null) {
            return takeDownIfPlaced();
        }

        var pointerOnScreen = new Point(pointerInViewPx);
        SwingUtilities.convertPointToScreen(pointerOnScreen, scoreView);
        cursorHider.cursorDidMove(pointerOnScreen);

        var pointerOnLineViewPx = pointOnLine(pointerInViewPx, lineComponent);

        if (pointerOnLineViewPx == null) {
            return takeDownIfPlaced();
        }

        // Drop the place so that placeAt recomputes it: its early-return guard would otherwise
        // skip the recomputation when the mouse position is unchanged but the underlying notes
        // have moved (e.g., after a drag finalizes a pitch change). The line is repainted here,
        // also when it is lineComponent, because a take-down finds no place to repaint.
        var previousPreviewLine = dropPlace();

        if (previousPreviewLine != null) {
            previousPreviewLine.repaint();
        }

        var update = placeAt(lineComponent, pointerOnLineViewPx);

        // The overlays must be taken down also where the placement left the preview with no place.
        return preview instanceof Placed ? update : takeDown();
    }

    /** @param element on no line */
    private static void moveToStaffPosition(StaffElement element, StaffPosition staffPosition) {
        if (element instanceof NoteElement note) {
            ElementWrite.writeDetached(note, new ElementWrite.SetStaffPosition(staffPosition));
        }
    }
}
