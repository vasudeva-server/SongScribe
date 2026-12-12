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
package songscribe.dom;

/**
 * Whether the song kept an edit, with the value that the body of a kept edit gave. A refused edit
 * gives no value, because the changes that the value describes are gone from the song.
 */
public sealed interface EditAnswer<T> {

    /**
     * The song kept the edit, as {@link EditOutcome#ACCEPTED} states.
     */
    record Accepted<T>(T value) implements EditAnswer<T> {
    }

    /**
     * The song refused the edit, as {@link EditOutcome#REFUSED} states.
     */
    record Refused<T>() implements EditAnswer<T> {
    }
}
