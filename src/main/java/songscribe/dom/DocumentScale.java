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

import java.awt.Font;

import songscribe.util.LengthUnit;

/**
 * The fixed authoring scale of a document: the mapping between staff-space units and document
 * pixels. One document scale holds for every document and every view. Its values include
 * neither the zoom nor the resolution of a display, so nothing drawn on the screen is sized from
 * it alone.
 * <p>
 * Zoom is per-view state, never a property of the document.
 */
public final class DocumentScale {

    /** Matches the legacy 8px staff line spacing. */
    public static final double PIXELS_PER_STAFF_SPACE = 8.0;

    /**
     * The physical size of a staff space. Every saved file states this scale, so a change to it
     * changes the printed size of every existing song.
     */
    public static final double STAFF_SPACE_MILLIMETERS = 1.75;

    public static final double PIXELS_PER_INCH =
        PIXELS_PER_STAFF_SPACE * LengthUnit.MILLIMETERS_PER_INCH / STAFF_SPACE_MILLIMETERS;

    /** A point is the unit in which type is sized on paper. */
    public static final double POINTS_PER_INCH = 72;

    private DocumentScale() {}

    /**
     * @return an unrounded {@link DocPx}
     */
    public static DocPx ssToDocPx(double ss) {
        return new DocPx(PIXELS_PER_STAFF_SPACE * ss);
    }

    public static Ss toSs(DocPx docPx) {
        return new Ss(pxToSs(docPx.value()));
    }

    public static double pxToSs(double px) {
        return px / PIXELS_PER_STAFF_SPACE;
    }

    /**
     * Deliberately unrounded: rounding to a whole pixel on the way in can shift a line width the
     * user never edited onto a neighboring value, and push a line that only just fits past the
     * staff margin.
     */
    public static Ss inchesToSs(double inches) {
        return toSs(inchesToDocPx(inches));
    }

    public static double ssToInches(Ss ss) {
        return ssToDocPx(ss.value()).value() / PIXELS_PER_INCH;
    }

    public static DocPx inchesToDocPx(double inches) {
        return new DocPx(inches * PIXELS_PER_INCH);
    }

    /**
     * @param points a real size on paper
     */
    public static DocPx pointsToDocPx(double points) {
        return inchesToDocPx(points / POINTS_PER_INCH);
    }

    /**
     * @return a real size on paper, unrounded
     */
    public static double docPxToPoints(DocPx docPx) {
        return docPx.value() / PIXELS_PER_INCH * POINTS_PER_INCH;
    }

    /**
     * @param font a font whose size is expressed in document pixels
     */
    public static SsFont fontSizedInSs(Font font) {
        return new SsFont(font.deriveFont((float) pxToSs(font.getSize2D())));
    }

    /**
     * A font for text drawn inside the staff-space coordinate transform, where it comes out the size
     * that the font it was made from has outside that transform.
     */
    public static final class SsFont {

        private final Font awtFont;

        private SsFont(Font awtFont) {
            this.awtFont = awtFont;
        }

        public Font awtFont() {
            return awtFont;
        }
    }
}
