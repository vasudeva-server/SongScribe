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

import java.awt.Frame;
import java.awt.MouseInfo;
import java.awt.Point;
import java.awt.Window;
import java.util.Arrays;
import javax.swing.JFrame;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.ui.UIUtils;
import songscribe.ui.component.ScoreView;

/**
 * Where the pointer is on a score view. Each answer is null outside the visible part of the view,
 * under a component or a window of the application that covers the view, and when the main window
 * is minimized. They differ in the windows of other applications.
 */
public enum PointerLookup {

    /** Also null under a window of another application. */
    BLOCKED_BY_ANY_WINDOW {
        @Override
        @Nullable Point positionIn(ScoreView scoreView) {
            return scoreView.getMousePosition();
        }
    },

    /**
     * Sees no window of another application. For the moment after a window of the application
     * closed, or after the application came back: macOS can then still name a window that is gone
     * as the one under the pointer, and {@link #BLOCKED_BY_ANY_WINDOW} answers null.
     */
    BLOCKED_BY_APP_WINDOWS {
        // Not getMousePosition(): it asks AppKit for the topmost window, and AppKit orders a
        // closed window out later than Java disposes it.
        @Override
        @Nullable Point positionIn(ScoreView scoreView) {
            // A view with no showing window includes every view in a process with no display,
            // where the question for the pointer position throws.
            if (!(SwingUtilities.getWindowAncestor(scoreView) instanceof JFrame frame)
                || !frame.isShowing()
                || (frame.getExtendedState() & Frame.ICONIFIED) != 0) {

                return null;
            }

            var pointerInfo = MouseInfo.getPointerInfo();

            if (pointerInfo == null) {
                return null;
            }

            var pointerOnScreen = pointerInfo.getLocation();

            if (isUnderAnotherWindow(frame, pointerOnScreen)) {
                return null;
            }

            var component = UIUtils.deepestComponentAtScreenPoint(frame.getRootPane(), pointerOnScreen);

            if (component == null || !SwingUtilities.isDescendingFrom(component, scoreView)) {
                return null;
            }

            var pointerInViewPx = new Point(pointerOnScreen);
            SwingUtilities.convertPointFromScreen(pointerInViewPx, scoreView);

            return pointerInViewPx;
        }
    };

    /** @return the position in the coordinates of {@code scoreView}, or null as the type states */
    abstract @Nullable Point positionIn(ScoreView scoreView);

    private static boolean isUnderAnotherWindow(Window mainWindow, Point pointerOnScreen) {
        return Arrays.stream(Window.getWindows())
            .anyMatch(window -> window != mainWindow
                && window.isShowing()
                && window.getBounds().contains(pointerOnScreen));
    }
}
