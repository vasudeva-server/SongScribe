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

package songscribe.layout;

import java.awt.Font;

import songscribe.font.ReferenceInk;

/**
 * The vertical size of a line's lyric row, from the lyrics font a line was laid out with, and where
 * the row and its band sit below the staff. Every {@code BelowStaffSs} method returns a distance
 * measured down from the staff's bottom line. {@code contentBelowStaffSs} is how far the lowest note
 * head, stem, tie, staccato or accent of the line reaches below that line, and it is never negative.
 * An accidental does not count, so one on a low note can enter the row.
 * <p>
 * The band is one row deep whatever the line holds: only the active script is laid out, and the
 * row is reserved even before the line has lyrics, so entering the first lyric does not re-space
 * the song, and nothing placed below the band moves with it.
 *
 * @param rowInk the ink of the lyrics font that the row is as tall as, independent of the typed
 *               text
 */
public record LyricRowGeometry(ReferenceInk rowInk) {

    private static final String LYRIC_EXTENT_REFERENCE = "Ājyg";

    private static final double LYRICS_ROW_MARGIN_SS = 0.75;

    /**
     * The below-staff extent credited to a line with nothing below its staff, so its lyrics clear
     * the staff-bottom rule by {@link #LYRICS_ROW_MARGIN_SS} plus this. Deliberately a step rather
     * than a floor: a note dipping slightly below the staff puts its lyrics nearer the staff
     * bottom, because the row is then clearing note ink rather than the rule.
     */
    private static final double EMPTY_BELOW_STAFF_LYRIC_INSET_SS = 0.5;

    /**
     * @param lyricsFont sized in document pixels
     */
    static LyricRowGeometry forFont(Font lyricsFont) {
        return new LyricRowGeometry(ReferenceInk.from(LYRIC_EXTENT_REFERENCE, lyricsFont));
    }

    public double lyricBoxHeightSs() {
        return rowInk.heightSs();
    }

    public double baselineBelowStaffSs(double contentBelowStaffSs) {
        return rowTopBelowStaffSs(contentBelowStaffSs) + rowInk.aboveBaselineSs();
    }

    public double rowTopBelowStaffSs(double contentBelowStaffSs) {
        return lyricAnchorBelowStaffSs(contentBelowStaffSs) + LYRICS_ROW_MARGIN_SS;
    }

    public double bandBottomBelowStaffSs(double contentBelowStaffSs) {
        return rowTopBelowStaffSs(contentBelowStaffSs) + lyricBoxHeightSs();
    }

    private static double lyricAnchorBelowStaffSs(double contentBelowStaffSs) {
        if (contentBelowStaffSs > 0.0) {
            return contentBelowStaffSs;
        }

        return EMPTY_BELOW_STAFF_LYRIC_INSET_SS;
    }
}
