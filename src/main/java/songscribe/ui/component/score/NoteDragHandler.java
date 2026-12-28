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

import songscribe.dom.NoteElement;
import songscribe.dom.ProvisionalPitchShift;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.ViewPx;
import songscribe.engraving.Staff;
import songscribe.hit.HitTarget;
import songscribe.ui.UIUtils;
import songscribe.ui.playback.NoteFeedback;

/**
 * The pitch drag of a note head in SELECT mode. One instance serves every line of the score, so at
 * most one drag is open.
 *
 * <p>While a drag is open the notes stand at positions that undo does not know about, so no command
 * may act until {@link #end}.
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

    /** What the press that began a drag took hold of. */
    private record Grab(LineComponent lineComponent, NoteElement note, PressSelection pressSelection) {}

    /** One drag, from the press that the handler accepts to its end. */
    private static final class Drag {

        private final Grab grab;
        /**
         * Screen-absolute, so an in-drag layout reflow cannot perturb the mouse to staff-position
         * mapping.
         */
        private final int pressScreenYViewPx;

        private final ProvisionalPitchShift shift;

        private final List<LineComponent> lineComponents;

        private boolean moved = false;

        private Drag(Grab grab, MouseEvent press, ProvisionalPitchShift shift) {
            this.grab = grab;
            this.shift = shift;
            pressScreenYViewPx = press.getYOnScreen();

            var scoreView = grab.lineComponent().getScoreView();
            lineComponents = shift.lines().stream()
                .map(scoreView::requireLineComponent)
                .toList();
        }

        private void follow(MouseEvent e) {
            var deltaYViewPx = e.getYOnScreen() - pressScreenYViewPx;
            var deltaYSs = grab.lineComponent().getViewScale().toSs(new ViewPx(deltaYViewPx)).value();
            // A count of half spaces travelled, not a position: the mouse has moved this far from
            // where it was pressed, which says nothing about where on the grid that lands.
            if (!shift.moveBy(Staff.ssToHalfSpaces(deltaYSs))) {
                return;
            }

            moved = true;

            invalidateLines();
        }

        /**
         * The partner line's tie geometry lives in its cached {@code LayoutResult}; repainting alone
         * would draw the tie from the stale curve, so its layout must be recomputed.
         */
        private void invalidateLines() {
            for (var lineComponent : lineComponents) {
                lineComponent.invalidateLayout();
            }
        }

        private void finish() {
            if (moved) {
                shift.commit();

                // Played only after the commit, which decides what the note sounds.
                NoteFeedback.SELECTED.play(grab.note());
            } else if (grab.pressSelection() == PressSelection.KEPT_RANGE) {
                // Not selectAndPlayElement: the press already played the note.
                var lineComponent = grab.lineComponent();
                var noteIndex = lineComponent.getLine().getElementIndex(grab.note());
                lineComponent.getSelectionHandler().selectElementAtIndex(noteIndex);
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
    NoteElement getDragNote() {
        return drag == null ? null : drag.grab.note();
    }

    /**
     * The score must not be playing.
     *
     * @return whether a drag opened; when false, nothing changed
     */
    boolean handlePress(LineComponent lineComponent, MouseEvent e, @Nullable HitTarget hitTarget) {
        var scoreView = lineComponent.getScoreView();

        if (!scoreView.isInSelectMode()) {
            return false;
        }

        if (e.isShiftDown()) {
            return false;
        }

        if (!(hitTarget instanceof HitTarget.Element(NoteElement note))) {
            return false;
        }

        var line = lineComponent.getLine();
        var hitIndex = line.getElementIndex(note);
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
        drag = new Drag(new Grab(lineComponent, note, pressSelection), e, shift);

        // Swing can fail to deliver the release to the line. Component.dispatchEvent calls this
        // listener before the component handles the event, so the next press finds the drag ended.
        Toolkit.getDefaultToolkit().addAWTEventListener(
            lostReleaseListener, AWTEvent.MOUSE_EVENT_MASK | AWTEvent.MOUSE_MOTION_EVENT_MASK);

        return true;
    }

    boolean handleDrag(MouseEvent e) {
        if (drag == null) {
            return false;
        }

        drag.follow(e);
        return true;
    }

    private void endIfReleaseWasLost(AWTEvent event) {
        var mouseEvent = (MouseEvent) event;
        var id = mouseEvent.getID();
        var isLeftPress = id == MouseEvent.MOUSE_PRESSED && UIUtils.isLeftButton(mouseEvent);

        // Java sends a move, and not a drag, only when no button is down.
        if (isLeftPress || id == MouseEvent.MOUSE_MOVED) {
            end();
        }
    }

    /**
     * @effects Closes the open drag, if there is one. A move is recorded as
     *     {@link ProvisionalPitchShift#commit} states, which can delete the dragged note from its
     *     line.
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
    }
}
