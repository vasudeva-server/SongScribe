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
import java.awt.Window;
import java.awt.event.MouseWheelEvent;

import org.jspecify.annotations.Nullable;

import songscribe.ui.Mode;
import songscribe.ui.selection.SelectionCoordinator;

/**
 * Callback interface for ScoreInputHandler to communicate with ScoreView.
 */
public interface InputHandlerCallback {

    void repaint();

    Mode getMode();

    boolean isInSelectMode();

    ScoreViewController getController();

    @Nullable Window getWindow();

    SelectionCoordinator getSelectionCoordinator();

    void selectionChanged();

    /**
     * A press on the score always gives the score focus, so callers do this before any mode or
     * state guard: otherwise score key bindings would be typed into the lyric editor.
     */
    void takeFocus();

    /**
     * Cancels a pending insertion-point placement and clears the selection. Does nothing when no
     * placement is in progress and the view is not in select mode. Leaves focus alone.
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
     * Negative {@code preciseWheelRotation} zooms in, positive zooms out.
     */
    void zoomByWheel(double preciseWheelRotation, Point viewPoint);

    /**
     * A {@code MouseWheelListener} on this view makes AWT stop its ancestor search here instead
     * of reaching the {@code JScrollPane}, so ordinary scrolling needs this forward.
     */
    void forwardWheelScroll(MouseWheelEvent e);
}
