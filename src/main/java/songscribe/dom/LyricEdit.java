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

/**
 * One edit of one script's lyric on one element, as {@link LyricChain#commit} makes it.
 */
public sealed interface LyricEdit {

    /**
     * Stores a lyric on the element, or erases its lyric.
     */
    record Write(LyricWrite write) implements LyricEdit {}

    /**
     * Gives the element a syllable that starts a melisma, which runs on to the next note.
     */
    record RunMelismaOn(SyllableText text) implements LyricEdit {}

    /**
     * Extends a melisma back from the element onto the lyric before it.
     */
    record ExtendMelismaBack() implements LyricEdit {}

    /**
     * Continues the word of the syllable before the element onto it.
     */
    record ContinueWord() implements LyricEdit {}
}
