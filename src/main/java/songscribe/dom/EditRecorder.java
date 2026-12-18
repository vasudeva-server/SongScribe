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

import org.jspecify.annotations.Nullable;

/**
 * Takes each edit that one song keeps, after the song posts its
 * {@link songscribe.message.notification.SongWasEditedNotification}. A song has at most one, for
 * its whole life ({@link Song#recordEditsWith}).
 */
@FunctionalInterface
public interface EditRecorder {

    /**
     * @param label the name that the edit gave itself, or {@code null} when it gave none
     */
    void record(DeliveredEdit edit, @Nullable OpName label);
}
