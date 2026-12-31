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

import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;
import songscribe.message.notification.DialogVisibilityDidChangeNotification.Dialogs;
import songscribe.ui.dialog.BaseDialog;
import songscribe.ui.dialog.PrintingWindow;

/**
 * The count of the modal windows that are up: each {@link BaseDialog}, each alert of
 * {@link OptionDialogs} and the {@link PrintingWindow}. The count is of the process, because a modal
 * window blocks the whole application and an alert can show before there is a main window. Use it on
 * the event thread only.
 */
public final class VisibleDialogs {

    private static final VisibleDialogs INSTANCE = new VisibleDialogs();

    private int count = 0;

    private final ValueProperty<Dialogs> dialogs = new ValueProperty<>(Dialogs.NONE_ON_SCREEN);

    private VisibleDialogs() {}

    /**
     * @return whether a modal window is up
     */
    public static boolean any() {
        return INSTANCE.count > 0;
    }

    /** It already agrees with {@link #any()} when an observer of it runs. */
    public static ObservableValue<Dialogs> dialogs() {
        return INSTANCE.dialogs;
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
         * @effects {@link #dialogs()} changes to {@link Dialogs#ON_SCREEN} when {@link #any()}
         *     was false, and does not change otherwise
         */
        public void open() {
            if (isOpen) {
                return;
            }

            isOpen = true;
            count++;
            dialogs.set(Dialogs.ON_SCREEN);
        }

        /**
         * Call it only after the window is disposed: an observer of {@link #dialogs()} reads the
         * change as the dialog being gone. A membership that is not open is left as it is.
         *
         * @effects {@link #dialogs()} changes to {@link Dialogs#NONE_ON_SCREEN} when
         *     {@link #any()} becomes false, and does not change otherwise
         */
        public void close() {
            if (!isOpen) {
                return;
            }

            isOpen = false;
            count--;

            if (count == 0) {
                dialogs.set(Dialogs.NONE_ON_SCREEN);
            }
        }
    }
}
