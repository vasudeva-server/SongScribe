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
import java.awt.event.MouseEvent;
import java.awt.event.WindowEvent;

import songscribe.ui.UIUtils;

/**
 * The clicks at one place that the toolkit counts as one gesture. Once the first click makes an
 * entry, the later ones do nothing, so a double-click never enters twice or opens an editor on what
 * it entered. The next first press of the left button anywhere in the application, or the loss of the
 * front by a window, ends the gesture. Event thread only.
 */
public final class EntryGesture {

    private static boolean taken = false;

    private EntryGesture() {
    }

    /**
     * Call once per process, before the main window shows. Without it, after the first entry, the
     * later clicks of every double-click do nothing.
     */
    public static void install() {
        // Component.dispatchEvent calls this listener before the component handles the event, so a
        // press that starts a gesture finds the previous one ended.
        Toolkit.getDefaultToolkit().addAWTEventListener(
            EntryGesture::beginIfPreviousEnds, AWTEvent.MOUSE_EVENT_MASK | AWTEvent.WINDOW_EVENT_MASK);
    }

    private static void beginIfPreviousEnds(AWTEvent event) {
        var isFirstPress = event instanceof MouseEvent mouseEvent
            && mouseEvent.getID() == MouseEvent.MOUSE_PRESSED
            && UIUtils.isLeftButton(mouseEvent)
            && mouseEvent.getClickCount() == 1;

        // The first press of a double-click can go to a window that Java does not see: one of
        // another application, or a native file dialog.
        if (isFirstPress || event.getID() == WindowEvent.WINDOW_DEACTIVATED) {
            begin();
        }
    }

    private static void begin() {
        taken = false;
    }

    /**
     * Call when a click makes an entry, and before the edit. An alert of the edit takes the front,
     * which ends the gesture, so a call after the edit would make the clicks that follow the alert
     * do nothing.
     */
    public static void take() {
        taken = true;
    }

    static boolean swallows(MouseEvent e) {
        return e.getClickCount() > 1 && taken;
    }
}
