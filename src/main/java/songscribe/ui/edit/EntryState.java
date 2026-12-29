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

package songscribe.ui.edit;

import songscribe.message.MessageCenter;
import songscribe.message.notification.EntryStateDidChangeNotification;

/**
 * Holds what the next click in the score enters. The check marks of the toolbar only show it, and
 * while elements are selected they show the selection instead.
 */
public final class EntryState {

    private EntryChoices choices = EntryChoices.DEFAULT;

    private final MessageCenter messageCenter;

    public EntryState(MessageCenter messageCenter) {
        this.messageCenter = messageCenter;
    }

    public EntryChoices choices() {
        return choices;
    }

    /**
     * Posts one {@link EntryStateDidChangeNotification} after the change, and none when
     * {@code newChoices} equals the present choices.
     */
    public void choose(EntryChoices newChoices) {
        if (newChoices.equals(choices)) {
            return;
        }

        change(newChoices);
    }

    /**
     * Goes back to {@link EntryChoices#DEFAULT}. Posts {@link EntryStateDidChangeNotification} also
     * when the choices were the default already, because a new document needs a new preview element.
     */
    public void reset() {
        change(EntryChoices.DEFAULT);
    }

    private void change(EntryChoices newChoices) {
        choices = newChoices;
        messageCenter.post(new EntryStateDidChangeNotification());
    }
}
