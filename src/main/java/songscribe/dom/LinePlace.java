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
 * Whether a line of the lyric text has its musical start at an element: whether it begins there for
 * the performer. That line is one of the poem, not a {@link Line} of the score, and it is the same
 * for every {@link Script}.
 */
public enum LinePlace {
    IN_LINE,
    LINE_START;

    /**
     * What the element itself holds. A rule about a run asks {@link StaffElementRun#linePlaceAt},
     * because the projection of an edit answers with the place that the edit leaves, which the
     * element does not hold yet.
     *
     * @return {@link #IN_LINE} for every element that is not a note, a grace note or a rest
     */
    public static LinePlace of(StaffElement element) {
        return element instanceof DottableElement dottable ? dottable.getLinePlace() : IN_LINE;
    }
}
