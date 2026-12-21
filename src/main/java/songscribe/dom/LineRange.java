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
 * The lines a finished change entry names, as zero-based line indices into the song.
 *
 * <p>The indices describe the song as the edit or load that produced the report left it, and say
 * nothing about it after any later edit.
 *
 * @param firstIndex the index of the line the change starts on
 * @param lastIndex  the index of the line the change ends on, which is not less than
 *                   {@code firstIndex}
 */
public record LineRange(int firstIndex, int lastIndex) implements ReportedPlace {

    @Override
    public int firstLineIndex() {
        return firstIndex;
    }

    /** The first line as a person counts it, from 1. */
    public int firstLineNumber() {
        return firstIndex + 1;
    }

    /** The last line as a person counts it, from 1. */
    public int lastLineNumber() {
        return lastIndex + 1;
    }
}
