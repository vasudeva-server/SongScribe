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
import songscribe.dom.ViewPx;
import songscribe.engraving.StaffPosition;
import songscribe.layout.LayoutHitTester;
import songscribe.layout.LayoutResult;
import songscribe.layout.PreviewSlot;
import songscribe.message.MessageCenter;
import songscribe.message.notification.PositionedPreviewDidChangeNotification;
import songscribe.ui.Mode;
import songscribe.ui.action.NoteEntrySelection;
import songscribe.ui.component.ScoreView;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.playback.PlaybackState;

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

    private final PreviewElementOverlay elementOverlay;

    private final GraceGlissandoPreviewOverlay graceGlissandoOverlay;

    private final PreviewCursorHider cursorHider;

    /** Null when no preview element is set. */
    private @Nullable Preview preview = null;

    /**
     * Null when the mouse is over none. Independent of whether a preview element is shown there.
     */
    private @Nullable LineComponent currentMouseLine = null;

    public PreviewElementManager(ScoreView scoreView) {
        this.scoreView = scoreView;
        elementOverlay = new PreviewElementOverlay(scoreView, this);
        graceGlissandoOverlay = new GraceGlissandoPreviewOverlay(scoreView, this);
        cursorHider = new PreviewCursorHider(elementOverlay);
    }

    /** Null if no preview element is set. */
    public @Nullable StaffElement getPreviewElement() {
        return preview == null ? null : preview.element();
    }

    private boolean isPreviewElementVisible() {
        return preview instanceof Placed placed && placed.shown();
    }

    /**
     * A new element takes the staff position of the preview note that it replaces, until it is
     * placed. The preview is placed under the pointer at once, so after a change of a line, discard
     * the layout of that line first.
     *
     * @param element null to clear it
     */
    public void setPreviewElement(@Nullable StaffElement element) {
        replaceElement(element);

        if (element != null) {
            placeUnderPointer(currentMouseLine);
        }

        previewDidChange();

        // A line paints an element red while the preview would replace it, and the new preview may
        // not be allowed to.
        repaintScoreView();
    }

    /**
     * Call after an insertion put the preview element on a line. The preview is not placed again:
     * inside an edit, the change of the song does that. Elsewhere, discard the layout of the changed
     * line, then call {@link #restorePreviewElement()}.
     */
    public void renewPreviewElement() {
        // Nothing here may ask what is under the pointer: the layout of the line does not hold the
        // placed element yet.
        replaceElement(NoteEntrySelection.newElement());
        repaintScoreView();
    }

    private void replaceElement(@Nullable StaffElement element) {
        if (element != null && preview != null && preview.element() instanceof NoteElement currentNote) {
            moveToStaffPosition(element, currentNote.getStaffPosition());
        }

        if (element == null) {
            preview = null;
        } else if (preview instanceof Placed placed) {
            preview = new Placed(element, placed.hover(), placed.shown());
        } else {
            preview = new Unplaced(element);
        }

        MessageCenter.post(new PositionedPreviewDidChangeNotification(null));
        EditModeManager.getGraceEntry().previewDidChange();
    }

    private void setPreviewElementVisible(boolean visible) {
        if (!(preview instanceof Placed placed) || placed.shown() == visible) {
            return;
        }

        preview = new Placed(placed.element(), placed.hover(), visible);

        if (!visible) {
            MessageCenter.post(new PositionedPreviewDidChangeNotification(null));
        }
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
            MessageCenter.post(new PositionedPreviewDidChangeNotification(null));
        }

        return placed.hover().line();
    }

    private void reportPlacedPreview() {
        if (preview instanceof Placed placed && placed.shown()) {
            MessageCenter.post(new PositionedPreviewDidChangeNotification(placed.element()));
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
        var previewLine = getCurrentInsertionLine();
        elementOverlay.previewDidChange(previewLine);
        graceGlissandoOverlay.previewDidChange(previewLine);
    }

    /**
     * Only legal when the glyphs the renderers would emit are unchanged and just the insertion X
     * moved. Never while a grace note awaits its host, whose slot is fixed.
     */
    private void previewDidMove() {
        elementOverlay.previewDidMove(getCurrentInsertionLine());
    }

    private void repaintScoreView() {
        scoreView.repaint();
    }

    /**
     * Call after a change of a line that posts no
     * {@link songscribe.message.notification.SongDidChangeNotification}. The layout of the line
     * must already be invalidated.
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
        retargetMouseLineAndPlace();
        previewDidChange();
    }

    /**
     * For an external change after which the mouse may be over different content without having
     * fired an AWT mouse event.
     */
    void retargetMouseLineAndRestorePreviewElement() {
        updateOverlays(retargetMouseLineAndPlace());
    }

    private OverlayUpdate retargetMouseLineAndPlace() {
        var previousLine = currentMouseLine;
        currentMouseLine = retargetMouseLine();

        if (currentMouseLine == null) {
            return previousLine == null ? OverlayUpdate.NONE : takeDown();
        }

        return placeUnderPointer(currentMouseLine);
    }

    /** Null if the mouse is over no line. */
    private @Nullable LineComponent retargetMouseLine() {
        // Not from currentMouseLine, which is the state this method recovers from.
        var lineCount = scoreView.getSong().lineCount();

        for (var lineIndex = 0; lineIndex < lineCount; lineIndex++) {
            var lineComponent = scoreView.getLineComponent(lineIndex);

            if (lineComponent != null && mousePositionOn(lineComponent) != null) {
                return lineComponent;
            }
        }

        return null;
    }

    /** Null if the mouse is on no part of the line. */
    private @Nullable Point mousePositionOn(LineComponent lc) {
        var mousePosViewPx = scoreView.getMousePosition();

        if (mousePosViewPx == null) {
            return null;
        }

        var lyricEditor = scoreView.getActiveLyricEditor();

        if (lyricEditor != null && lyricEditor.getBounds().contains(mousePosViewPx)) {
            return null;
        }

        var localPointViewPx = SwingUtilities.convertPoint(scoreView, mousePosViewPx, lc);

        // Tests the line's own bounds, because an overlay is a sibling of every LineComponent and stands
        // in front of it: LineComponent.getMousePosition() answers null under one, and
        // SwingUtilities.getDeepestComponentAt answers the overlay. The lyric editor is the exception,
        // because it takes the mouse events of the line beneath it.
        return lc.contains(localPointViewPx) ? localPointViewPx : null;
    }

    /**
     * The overlays are siblings of the {@link LineComponent}, so updating their bounds never
     * repaints the highlighted element the line paints.
     */
    private void repaintHighlightedElements(@Nullable LineComponent previousLine) {
        var currentLine = getCurrentInsertionLine();

        if (previousLine != null && previousLine != currentLine) {
            previousLine.repaint();
        }

        if (currentLine != null) {
            currentLine.repaint();
        }
    }

    /** Null when {@code lc} shows no preview. */
    @Nullable ShownPreview shownPreviewOn(LineComponent lc) {
        var layoutResult = lc.getLayoutResult();

        if (!(preview instanceof Placed placed) || placed.hover().line() != lc || layoutResult == null) {
            return null;
        }

        if (lc.getScoreView().isInSelectMode() || !placed.shown()) {
            return null;
        }

        return new ShownPreview(placed.element(), placed.hover(), layoutResult);
    }

    public void hidePreviewElement() {
        setPreviewElementVisible(false);

        // The visibility flag is part of the overlay's gate, so it has to be re-evaluated even
        // when nothing about the position changed.
        previewDidChange();
    }

    /** The element stays set. */
    public void clearPreviewElement() {
        updateOverlays(takeDown());
    }

    /** The element stays set. */
    private OverlayUpdate takeDown() {
        // The element that was the hover target is still painted red on the line it lives on,
        // and nothing is tracking it anymore to repaint it later.
        repaintHighlightedElements(dropPlace());

        // Unconditional: the mode-driven paths reach here with no preview line to clear, and the
        // overlay must still be taken down.
        return OverlayUpdate.RECORD;
    }

    /** Null when the preview has no place. A placed preview can draw no ghost. */
    @Nullable LineComponent getCurrentInsertionLine() {
        var hover = hover();

        return hover == null ? null : hover.line();
    }

    /** Null when the preview has no place. A placed preview can draw no ghost. */
    public @Nullable PreviewHover hover() {
        return preview instanceof Placed placed ? placed.hover() : null;
    }

    /** Null unless a click would replace the element under the preview. */
    public @Nullable ElementLocation getHoveredElementLocation() {
        if (!(preview instanceof Placed placed)
            || !(placed.hover().slot() instanceof PreviewSlot.OnElement onElement)) {

            return null;
        }

        var lineComponent = placed.hover().line();

        return switch (PreviewEffect.of(lineComponent.getLine(), onElement, placed.element())) {
            case REPLACES, REPLACES_FINAL_BAR ->
                new ElementLocation(lineComponent.getLineIndex(), onElement.elementIndex());
            case BLOCKED_ON_FINAL_BAR, NO_INSERTION, REFUSED, INSERTS -> null;
        };
    }

    boolean hasPreviewElement(LineComponent lc) {
        return getCurrentInsertionLine() == lc;
    }

    void trackMouse(LineComponent lc, MouseEvent e) {
        cursorHider.cursorDidMove(e.getLocationOnScreen());
        updateOverlays(e.isAltDown() ? takeDown() : placeAt(lc, e.getPoint()));
    }

    private OverlayUpdate placeAt(LineComponent lc, Point pointViewPx) {
        if (lc.refusesPreviewAt(pointViewPx)) {
            return takeDown();
        }

        if (preview == null || !allowsPreview(lc)) {
            return OverlayUpdate.NONE;
        }

        var element = preview.element();

        // Convert the view-pixel coordinates to staff spaces at this single choke point, so that
        // everything below works in staff spaces and never sees the zoom factor again.
        var viewScale = lc.getViewScale();
        var mouseYSs = viewScale.toSs(new ViewPx(pointViewPx.y)).value();

        // Distance of the mouse from the middle staff line, the form the pitch grid is
        // addressed in.
        var mouseOffsetSs = lc.getMiddleLine().toLayoutYSs(mouseYSs);
        var resolvedPosition = StaffPosition.atSs(mouseOffsetSs);

        if (resolvedPosition == null) {
            return takeDownIfOn(lc);
        }

        var staffPosition = resolvedPosition;

        var layoutResult = lc.requireLayoutResult();
        var line = lc.getLine();
        var graceEntry = EditModeManager.getGraceEntry();

        // The answer needs the layout, which is made above.
        var hostPreview = graceEntry.hostPreviewOn(lc);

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
                .previewSlotAt(viewScale.toSs(new ViewPx(pointViewPx.x)).value());
        }

        var effect = PreviewEffect.of(line, slot, element);

        switch (effect) {
            case BLOCKED_ON_FINAL_BAR -> {
                return takeDown();
            }
            case NO_INSERTION -> {
                return takeDownIfOn(lc);
            }
            case REFUSED, REPLACES_FINAL_BAR, REPLACES, INSERTS -> {
            }
        }

        var candidate = new PreviewHover(lc, slot, staffPosition);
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
            || lc != previous.line()
            || !staffPosition.equals(previous.staffPosition())
            || onElement != previous.slot() instanceof PreviewSlot.OnElement;

        var previousPreviewLine = previous == null ? null : previous.line();
        preview = new Placed(element, candidate, isPreviewElementVisible());

        // The ghost shows also over an existing element, to show the pitch and type that would
        // replace it. A refused slot keeps the hover and shows no ghost.
        setPreviewElementVisible(effect != PreviewEffect.REFUSED);

        // The grace-note paths read the hovered pitch from the preview element itself.
        moveToStaffPosition(element, staffPosition);
        graceEntry.previewDidChange();
        reportPlacedPreview();

        repaintHighlightedElements(previousPreviewLine);

        return configurationChanged ? OverlayUpdate.RECORD : OverlayUpdate.MOVE;
    }

    private OverlayUpdate takeDownIfOn(LineComponent lc) {
        return hasPreviewElement(lc) ? takeDown() : OverlayUpdate.NONE;
    }

    /** {@code null} when the preview element owns no click there. */
    private @Nullable Placed placedOn(LineComponent lc) {
        if (preview instanceof Placed placed && placed.hover().line() == lc && allowsPreview(lc)) {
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

    public void handleClick(LineComponent lc) {
        var placed = placedOn(lc);

        if (placed == null) {
            return;
        }

        // Also for a click that enters nothing: otherwise the second click of a double-click could
        // enter at a neighboring slot.
        EntryGesture.take();
        var click = resolveClick(placed);

        if (click != null) {
            PreviewElementInserter.handleClick(lc, click);
        }
    }

    /**
     * @param previewNote the note that is the current preview element
     * @return {@code null} when the preview owns no click on {@code lc}, the final bar blocks the
     *     click, or there is no room, of which the user has then seen the alert
     */
    public @Nullable AcceptedInsertion<NoteElement> acceptGraceNote(LineComponent lc, NoteElement previewNote) {
        var placed = placedOn(lc);

        if (placed == null) {
            return null;
        }

        var click = resolveClick(placed);

        if (click == null) {
            return null;
        }

        return takingGesture(PreviewElementInserter.acceptGraceNote(lc, click, previewNote));
    }

    /**
     * For the host of the grace note that {@code graceInsertion} put on the line. Call it only while
     * {@link PreviewElementManager#isPreviewClickTarget} holds for {@code lc}.
     *
     * @return {@code null} when the line, or another line that the edit changes, has no room; the
     *     user has then seen the alert
     */
    public @Nullable AcceptedInsertion<NoteElement> acceptHost(
        LineComponent lc, ProvisionalInsertion graceInsertion, NoteElement previewNote) {

        return takingGesture(PreviewElementInserter.acceptHost(lc, graceInsertion, previewNote));
    }

    private static @Nullable AcceptedInsertion<NoteElement> takingGesture(
        @Nullable AcceptedInsertion<NoteElement> accepted) {

        if (accepted != null) {
            EntryGesture.take();
        }

        return accepted;
    }

    void mouseEnteredLine(LineComponent lc) {
        currentMouseLine = lc;

        if (shouldHandlePreviewElement(lc)) {
            setPreviewElementVisible(true);
        }
    }

    void mouseExitedLine(LineComponent lc) {
        currentMouseLine = null;
        takeDownIfOn(lc);
        hidePreviewElement();
    }

    private boolean shouldHandlePreviewElement(LineComponent lc) {
        return preview != null && allowsPreview(lc);
    }

    private boolean allowsPreview(LineComponent lc) {
        var lineScoreView = lc.getScoreView();

        return lineScoreView.getMode() == Mode.EDIT && !lineScoreView.playback().isPlaying();
    }

    /**
     * True when the preview owns the click: a competing gesture must stand down, although the click
     * may still insert nothing. False for a point outside {@link StaffPosition#MIN} to
     * {@link StaffPosition#MAX}.
     */
    public boolean isPreviewClickTarget(LineComponent lc) {
        return placedOn(lc) != null;
    }

    /**
     * Places nothing where no preview is allowed, so a caller need not test the mode, playback or a
     * pending placement.
     */
    public void restorePreviewElement() {
        updateOverlays(placeUnderPointer(currentMouseLine));
    }

    public void restorePreviewElement(LineComponent lc) {
        updateOverlays(placeUnderPointer(lc));
    }

    private OverlayUpdate placeUnderPointer(@Nullable LineComponent lc) {
        if (lc == null || !shouldHandlePreviewElement(lc)) {
            return OverlayUpdate.NONE;
        }

        // A pending placement shows its own marker in place of the preview.
        if (EditModeManager.getInsertionPointMode().isInProgress()) {
            return OverlayUpdate.NONE;
        }

        var mousePosViewPx = mousePositionOn(lc);

        if (mousePosViewPx == null) {
            return takeDownIfOn(lc);
        }

        var pointerOnScreen = new Point(mousePosViewPx);
        SwingUtilities.convertPointToScreen(pointerOnScreen, lc);
        cursorHider.cursorDidMove(pointerOnScreen);

        // Drop the place so that placeAt recomputes it: its early-return guard would otherwise
        // skip the recomputation when the mouse position is unchanged but the underlying notes
        // have moved (e.g., after a drag finalizes a pitch change). The line is repainted here,
        // also when it is lc, because a take-down finds no place to repaint.
        var previousPreviewLine = dropPlace();

        if (previousPreviewLine != null) {
            previousPreviewLine.repaint();
        }

        var update = placeAt(lc, mousePosViewPx);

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
