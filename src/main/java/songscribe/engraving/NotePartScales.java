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
 * The size of each part of a note, as a share of the size of the same part of a full-size note.
 * Every note is drawn with the glyphs of a full-size note.
 */
public record NotePartScales(double head, double flag, double accidental, double stemLength) {

    /** The user chose this size by its look. Do not derive it from LilyPond. */
    private static final double GRACE_HEAD = 0.8;

    /** The proportion of LilyPond's grace flag to its full-size flag. */
    private static final double GRACE_FLAG = 0.67;

    private static final double GRACE_ACCIDENTAL = 0.75;

    /** LilyPond's {@code length-fraction} for a grace stem. */
    private static final double GRACE_STEM_LENGTH = 0.8;

    public static final NotePartScales FULL_SIZE = new NotePartScales(1, 1, 1, 1);

    public static final NotePartScales GRACE =
        new NotePartScales(GRACE_HEAD, GRACE_FLAG, GRACE_ACCIDENTAL, GRACE_STEM_LENGTH);
}
