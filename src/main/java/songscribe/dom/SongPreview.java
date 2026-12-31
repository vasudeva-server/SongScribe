/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.dom;

import java.util.List;

/**
 * The lines of a song as an edit will leave them, for code that measures them. The song itself does
 * not change.
 *
 * <p>Read before the edit commits.
 */
public sealed interface SongPreview permits ProjectedSong, SettledSong {

    /**
     * @param line one of the song's lines
     */
    ProjectedLine projectedLine(Line line);

    /**
     * The lines on which the edit changes a lyric of {@code script}, or changes whether a syllable of
     * it is missing. A line whose elements the edit changes is always one of them.
     *
     * <p>Asked with the accidental states that the edit gives the notes in place, because an
     * accidental can break a tie, and the note that the tie reached then misses a syllable.
     *
     * @return in song order
     */
    List<ProjectedLine> linesWithChangedLyrics(Script script);
}
