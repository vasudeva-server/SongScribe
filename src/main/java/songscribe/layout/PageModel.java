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

import java.util.Arrays;

import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;
import songscribe.dom.LineWidth;
import songscribe.dom.Ss;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.prefs.PrefsValue;

/**
 * The paper sizes, the page margins and the limit of a line's width.
 */
public final class PageModel {

    private static final double VERTICAL_MARGIN_INCHES = 0.5;

    private static final double PRINTABLE_MARGIN_INCHES = 0.25;

    private static final double DEFAULT_HORIZONTAL_MARGIN_INCHES = 0.5;

    private static final double MAX_LINE_WIDTH_INCHES =
        Arrays.stream(Size.values()).mapToDouble(size -> size.widthInches).min().orElseThrow()
            - 2 * PRINTABLE_MARGIN_INCHES;

    /** A paper size that the user can choose for the page. */
    public enum Size implements PrefsValue {
        LETTER(8.5, 11.0, "letter"),
        A4(8.27, 11.69, "a4");

        private final double widthInches;
        private final double heightInches;
        private final String storedValue;

        Size(double widthInches, double heightInches, String storedValue) {
            this.widthInches = widthInches;
            this.heightInches = heightInches;
            this.storedValue = storedValue;
        }

        public DocPx pageWidth() {
            return DocumentScale.inchesToDocPx(widthInches);
        }

        public DocPx pageHeight() {
            return DocumentScale.inchesToDocPx(heightInches);
        }

        public double widthInches() {
            return widthInches;
        }

        public double heightInches() {
            return heightInches;
        }

        /** The height of the page between its vertical margins. */
        public Ss contentHeight() {
            return DocumentScale.inchesToSs(heightInches - 2 * VERTICAL_MARGIN_INCHES);
        }

        /** The width of a new song's line. It fits every page size. */
        public LineWidth defaultLineWidth() {
            return new LineWidth(DocumentScale.inchesToSs(
                Math.min(widthInches - 2 * DEFAULT_HORIZONTAL_MARGIN_INCHES, MAX_LINE_WIDTH_INCHES)));
        }

        @Override
        public String storedValue() {
            return storedValue;
        }
    }

    private PageModel() {}

    public static Size getSize() {
        return Prefs.get(PrefsKey.PAGE_SIZE);
    }

    public static DocPx getVerticalMargin() {
        return DocumentScale.inchesToDocPx(VERTICAL_MARGIN_INCHES);
    }

    public static PageNumbering getPageNumbering() {
        return Prefs.get(PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS)
            ? PageNumbering.EVERY_PAGE
            : PageNumbering.FROM_SECOND_PAGE;
    }

    /**
     * The least distance of any ink, that in the margins included, from each edge of the paper. A
     * printer cannot reach the edge of the paper, and cuts what stands there with no warning.
     */
    public static DocPx getPrintableMargin() {
        return DocumentScale.inchesToDocPx(PRINTABLE_MARGIN_INCHES);
    }

    /**
     * The number by which the user knows a page, on the screen and on paper.
     *
     * @param pageIndex counts from 0
     */
    public static int pageNumber(int pageIndex) {
        return pageIndex + 1;
    }

    /**
     * @param lineWidth must fit the page size; a wider line gives a negative margin
     */
    public static DocPx getHorizontalMargin(Size size, Ss lineWidth) {
        return DocumentScale.inchesToDocPx((size.widthInches - DocumentScale.ssToInches(lineWidth)) / 2);
    }

    /**
     * The limit is over every page size, not the chosen one: the page-size preference can change
     * while a song is open, and the song's line must still fit the page.
     *
     * @return whether a line of this width fits every page size. The widest line that fits counts
     *     as fitting.
     */
    public static boolean fitsEveryPageSize(Ss lineWidth) {
        return DocumentScale.ssToInches(lineWidth) <= MAX_LINE_WIDTH_INCHES;
    }
}
