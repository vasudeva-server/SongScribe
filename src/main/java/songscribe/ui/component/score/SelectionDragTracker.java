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

/**
 * Cleans up after a rubber-band drag that Swing failed to finish.
 * <p>
 * During a fast drag Swing sometimes never delivers mouseReleased to the {@link LineComponent}
 * that clears the rectangle, so a global AWT listener catches the release wherever it lands.
 * It never changes the selection.
 */
final class SelectionDragTracker {

    private final LineSelectionHandler selectionHandler;

    private final AWTEventListener globalMouseReleasedListener = event -> {
        if (event instanceof MouseEvent me && me.getID() == MouseEvent.MOUSE_RELEASED) {
            endDrag();
        }
    };

    SelectionDragTracker(LineSelectionHandler selectionHandler) {
        this.selectionHandler = selectionHandler;
    }

    private void endDrag() {
        selectionHandler.handleRelease();
        Toolkit.getDefaultToolkit().removeAWTEventListener(globalMouseReleasedListener);
    }

    void dragDidStart() {
        Toolkit.getDefaultToolkit().addAWTEventListener(
            globalMouseReleasedListener, AWTEvent.MOUSE_EVENT_MASK
        );
    }
}
