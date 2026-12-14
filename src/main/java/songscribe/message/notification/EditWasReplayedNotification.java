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

import java.util.List;

import songscribe.dom.Song;
import songscribe.message.mutation.Mutation;

/**
 * The notification that an edit of a song was undone or redone.
 */
public final class EditWasReplayedNotification extends SongDidChangeNotification {

    /**
     * @param mutations not empty, and not changed afterwards
     */
    public EditWasReplayedNotification(Song song, List<Mutation> mutations) {
        super(song, mutations);
    }
}
