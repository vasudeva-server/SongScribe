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

import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseEvent;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.ProvisionalPitchShift;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.ViewPx;
import songscribe.engraving.Staff;
import songscribe.hit.HitTarget;
import songscribe.ui.UIUtils;
import songscribe.ui.playback.NoteFeedback;

/**
 * Handles the pitch drag of a note head in SELECT mode, for every line of the score, so at most one
 * drag is open. A dragged note adopts whatever the song's chain walk decides is in force at the
 * staff position it lands on, once the drag ends.
 */
public final class NoteDragHandler {

    /** Null when there is no drag. */
    private @Nullable Drag drag = null;

    private final AWTEventListener lostReleaseListener = this::endIfReleaseWasLost;

    /** What the press that began a drag did to the selection. */
    private enum PressSelection {
        KEPT_RANGE,
        SELECTED_NOTE
    }

    /**
     * What the press that began a drag took hold of.
     *
     * @param elementIndex the index of the grabbed note in the line of {@code lineComponent}
     */
    private record Grab(LineComponent lineComponent, int elementIndex, PressSelection pressSelection) {}

    /** One drag, from the press that the handler accepts to its end. */
    private static final class Drag {

        private final Grab grab;
        private final Line line;
        private final int originalStaffPositionSp;

        /**
         * Screen-absolute, so an in-drag layout reflow cannot perturb the mouse to staff-position
         * mapping.
         */
        private final int pressScreenYViewPx;

        private final ProvisionalPitchShift shift;

        /**
         * Non-empty only for a group formed across a cross-line tie.
         */
        private final List<LineComponent> foreignLineComponents;

        private int reachedStaffPositionSp;
        private boolean moved = false;

        private Drag(Grab grab, MouseEvent press, ProvisionalPitchShift shift) {
            this.grab = grab;
            this.shift = shift;
            var lineComponent = grab.lineComponent();
            line = lineComponent.getLine();
            originalStaffPositionSp = line.noteAt(grab.elementIndex()).getStaffPosition().value();
            reachedStaffPositionSp = originalStaffPositionSp;
            pressScreenYViewPx = press.getYOnScreen();

            var scoreView = lineComponent.getScoreView();

            //noinspection ObjectEquality
            foreignLineComponents = shift.lines().stream()
                .filter(shiftedLine -> shiftedLine != line)
                .map(scoreView::requireLineComponent)
                .toList();
        }

        private void follow(MouseEvent e) {
            // Track mouse movement in screen-absolute pixels. Using a screen-Y delta instead of
            // a component-local coordinate decouples the drag from any layout reflow — neither
            // a change to aboveStaffSs (which shifts the staff within the line component) nor
            // a reposition of the line component within its parent can perturb the mapping.
            var deltaYViewPx = e.getYOnScreen() - pressScreenYViewPx;
            // The screen-Y delta is in view pixels; the view scale folds the zoom factor and the
            // fixed document scale into a single conversion, so a drag tracks on-screen motion 1:1.
            var deltaYSs = grab.lineComponent().getViewScale().toSs(new ViewPx(deltaYViewPx)).value();
            // A count of half spaces travelled, not a position: the mouse has moved this far from
            // where it was pressed, which says nothing about where on the grid that lands. What
            // bounds the travel is the group's own room to move, and the shift's clamp is what
            // knows it.
            var clampedDeltaSp = shift.clamp(Staff.ssToHalfSpaces(deltaYSs));
            var newStaffPositionSp = originalStaffPositionSp + clampedDeltaSp;

            if (newStaffPositionSp == reachedStaffPositionSp) {
                return;
            }

            shift.moveBy(clampedDeltaSp);
            reachedStaffPositionSp = newStaffPositionSp;
            moved = true;

            invalidateLines();
        }

        /**
         * The partner line's tie geometry lives in its cached {@code LayoutResult}; repainting alone
         * would draw the tie from the stale curve, so its layout must be recomputed.
         */
        private void invalidateLines() {
            grab.lineComponent().invalidateLayout();

            for (var lineComponent : foreignLineComponents) {
                lineComponent.invalidateLayout();
            }
        }

