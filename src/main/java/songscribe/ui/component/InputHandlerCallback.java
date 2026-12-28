/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.ui.component;

import java.awt.Point;
import java.awt.event.MouseWheelEvent;

import songscribe.ui.Mode;
import songscribe.ui.ViewScale;
import songscribe.ui.component.score.PreviewElementManager;
import songscribe.ui.selection.SelectionCoordinator;

/**
 * What the handling of input on the score asks of the score's view.
 */
public interface InputHandlerCallback {

    PreviewElementManager getPreviewManager();

    void repaint();

    Mode getMode();

    boolean isInSelectMode();

    ScoreViewController getController();

    SelectionCoordinator getSelectionCoordinator();

    void selectionChanged();

    /**
     * A press on the score always gives the score focus, so callers do this before any mode or
     * state guard: otherwise score key bindings would be typed into the lyric editor.
     */
    void takeFocus();

    /**
     * Does nothing when no placement is in progress and the view is not in select mode. Leaves
     * focus alone.
     */
    void cancelPlacementAndDeselect();

    /** Clears the selection whether or not the score holds focus. */
    void clearSelection();

    /**
     * The caller must have a range selected. The anchor of the range stays.
     *
     * @param targetIndex the index of an element of the range's line, which can be the song's
     *                    terminal
     */
    void extendSelectionTo(int targetIndex);

    /**
     * Does nothing unless the selection has a note whose lyric it edits, as
     * {@link SelectionCoordinator#getSelectedSyllableHolder} states.
     */
    void editLyricOnSelection();

    /**
     * The point of the score at {@code viewPoint}, which is in the score view's coordinates, stays
     * in place, as far as the edges of the page permit.
     *
     * @param preciseWheelRotation its unit and its sign are those of
     *     {@link ViewScale.ZoomPercent#scaledByWheel}
     */
    void zoomByWheel(double preciseWheelRotation, Point viewPoint);

    /**
     * A {@code MouseWheelListener} on this view makes AWT stop its ancestor search here instead
     * of reaching the {@code JScrollPane}, so ordinary scrolling needs this forward.
     */
    void forwardWheelScroll(MouseWheelEvent e);
}
