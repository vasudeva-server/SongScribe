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
 * it entered. A first press anywhere else in the application, or the loss of the front by a window,
 * ends the gesture. Each click belongs to the interaction that its press belonged to. Event thread
 * only.
 */
public final class EntryGesture {

    /** The interaction that a press on a line, and so the click that follows it, belongs to. */
    public enum Owner {

        /** The press places a grace note, or is refused as one. */
        GRACE_NOTE,

        /** The press is for the host of a grace note that waits for one. */
        HOST,

        /** The press is for a pending placement. */
        PLACEMENT,

        ORDINARY
    }

    private static boolean taken = false;

    private static Owner owner = Owner.ORDINARY;

    private EntryGesture() {
    }

    /**
     * Call once per process, before the main window shows. Without it, the later clicks of each
     * double-click after an entry do nothing.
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

    /**
     * The owner stays, because the application can go to the background between a press and its
     * click.
     */
    private static void begin() {
        taken = false;
    }

    /** Call for each press that a line handles, whatever its click count. */
    static void setOwner(Owner newOwner) {
        owner = newOwner;
    }

    static Owner owner() {
        return owner;
    }

    /** Call before the edit, because an alert of the edit handles events while it is open. */
    public static void take() {
        taken = true;
    }

    static boolean isTaken() {
        return taken;
    }
}
