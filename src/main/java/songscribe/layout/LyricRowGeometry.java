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

/**
 * The vertical size of a line's lyric row, from the lyrics font a line was laid out with, and where
 * the row and its band sit below the staff. Every distance it returns is measured down from the
 * staff's bottom line, for a line whose true content extent below that line is
 * {@code contentBelowStaffSs}, which is never negative.
 * <p>
 * The band is one row deep whatever the line holds: only the active script is laid out, and the
 * row is reserved even before the line has lyrics, so entering the first lyric does not re-space
 * the song, and nothing placed below the band moves with it.
 *
 * @param lyricBoxHeightSs   independent of the typed text, so the editor box does not change
 *                           height as descenders are typed or deleted
 * @param staffToLyricsGapSs a <em>baseline</em> offset from a line's below-staff content to the
 *                           lyric row's baseline, not the visual gap
 */
public record LyricRowGeometry(double lyricBoxHeightSs, double staffToLyricsGapSs) {

    public double baselineBelowStaffSs(double contentBelowStaffSs) {
        return lyricAnchorBelowStaffSs(contentBelowStaffSs) + staffToLyricsGapSs;
    }

    public double rowTopBelowStaffSs(double contentBelowStaffSs) {
        return lyricAnchorBelowStaffSs(contentBelowStaffSs) + LineSpacing.LYRICS_ROW_MARGIN_SS;
    }

    // Built on the row top, not on the baseline: staffToLyricsGapSs already contains the row's
    // above-baseline ink, so adding the box height to it would count that ink twice.
    public double bandBottomBelowStaffSs(double contentBelowStaffSs) {
        return rowTopBelowStaffSs(contentBelowStaffSs) + lyricBoxHeightSs;
    }

    private static double lyricAnchorBelowStaffSs(double contentBelowStaffSs) {
        if (contentBelowStaffSs > 0.0) {
            return contentBelowStaffSs;
        }

        return LineSpacing.EMPTY_BELOW_STAFF_LYRIC_INSET_SS;
    }
}
