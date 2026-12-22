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

package songscribe.engraving;

/**
 * The size of each part of a grace note, as a share of the size of the same part of a full-size
 * note. A grace note is drawn with the glyphs of a full-size note.
 */
public final class GraceNoteMetrics {

    public static final float HEAD_SCALE = 0.8f;

    /** The proportion of LilyPond's grace flag to its full-size flag. */
    public static final float FLAG_SCALE = 0.67f;

    public static final float ACCIDENTAL_SCALE = 0.75f;

    /** LilyPond's {@code length-fraction} for a grace stem. */
    public static final double STEM_LENGTH_FRACTION = 0.8;

    private GraceNoteMetrics() {}
}
