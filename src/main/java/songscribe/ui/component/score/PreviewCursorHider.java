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
import java.time.Duration;

import com.formdev.flatlaf.util.SystemInfo;
import org.jspecify.annotations.Nullable;

import songscribe.ui.platform.mac.MacCursor;
import songscribe.util.Debounce;

/**
 * Takes the system cursor away once the pointer has settled over the hover preview, and gives it
 * back the instant the pointer moves again. Driven from the mouse alone: a tool change or song
 * edit rebuilds the preview without the pointer having moved and is not to change the cursor.
 */
final class PreviewCursorHider {

    /**
     * Long enough that the arrow stays available while the mouse is in motion, short enough that
     * it is gone by the time the user looks at the ghost they are about to place.
     */
    private static final Duration CURSOR_HIDE_DWELL = Duration.ofMillis(100);

    /**
     * Bounds how late the hide can be: {@link #CURSOR_HIDE_DWELL} plus this.
     */
    private static final Debounce.PollInterval CURSOR_HIDE_POLL =
        new Debounce.PollInterval(Duration.ofMillis(25));

    private final Debounce cursorHideDwell;

    /** Null before the first position is seen. */
    private @Nullable Point lastPointerOnScreen = null;

    private final PreviewElementOverlay previewOverlay;

    PreviewCursorHider(PreviewElementOverlay previewOverlay) {
        this.previewOverlay = previewOverlay;
        cursorHideDwell = Debounce.polling(CURSOR_HIDE_DWELL, CURSOR_HIDE_POLL, this::hideCursorOverPreview);
    }

    /**
     * Report every position at which the pointer is seen, also one that places no preview. After a
     * skipped one, a return to the last reported position reads as no move.
     * <p>
     * Screen rather than component coordinates, so that a move that scrolls the score under a
     * stationary pointer still reads as "not a move".
     */
    void cursorDidMove(Point pointerOnScreen) {
        // The same position is not a move: a preview placed under a resting pointer reports it
        // again, and AWT re-delivers real moves. Either would bring the cursor back and re-arm
        // the dwell.
        if (pointerOnScreen.equals(lastPointerOnScreen)) {
            return;
        }

        lastPointerOnScreen = new Point(pointerOnScreen);
        previewOverlay.setHidesCursor(false);
        cursorHideDwell.trigger();
    }

    private void hideCursorOverPreview() {
        // A preview can be taken down while the deadline is pending, and the cursor would
        // otherwise stay hidden until the next mouse move.
        if (!previewOverlay.isVisible()) {
            return;
        }

        previewOverlay.setHidesCursor(true);

        // The Swing-level hide above is what every other platform acts on, but macOS applies a
        // cursor change only in a cursor-update context, so one made while the pointer is standing
        // still — which a dwell-driven hide always is — never reaches the screen. Ask AppKit
        // directly instead; it also restores the pointer on the next movement by itself, which is
        // the same rule cursorDidMove applies on the Swing side.
        if (SystemInfo.isMacOS) {
            MacCursor.hideUntilMouseMoves();
        }
    }
}
