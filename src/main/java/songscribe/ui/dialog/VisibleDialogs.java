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
package songscribe.ui.dialog;

import songscribe.message.MessageCenter;
import songscribe.message.notification.DialogVisibilityDidChangeNotification;
import songscribe.message.notification.DialogVisibilityDidChangeNotification.Dialogs;

/**
 * The count of the dialogs that are on screen. It posts
 * {@link DialogVisibilityDidChangeNotification} when the first one appears and when the last one
 * goes.
 */
public final class VisibleDialogs {

    private int count = 0;

    /**
     * @return whether more dialogs have been {@linkplain #shown() shown} than
     *     {@linkplain #hidden() hidden}
     */
    public boolean any() {
        return count > 0;
    }

    /**
     * Call it once for a dialog, before its window is made visible: a modal window blocks in that
     * call, and the actions that open a dialog must be disabled by then.
     *
     * @effects posts {@link DialogVisibilityDidChangeNotification} with
     *     {@link Dialogs#ON_SCREEN} when {@link #any()} was false, and nothing otherwise
     */
    void shown() {
        count++;

        if (count == 1) {
            MessageCenter.post(new DialogVisibilityDidChangeNotification(Dialogs.ON_SCREEN));
        }
    }

    /**
     * Call it once for each {@link #shown()}, and only after the window is disposed: a handler of
     * the notification reads it as the dialog being gone.
     *
     * @effects posts {@link DialogVisibilityDidChangeNotification} with
     *     {@link Dialogs#NONE_ON_SCREEN} when {@link #any()} becomes false, and nothing otherwise
     */
    void hidden() {
        count--;

        if (count == 0) {
            MessageCenter.post(new DialogVisibilityDidChangeNotification(Dialogs.NONE_ON_SCREEN));
        }
    }
}
