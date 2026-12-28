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
package songscribe.ui;

import songscribe.message.MessageCenter;
import songscribe.message.notification.DialogVisibilityDidChangeNotification;
import songscribe.message.notification.DialogVisibilityDidChangeNotification.Dialogs;
import songscribe.ui.dialog.BaseDialog;

/**
 * The count of the modal windows that are up: each {@link BaseDialog} and each alert of
 * {@link OptionDialogs}. It posts {@link DialogVisibilityDidChangeNotification} when the first one
 * opens and when the last one closes. The count is of the process, because a modal window blocks
 * the whole application and an alert can show before there is a main window. Use it on the event
 * thread only.
 */
public final class VisibleDialogs {

    private static final VisibleDialogs INSTANCE = new VisibleDialogs();

    private int count = 0;

    private VisibleDialogs() {}

    /**
     * @return whether a modal window is up
     */
    public static boolean any() {
        return INSTANCE.count > 0;
    }

    public static Membership newMembership() {
        return INSTANCE.new Membership();
    }

    /** The place of one modal window in the count. */
    public final class Membership {

        private boolean isOpen = false;

        private Membership() {}

        /**
         * Call it before the window is made visible: the window blocks in that call, and the
         * actions that open a dialog must be disabled by then. A membership that is already open
         * is left as it is.
         *
         * @effects posts {@link DialogVisibilityDidChangeNotification} with
         *     {@link Dialogs#ON_SCREEN} when {@link #any()} was false, and nothing otherwise.
         *     {@link #any()} already gives the new answer when a handler receives the notification
         */
        public void open() {
            if (isOpen) {
                return;
            }

            isOpen = true;
            count++;

            if (count == 1) {
                MessageCenter.post(new DialogVisibilityDidChangeNotification(Dialogs.ON_SCREEN));
            }
        }

        /**
         * Call it only after the window is disposed: a handler of the notification reads it as the
         * dialog being gone. A membership that is not open is left as it is.
         *
         * @effects posts {@link DialogVisibilityDidChangeNotification} with
         *     {@link Dialogs#NONE_ON_SCREEN} when {@link #any()} becomes false, and nothing
         *     otherwise. {@link #any()} already gives the new answer when a handler receives the
         *     notification
         */
        public void close() {
            if (!isOpen) {
                return;
            }

            isOpen = false;
            count--;

            if (count == 0) {
                MessageCenter.post(new DialogVisibilityDidChangeNotification(Dialogs.NONE_ON_SCREEN));
            }
        }
    }
}