        private void finish() {
            if (moved) {
                // The staff positions moved live during the drag and nothing else changed: commit
                // records the moves, and the song decides the accidentals then — one bracket, one
                // undo step.
                shift.commit();

                // Nothing sounds during the live drag itself; the grabbed note is played only now,
                // once the song's chain walk run by commit has decided what it sounds.
                NoteFeedback.SELECTED.play(line.noteAt(grab.elementIndex()));
            } else if (grab.pressSelection() == PressSelection.KEPT_RANGE) {
                // Click without drag on a preserved selection — collapse to the clicked note.
                // Use selectElementAtIndex (not selectAndPlayElement) so we don't re-play the note
                // that was already played on press.
                grab.lineComponent().getSelectionHandler().selectElementAtIndex(grab.elementIndex());
            }
        }
    }

    public boolean isDragActive() {
        return drag != null;
    }

    /**
     * @return {@code null} when no drag is active.
     */
    @Nullable
    Integer getDragElementIndex() {
        return drag == null ? null : drag.grab.elementIndex();
    }

    /**
     * A lyric outranks an element, so a press on lyric text is declined and text drawn over an
     * element's rectangle cannot start a pitch drag.
     * <p>
     * The score does not play when this is called.
     *
     * @param lineComponent the component that was pressed
     */
    boolean handlePress(LineComponent lineComponent, MouseEvent e, @Nullable HitTarget hitTarget) {
        var scoreView = lineComponent.getScoreView();

        if (!scoreView.isInSelectMode()) {
            return false;
        }

        if (e.isShiftDown()) {
            return false;
        }

        var line = lineComponent.getLine();
        var hitIndex = LineComponent.elementIndexOf(hitTarget, line);

        if (hitIndex == null) {
            return false;
        }

        if (!(line.getElement(hitIndex) instanceof NoteElement)) {
            return false;
        }

        var coordinator = scoreView.getSelectionCoordinator();
        var range = coordinator.getRange();
        var selectionHandler = lineComponent.getSelectionHandler();

        ElementRange dragRange;
        PressSelection pressSelection;

        if (range != null && coordinator.isElementSelected(hitIndex, line)) {
            // The existing range is kept so the drag group spans all originally-selected notes
            // even after a collapse on release.
            dragRange = range.range();
            selectionHandler.playSelectionFeedback(hitIndex);
            pressSelection = PressSelection.KEPT_RANGE;
        } else {
            dragRange = ElementRange.single(hitIndex);
            selectionHandler.selectAndPlayElement(hitIndex);
            pressSelection = PressSelection.SELECTED_NOTE;
        }

        // The range always holds the pressed note, so the list is never empty.
        var shift = ProvisionalPitchShift.of(line.notesIn(dragRange));
        drag = new Drag(new Grab(lineComponent, hitIndex, pressSelection), e, shift);

        // Swing can fail to deliver the release to the line. Component.dispatchEvent calls this
        // listener before the component handles the event, so the next press finds the drag ended.
        Toolkit.getDefaultToolkit().addAWTEventListener(
            lostReleaseListener, AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);

        PreviewElementManager.clearPreviewElement();

        return true;
    }

    void handleDrag(MouseEvent e) {
        if (drag != null) {
            drag.follow(e);
        }
    }

    private void endIfReleaseWasLost(AWTEvent event) {
        if (!(event instanceof MouseEvent mouseEvent)) {
            return;
        }

        var id = mouseEvent.getID();
        var isLeftPress = id == MouseEvent.MOUSE_PRESSED && UIUtils.isLeftButton(mouseEvent);

        // Java sends a move, and not a drag, only when no button is down.
        if (isLeftPress || id == MouseEvent.MOUSE_MOVED) {
            end();
        }
    }

    /**
     * Records the move as one undo step. Until then the notes stand at positions that undo does not
     * know about.
     */
    public void end() {
        if (drag == null) {
            return;
        }

        // The drag closes before the commit, because an alert during the commit handles events, and
        // a command is refused while a drag is open.
        var endedDrag = drag;
        drag = null;
        Toolkit.getDefaultToolkit().removeAWTEventListener(lostReleaseListener);

        endedDrag.finish();

        PreviewElementManager.restorePreviewElement(endedDrag.grab.lineComponent());
    }
}
