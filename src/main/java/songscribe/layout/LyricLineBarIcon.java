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
import java.awt.geom.Point2D;
import java.util.List;

import songscribe.engraving.Staff;
import songscribe.font.InkBounds;
import songscribe.font.MusescoreIconFont;
import songscribe.font.TextMeasurement;

/**
 * An icon that points at the bar where a line of the lyric text begins. All values are in staff
 * spaces, and each Y is measured from the middle staff line.
 */
public final class LyricLineBarIcon {

    /**
     * An icon reserves no room, so at a larger size, or with a larger {@link #STAFF_GAP_SS}, it reaches
     * the bracket of an ending above the staff. Below the staff, it can already enter the top of the
     * lyric row on a line whose lowest note reaches only a little below the staff.
     */
    private static final float FONT_SIZE_SS = 3.0f;

    private static final double STAFF_GAP_SS = 0.15;

    // Escapes, because a private use character shows as nothing in an editor or a diff.
    private static final String POINTS_UP = "\uEF10";
    private static final String POINTS_DOWN = "\uEF12";

    /** The font that {@link #glyph} is drawn in, sized in staff spaces. */
    public static final Font FONT = MusescoreIconFont.font().deriveFont(FONT_SIZE_SS);

    /** The icons of one bar. */
    public static final List<LyricLineBarIcon> ALL = List.of(aboveStaff(), belowStaff());

    private final String glyph;
    private final InkBounds ink;
    private final double baselineYSs;

    private LyricLineBarIcon(String glyph, InkBounds ink, double baselineYSs) {
        this.glyph = glyph;
        this.ink = ink;
        this.baselineYSs = baselineYSs;
    }

    private static LyricLineBarIcon aboveStaff() {
        var ink = TextMeasurement.inkBounds(POINTS_DOWN, FONT);
        var inkBottomYSs = -Staff.STAFF_HALF_SS - STAFF_GAP_SS;
        return new LyricLineBarIcon(POINTS_DOWN, ink, inkBottomYSs - ink.belowBaseline());
    }

    private static LyricLineBarIcon belowStaff() {
        var ink = TextMeasurement.inkBounds(POINTS_UP, FONT);
        var inkTopYSs = Staff.STAFF_HALF_SS + STAFF_GAP_SS;
        return new LyricLineBarIcon(POINTS_UP, ink, inkTopYSs + ink.aboveBaseline());
    }

    public String glyph() {
        return glyph;
    }

    /** @return where the glyph is drawn from, for its ink to be centered on {@code iconCenterXSs} */
    public Point2D originSs(double iconCenterXSs) {
        return new Point2D.Double(iconCenterXSs - ink.width() / 2 - ink.leftBearing(), baselineYSs);
    }
}
