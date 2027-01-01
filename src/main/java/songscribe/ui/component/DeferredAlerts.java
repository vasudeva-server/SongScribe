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

package songscribe.ui.component;

import java.awt.AWTEvent;
import java.awt.Toolkit;
import java.awt.event.AWTEventListener;
import java.awt.event.MouseEvent;
import java.util.ArrayDeque;
import java.util.Deque;
import javax.swing.SwingUtilities;

/**
 * The alerts about the score that must wait. A modal alert runs the event loop, so it must not open
 * inside the delivery of a notification, while the code that made an edit has not yet put its own state
 * back.
 *
 * <p>The alerts show in the order that they were given, one after another and never one on top of
 * another. An open lyric editor stays open under them.
 *
 * <p>EDT only.
 */
public final class DeferredAlerts {

    private final ScoreView score;
    private final Deque<Runnable> waiting = new ArrayDeque<>();
    private boolean isPressHeld = false;
    private boolean isShowing = false;

    DeferredAlerts(ScoreView score) {
        this.score = score;
    }

    /**
     * @param alert shows one modal alert, after the current event at the earliest
     */
    public void show(Runnable alert) {
        waiting.add(alert);
        SwingUtilities.invokeLater(this::showWaiting);
    }

    /**
     * Holds every alert until the release of the mouse button. Call it on a press that can bring an
     * alert, before anything that the press does: a modal alert that opens before the release takes the
     * release from the component that was pressed, so a row of the Messages panel would not act and a
     * drag of a note would stay open.
     */
    void waitForRelease() {
        if (isPressHeld) {
            return;
        }

        isPressHeld = true;
        var toolkit = Toolkit.getDefaultToolkit();

        toolkit.addAWTEventListener(new AWTEventListener() {
            @Override
            public void eventDispatched(AWTEvent event) {
                if (event.getID() != MouseEvent.MOUSE_RELEASED) {
                    return;
                }

                toolkit.removeAWTEventListener(this);
                isPressHeld = false;

                // The toolkit calls this listener before the component handles the release.
                SwingUtilities.invokeLater(DeferredAlerts.this::showWaiting);
            }
        }, AWTEvent.MOUSE_EVENT_MASK);
    }

    private void showWaiting() {
        // An open alert runs the event loop, which can call this again. The call that shows the alert
        // then goes on to the ones that wait.
        if (isShowing) {
            return;
        }

        isShowing = true;

        try {
            while (!isPressHeld && !waiting.isEmpty()) {
                showOverEditor(waiting.removeFirst());
            }
        } finally {
            isShowing = false;
        }
    }

    private void showOverEditor(Runnable alert) {
        var editor = score.getActiveLyricEditor();

        if (editor == null) {
            alert.run();
        } else {
            editor.runWithAlerts(alert);
        }
    }
}
