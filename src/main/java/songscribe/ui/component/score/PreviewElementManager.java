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
import java.util.List;
import java.util.Objects;
import javax.swing.SwingUtilities;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.binding.Bindings;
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
import songscribe.message.HandlerPriority;
import songscribe.message.MessageCenter;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.ApplicationDidBecomeActiveNotification;
import songscribe.message.notification.ApplicationDidEnterBackgroundNotification;
import songscribe.message.notification.DialogVisibilityDidChangeNotification;
import songscribe.message.notification.InsertionPointModeDidChangeNotification;
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.message.notification.PlaybackStateDidChangeNotification;
import songscribe.message.notification.PositionedPreviewDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.ui.Mode;
import songscribe.ui.action.NoteEntrySelection;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.playback.PlaybackController;

/**
 * The preview element of note input: what it is, where it is, and whether it shows. Only one
 * preview element can be active across all LineComponents at a time. After each change of the
 * song, the preview stands where a mouse move to the pointer's present position would put it, or
 * nowhere if the pointer is on no line.
 *
 * <p>Process-lifetime; never disposed.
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

    /** What the overlays must do after the preview was placed or taken down. */
    private enum OverlayUpdate {

        NONE,

        /** Only the insertion index changed, so the recorded ink is still right. */
        MOVE,

        RECORD
    }

    private static @Nullable StaffElement previewElement = null;

    private static boolean previewElementIsVisible = false;

    /**
     * Null when no line shows the preview element.
     */
    private static @Nullable PreviewHover hover = null;

    /**
     * Null when the mouse is over none. Independent of whether a preview element is shown there.
     */
    @Nullable
    private static LineComponent currentMouseLine = null;

    /**
     * Runs after {@code ScoreViewController}'s layout-invalidating handler, so the preview is
     * placed on the new layout.
     */
    private static final int AFTER_LAYOUT_INVALIDATION_PRIORITY = HandlerPriority.BELOW_LOW;

    // Never disposed: the one instance lives for the process.
    private final Bindings bindings = new Bindings();

    public PreviewElementManager(ScoreView scoreView) {
        MessageSubscription.addProcessListener(this);

        // A keyboard/menu zoom shifts which document location sits under a stationary mouse; the
        // PreviewHover tracks document position, so without this it stays pinned to the pre-zoom
        // location.
        bindings.onNotify(
            scoreView.zoomPercent(),
            PreviewElementManager::retargetMouseLineAndRestorePreviewElement
        );
    }

    @Handler
    public void modeDidChange(ModeDidChangeNotification message) {
        if (message.getMode() != Mode.EDIT) {
            setPreviewElement(null);
        } else {
            restorePreviewElement(currentMouseLine);
        }
    }

    /** Null if no preview element is set. */
    public static @Nullable StaffElement getPreviewElement() {
        return previewElement;
    }

    public static boolean isPreviewElementVisible() {
        return previewElementIsVisible;
    }

    /**
     * Call it also after the preview element is redecorated in place. A new element takes the staff
     * position of the preview note that it replaces, until it is placed. The preview is placed
     * under the pointer at once, so after a change of a line, discard the layout of that line first.
     *
     * @param element null to clear it
     */
    public static void setPreviewElement(@Nullable StaffElement element) {
        replaceElement(element);

        if (element == null) {
            takeDown();
        } else {
            placeUnderPointer(currentMouseLine);
        }

        PreviewOverlayRegistry.previewDidChange();

        // A line paints an element red while the preview would replace it, and the new preview may
        // not be allowed to.
        PreviewOverlayRegistry.repaintHost();
    }

    /**
     * Gives the preview a new element of the same type, after the preview element was placed on a
     * line. The preview is not placed. Inside an edit, the change of the song then places it.
     * Elsewhere, discard the layout of the changed line, then place the preview.
     */
    public static void renewPreviewElement() {
        // Nothing here may ask what is under the pointer: the layout of the line does not hold the
        // placed element yet.
        replaceElement(NoteEntrySelection.newElement(Objects.requireNonNull(previewElement).getType()));
        PreviewOverlayRegistry.repaintHost();
    }

    private static void replaceElement(@Nullable StaffElement element) {
        if (element != null && previewElement instanceof NoteElement currentNote) {
            moveToStaffPosition(element, currentNote.getStaffPosition());
        }

        previewElement = element;
        MessageCenter.post(new PositionedPreviewDidChangeNotification(null));
        EditModeManager.getGraceEntry().previewDidChange();
    }

    private static void setPreviewElementVisible(boolean visible) {
        if (previewElementIsVisible == visible) {
            return;
        }

        previewElementIsVisible = visible;

        if (!visible) {
            MessageCenter.post(new PositionedPreviewDidChangeNotification(null));
        }
    }

    private static void reportPlacedPreview() {
        if (previewElementIsVisible) {
            MessageCenter.post(new PositionedPreviewDidChangeNotification(previewElement));
        }
    }

    private static void updateOverlays(OverlayUpdate update) {
        switch (update) {
            case NONE -> {
            }
            case MOVE -> PreviewOverlayRegistry.previewDidMove();
            case RECORD -> PreviewOverlayRegistry.previewDidChange();
        }
    }

    @Handler
    public void playbackStateDidChange(PlaybackStateDidChangeNotification message) {
        if (PlaybackController.isPlaying()) {
            clearPreviewElement();
        } else {
            restorePreviewElement(currentMouseLine);
        }
    }

    /**
     * A blocking dialog delivers no mouse-moved events to the score, so the tracked state is
     * stale when it closes. No-ops while a dialog opens: that does not change what the score
     * looks like.
     */
    @Handler
    public void dialogVisibilityDidChange(DialogVisibilityDidChangeNotification message) {
        if (message.isVisible()) {
            return;
        }

        retargetMouseLineAndRestorePreviewElement();
    }

    /**
     * Nothing tracks the pointer in the background, so nothing may still claim an insertion
     * position.
     */
    @Handler
    public void applicationDidEnterBackground(ApplicationDidEnterBackgroundNotification message) {
        clearPreviewElement();

        // ActivationGate swallows the press that brings the application back, so the first press
        // that the score gets can have a click count above 1.
        EntryGesture.begin();
    }

    /**
     * See {@link ApplicationDidBecomeActiveNotification} for why this is later than window
     * activation.
     */
    @Handler
    public void applicationDidBecomeActive(ApplicationDidBecomeActiveNotification message) {
        retargetMouseLineAndRestorePreviewElement();
    }

    @Handler(priority = AFTER_LAYOUT_INVALIDATION_PRIORITY)
    public void songDidChange(SongDidChangeNotification message) {
        reanchorPreviewElement();
    }

    /**
     * Call after a change of a line that posts no {@link SongDidChangeNotification}. The layout of
     * the line must already be invalidated.
     */
    public static void reanchorPreviewElement() {
        // The slot of the hover names indices of the line as it was, which can be past its end now,
        // and the validation below lays the line out again and places the overlays on it.
        var previousPreviewLine = getCurrentInsertionLine();
        hover = null;

        if (previousPreviewLine != null) {
            previousPreviewLine.repaint();
        }

        // The staff's place in a line comes from the new layout at once, but the line's own bounds
        // are the old ones until Swing validates it. A pointer converted with both gets a wrong
        // staff position.
        MainFrame.getInstance().getScoreView().getScrollPane().validate();
        retargetMouseLineAndPlace();
        PreviewOverlayRegistry.previewDidChange();
    }

    /**
     * For an external change after which the mouse may be over different content without having
     * fired an AWT mouse event.
     */
    private static void retargetMouseLineAndRestorePreviewElement() {
        updateOverlays(retargetMouseLineAndPlace());
    }

    private static OverlayUpdate retargetMouseLineAndPlace() {
        var previousLine = currentMouseLine;
        currentMouseLine = retargetMouseLine();

        if (currentMouseLine == null) {
            return previousLine == null ? OverlayUpdate.NONE : takeDown();
        }

        return placeUnderPointer(currentMouseLine);
    }

    /** Null if the mouse is over no line. */
    private static @Nullable LineComponent retargetMouseLine() {
        // Not from currentMouseLine, which is the state this method recovers from.
        var scoreView = MainFrame.getInstance().getScoreView();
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
    private static @Nullable Point mousePositionOn(LineComponent lc) {
        var scoreView = lc.getScoreView();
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

    @Handler
    public void insertionPointModeDidChange(InsertionPointModeDidChangeNotification message) {
        if (EditModeManager.getInsertionPointMode().isInProgress()) {
            clearPreviewElement();
        } else {
            restorePreviewElement(currentMouseLine);
        }
    }

    public static void installOverlay(OverlayHost host) {
        PreviewCursorHider.discard();
        PreviewOverlayRegistry.install(host);
    }

    /**
     * The overlays are siblings of the {@link LineComponent}, so updating their bounds never
     * repaints the highlighted element the line paints.
     */
    private static void repaintHighlightedElements(@Nullable LineComponent previousLine) {
        var currentLine = getCurrentInsertionLine();

        if (previousLine != null && previousLine != currentLine) {
            previousLine.repaint();
        }

        if (currentLine != null) {
            currentLine.repaint();
        }
    }

    /** Null when {@code lc} shows no preview. */
    static @Nullable ShownPreview shownPreviewOn(LineComponent lc) {
        var current = hover;
        var element = previewElement;
        var layoutResult = lc.getLayoutResult();

        if (current == null || current.line() != lc || element == null || layoutResult == null) {
            return null;
        }

        if (lc.getScoreView().isInSelectMode() || !previewElementIsVisible) {
            return null;
        }

        return new ShownPreview(element, current, layoutResult);
    }

    public static void hidePreviewElement() {
        setPreviewElementVisible(false);

        // The visibility flag is part of the overlay's gate, so it has to be re-evaluated even
        // when nothing about the position changed.
        PreviewOverlayRegistry.previewDidChange();
    }

    static void clearPreviewElement() {
        updateOverlays(takeDown());
    }

    /** The element stays set. */
    private static OverlayUpdate takeDown() {
        var previousPreviewLine = getCurrentInsertionLine();
        hover = null;

        // The element that was the hover target is still painted red on the line it lives on,
        // and nothing is tracking it anymore to repaint it later.
        repaintHighlightedElements(previousPreviewLine);

        // Nothing is positioned to preview anymore, so it can no longer be visible;
        // this also clears the status bar's pitch/duration display.
        setPreviewElementVisible(false);

        // Unconditional: the mode-driven paths reach here with no preview line to clear, and the
        // overlay must still be taken down.
        return OverlayUpdate.RECORD;
    }

    static void setAltPressed(boolean pressed) {
        if (!pressed) {
            restorePreviewElement(currentMouseLine);
        }
    }

    /** Null if no preview element is active. */
    @Nullable
    static LineComponent getCurrentInsertionLine() {
        return hover == null ? null : hover.line();
    }

    /** Null when no line shows the preview element. */
    public static @Nullable PreviewHover hover() {
        return hover;
    }

    /** Null if the preview element's x-position does not match an existing element. */
    @Nullable
    public static ElementLocation getHoveredElementLocation() {
        var current = hover;

        if (current == null || !(current.slot() instanceof PreviewSlot.OnElement onElement)) {
            return null;
        }

        // Nothing replaces an existing element without a preview element, and a breath mark
        // never replaces one, so neither highlights one as a replacement target.
        var element = previewElement;

        if (element == null || element.getType().isBreathMark()) {
            return null;
        }

        // An element the preview element may not replace never shows the red replacement
        // highlight.
        var line = current.line().getLine();

        if (!line.canReplaceElementAt(onElement.elementIndex(), element.getType())) {
            return null;
        }

        return new ElementLocation(current.line().getLineIndex(), onElement.elementIndex());
    }

    static boolean hasPreviewElement(LineComponent lc) {
        return getCurrentInsertionLine() == lc;
    }

    static void trackMouse(LineComponent lc, MouseEvent e) {
        updateOverlays(placeAtMouse(lc, e));
    }

    private static OverlayUpdate placeAtMouse(LineComponent lc, MouseEvent e) {
        if (e.isAltDown()) {
            return takeDown();
        }

        if (!shouldHandlePreviewElement(lc)) {
            return OverlayUpdate.NONE;
        }

        PreviewCursorHider.cursorDidMove(e);

        // Convert the view-pixel event coordinates to staff spaces at this single choke point.
        // Both the real path (LineComponent.mouseMoved) and the synthetic path
        // (placeUnderPointer) funnel through here, so everything below works in staff
        // spaces and never sees the zoom factor again.
        var viewScale = lc.getViewScale();
        var mouseYSs = viewScale.toSs(new ViewPx(e.getY())).value();

        // Distance of the mouse from the middle staff line, the form the pitch grid is
        // addressed in.
        var mouseOffsetSs = mouseYSs - lc.getMiddleLineYSs();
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
                .previewSlotAt(viewScale.toSs(new ViewPx(e.getX())).value());
        }

        var xIndex = slot.index();
        var onElement = slot instanceof PreviewSlot.OnElement;

        // Suppress preview over the song's auto-maintained terminal (unless the
        // active preview element can legally replace it — exemption in isPositionBlockedByTerminal).
        if (isPositionBlockedByTerminal(line, xIndex, onElement)) {
            return takeDown();
        }

        var element = previewElement;

        // Hide the preview element at a gap slot where a one-element run of the preview element
        // may not be inserted — the rule every placement path shares, in
        // StaffElementRun.canInsertRunAt: the slot lands inside a pair, a breath mark would not
        // follow a duration element or would stand in front of another breath mark, or a
        // non-duration element would stand in front of a breath mark. Gated on the slot being
        // beside the elements, so a click directly on a head still takes the replacement path,
        // which canReplaceElementAt rules on below; only a plain gap-insert is blocked here.
        if (element != null && !onElement && !line.canInsertRunAt(xIndex, List.of(element))) {
            return takeDownIfOn(lc);
        }

        // A breath mark never replaces an existing element, and it is not placed where a
        // glissando reaches the slot. At any such position the ghost preview is hidden, and
        // handleClick ignores the click. The red "will be replaced" highlight is separately
        // suppressed for breath marks in getHoveredElementLocation, so the slot stays on the
        // element: a click reads it to tell a replacement from an insertion.
        var breathMarkBlocked = isBreathMarkInsertionBlocked(element, xIndex, line, onElement);

        // Some elements may never be replaced by clicking through them with another element —
        // a grace note, a key change, the barline a key change sits behind — and a barline may
        // not replace the first element of the song. Hide the ghost preview over them;
        // handleClick separately ignores the click.
        var replacementBlocked = onElement && element != null
            && !line.canReplaceElementAt(xIndex, element.getType());

        var candidate = new PreviewHover(lc, slot, staffPosition);
        var previous = hover;

        if (candidate.equals(previous)) {
            return OverlayUpdate.NONE;
        }

        // Split the hover's components by what they affect. The insertion index alone is
        // position: the glyphs the renderers would emit are identical, so the overlay only needs
        // a new translate. Everything else changes the drawn ink — the staff position flips the
        // stem direction and crosses the ledger-line threshold, and the hover flag changes what
        // is drawn at all — so the display list has to be rebuilt. Both are step functions, so
        // rebuilds stay rare even though the mouse moves continuously.
        var configurationChanged = previous == null
            || lc != previous.line()
            || !staffPosition.equals(previous.staffPosition())
            || onElement != previous.slot() instanceof PreviewSlot.OnElement;

        var previousPreviewLine = previous == null ? null : previous.line();
        hover = candidate;

        // Always show the ghost preview — even when hovering over an existing element head.
        // The preview shows the user what pitch/type will replace the existing element.
        // Exceptions: breath marks must follow a note or rest, and some elements may never be
        // replaced, so suppress the ghost in either case.
        setPreviewElementVisible(!breathMarkBlocked && !replacementBlocked);

        if (element != null) {
            // The grace-note paths read the hovered pitch from the preview element itself.
            moveToStaffPosition(element, staffPosition);
            graceEntry.previewDidChange();
            reportPlacedPreview();
        }

        repaintHighlightedElements(previousPreviewLine);

        return configurationChanged ? OverlayUpdate.RECORD : OverlayUpdate.MOVE;
    }

    private static OverlayUpdate takeDownIfOn(LineComponent lc) {
        return hasPreviewElement(lc) ? takeDown() : OverlayUpdate.NONE;
    }

    public static void handleClick(LineComponent lc) {
        if (isPreviewClickTarget(lc)) {
            EntryGesture.take();
        }

        PreviewElementInserter.handleClick(lc);
    }

    /**
     * @return {@code null} when the insertion may not go ahead
     */
    public static @Nullable AcceptedInsertion<NoteElement> acceptGraceNote(
        LineComponent lc, NoteElement previewNote) {

        return takingGesture(PreviewElementInserter.acceptGraceNote(lc, previewNote));
    }

    /**
     * For the host of the grace note that {@code graceInsertion} put on the line. Call it only while
     * {@link PreviewElementManager#isPreviewClickTarget} holds for {@code lc}.
     *
     * @return {@code null} when the line, or another line that the edit changes, has no room; the
     *     user has then seen the alert
     */
    public static @Nullable AcceptedInsertion<NoteElement> acceptHost(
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

    static void mouseEnteredLine(LineComponent lc) {
        currentMouseLine = lc;

        if (shouldHandlePreviewElement(lc)) {
            setPreviewElementVisible(true);
        }
    }

    static void mouseExitedLine(LineComponent lc) {
        currentMouseLine = null;
        takeDownIfOn(lc);
        hidePreviewElement();
    }

    static boolean isPositionBlockedByTerminal(Line line, int xIndex, boolean xMatchesElement) {
        var elementCount = line.elementCount();

        if (elementCount == 0) {
            return false;
        }

        var lastIdx = elementCount - 1;

        if (!line.isTerminalAt(lastIdx)) {
            return false;
        }

        if (xMatchesElement && xIndex == lastIdx) {
            // Mouse is directly on the terminal. Lift the block when the active preview
            // element can legally replace it; otherwise keep it blocked.
            var element = previewElement;

            if (element == null) {
                return true;
            }

            var terminalType = element.getType().terminalType();
            return terminalType == null || !line.getSong().canReplaceTerminal(terminalType);
        }

        // Mouse is at the append slot immediately after the terminal — always blocked.
        return xIndex == elementCount;
    }

    static boolean isBreathMarkInsertionBlocked(
        @Nullable StaffElement element, int xIndex, Line line, boolean overExistingElement
    ) {
        if (element == null || !element.getType().isBreathMark()) {
            return false;
        }

        return overExistingElement || !line.canLeadRunAt(xIndex) || line.hasGlissandoInto(xIndex);
    }

    static boolean shouldHandlePreviewElement(LineComponent lc) {
        if (previewElement == null) {
            return false;
        }

        var scoreView = lc.getScoreView();

        return scoreView.getMode() == Mode.EDIT && !PlaybackController.isPlaying();
    }

    /**
     * The preview element is not a hit region, so a competing click gesture asks here whether
     * the preview owns the click. {@link PreviewElementInserter#handleClick} may still decline
     * an owned click; the competing gesture must stand down either way. False for a point outside
     * {@link StaffPosition#MIN} to {@link StaffPosition#MAX}.
     */
    public static boolean isPreviewClickTarget(LineComponent lc) {
        return shouldHandlePreviewElement(lc) && hasPreviewElement(lc);
    }

    public static void restorePreviewElement(@Nullable LineComponent lc) {
        updateOverlays(placeUnderPointer(lc));
    }

    private static OverlayUpdate placeUnderPointer(@Nullable LineComponent lc) {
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

        if (lc.refusesPreviewAt(mousePosViewPx)) {
            return takeDown();
        }

        // Drop the hover so that placeAtMouse recomputes it: its early-return guard would otherwise
        // skip the recomputation when the mouse position is unchanged but the underlying notes
        // have moved (e.g., after a drag finalizes a pitch change). The line the old hover held
        // is repainted when it is another line, as placeAtMouse does when the pointer crosses lines.
        var previousPreviewLine = getCurrentInsertionLine();
        hover = null;

        if (previousPreviewLine != null && previousPreviewLine != lc) {
            previousPreviewLine.repaint();
        }

        var syntheticEvent = new MouseEvent(
            lc, MouseEvent.MOUSE_MOVED,
            System.currentTimeMillis(), 0,
            mousePosViewPx.x, mousePosViewPx.y, 0, false
        );
        var update = placeAtMouse(lc, syntheticEvent);

        // placeAtMouse can take down only a preview that is shown, and the hover is already dropped
        // above, so at a refused place the visibility and the status bar would keep the old preview.
        return hover == null ? takeDown() : update;
    }

    /**
     * Only a note has a staff position; any other element is left as it is.
     *
     * @param element on no line
     */
    private static void moveToStaffPosition(StaffElement element, StaffPosition staffPosition) {
        if (element instanceof NoteElement note) {
            ElementWrite.writeDetached(note, new ElementWrite.SetStaffPosition(staffPosition));
        }
    }
}
