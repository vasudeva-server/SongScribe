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

package songscribe.message.notification;

/** Whether any dialog that extends {@code BaseDialog} is on screen has changed. */
public final class DialogVisibilityDidChangeNotification extends CommandAvailabilityDidChangeNotification {

    /** Whether any dialog that extends {@code BaseDialog} is on screen. */
    public enum Dialogs {
        /** The first dialog is opening; its window is not up yet. */
        ON_SCREEN,

        /** The window of the last dialog is gone. */
        NONE_ON_SCREEN,
    }

    private final Dialogs dialogs;

    public DialogVisibilityDidChangeNotification(Dialogs dialogs) {
        this.dialogs = dialogs;
    }

    public Dialogs dialogs() {
        return dialogs;
    }
}
