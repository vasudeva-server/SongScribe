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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.DocumentScale;
import songscribe.dom.PageMargins;
import songscribe.dom.PageSetup;
import songscribe.dom.PageSide;
import songscribe.dom.Ss;
import songscribe.font.CopyrightFont;
import songscribe.font.InkBounds;
import songscribe.font.TextMeasurement;

/**
 * The row of text at the bottom of every page, which holds the copyright line, and the page number when
 * the page shows one. Immutable. Two footers with equal number fonts are equal.
 * <p>
 * Every row of one footer on one paper size has the same baseline, with and without a number. The rows
 * stand as low as the printable area allows, with all of their ink in it. Page indexes count from 0.
 *
 * @param copyrightInk in document pixels
 * @param numberFont sized in document pixels
 * @param digitsInk of all ten digits together, in document pixels. It gives only the height of the
 *     numbers: the ink of a number does not follow from it.
 */
public record PageFooter(String copyrightLine, InkBounds copyrightInk, Font numberFont, InkBounds digitsInk) {

    private static final String DIGITS = "0123456789";

    /**
     * What stands at the bottom of one page, and where.
     *
     * @param number {@code null} on a page that shows no number
     * @param baseline measured down from the top of the paper
     */
    public record Row(Label copyrightLine, @Nullable Label number, Ss baseline) {}

    /**
     * @param font sized in document pixels
     * @param originX the drawing origin of the text, from the left edge of the paper
     */
    public record Label(String text, Font font, Ss originX) {}

    /** A text of the row, which is placed by its ink. */
    private record MeasuredLabel(String text, Font font, InkBounds inkDocPx) {

        private double inkWidthSs() {
            return DocumentScale.pxToSs(inkDocPx.width());
        }

        private Label withInkFrom(double inkLeftSs) {
            return new Label(text, font, new Ss(inkLeftSs - DocumentScale.pxToSs(inkDocPx.leftBearing())));
        }
    }

    /** The space between the left and the right margin of one page, which holds the texts of its row. */
    private record Span(PageSide side, double leftSs, double rightSs) {

        private static Span of(PageSetup setup, int pageIndex) {
            var leftSs = setup.marginsOn(pageIndex).left().value();

            return new Span(setup.sideOf(pageIndex), leftSs, leftSs + setup.lineWidth().value());
        }

        private Label atLeft(MeasuredLabel label) {
            return label.withInkFrom(leftSs);
        }

        private Label atRight(MeasuredLabel label) {
            return label.withInkFrom(rightSs - label.inkWidthSs());
        }

        private Label atInside(MeasuredLabel label) {
            return switch (side) {
                case RIGHT_HAND -> atLeft(label);
                case LEFT_HAND -> atRight(label);
            };
        }

        private Label atOutside(MeasuredLabel label) {
            return switch (side) {
                case RIGHT_HAND -> atRight(label);
                case LEFT_HAND -> atLeft(label);
            };
        }

        private Label centered(MeasuredLabel label) {
            return label.withInkFrom((leftSs + rightSs - label.inkWidthSs()) / 2);
        }
    }

    /** @param numberFont sized in document pixels */
    public static PageFooter withNumbersIn(Font numberFont) {
        var copyrightLine = Strings.SONG_COPYRIGHT_NOTICE.get();

        return new PageFooter(
            copyrightLine,
            TextMeasurement.inkBounds(copyrightLine, CopyrightFont.font()),
            numberFont,
            TextMeasurement.inkBounds(DIGITS, numberFont));
    }

    private MeasuredLabel copyrightLabel() {
        return new MeasuredLabel(copyrightLine, CopyrightFont.font(), copyrightInk);
    }

    private Ss baselineOn(PageSetup setup) {
        var belowBaselineSs =
            DocumentScale.pxToSs(Math.max(copyrightInk.belowBaseline(), digitsInk.belowBaseline()));

        return new Ss(
            setup.paper().height().value() - PageMargins.PRINTABLE_MARGIN.value() - belowBaselineSs);
    }

    private MeasuredLabel numberLabel(int pageIndex) {
        var text = String.valueOf(PageNumbering.numberOf(pageIndex));

        return new MeasuredLabel(text, numberFont, TextMeasurement.inkBounds(text, numberFont));
    }

    /** The ink of the copyright line is centered between the left and the right margin of the page. */
    Row placeWithoutNumber(PageSetup setup, int pageIndex) {
        var copyright = Span.of(setup, pageIndex).centered(copyrightLabel());

        return new Row(copyright, null, baselineOn(setup));
    }

    /**
     * The ink of the copyright line starts or ends at the inner margin of the page, and that of the number
     * at the outer margin. With no mirrored margins, the inner margin is the left one.
     */
    Row placeWithNumber(PageSetup setup, int pageIndex) {
        var span = Span.of(setup, pageIndex);

        return new Row(
            span.atInside(copyrightLabel()),
            span.atOutside(numberLabel(pageIndex)),
            baselineOn(setup));
    }
}
