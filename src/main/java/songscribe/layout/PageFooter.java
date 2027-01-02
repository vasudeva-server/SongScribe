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
 * Every row that one footer places on a page of one paper size has the same baseline, with and without a
 * number. Such a row stands as low as the printable area allows, with all of its ink in it. Page indexes
 * count from 0.
 */
public final class PageFooter {

    private static final String DIGITS = "0123456789";

    private final MeasuredLabel copyrightLine;

    private final Font numberFont;

    /**
     * Of all ten digits together, in document pixels. It gives only the height of the numbers: the ink of a
     * number does not follow from it.
     */
    private final InkBounds digitsInk;

    private PageFooter(Font numberFont) {
        copyrightLine = MeasuredLabel.of(Strings.SONG_COPYRIGHT_NOTICE.get(), CopyrightFont.font());
        this.numberFont = numberFont;
        digitsInk = TextMeasurement.inkBounds(DIGITS, numberFont);
    }

    /**
     * What stands at the bottom of one page, or in the strip of {@link #placeAcross}, and where.
     *
     * @param number {@code null} on a page that shows no number
     * @param baseline measured down from the top of the paper or the strip
     */
    public record Row(Label copyrightLine, @Nullable Label number, Ss baseline) {}

    /**
     * @param font sized in document pixels
     * @param originX the drawing origin of the text, from the left edge of the paper or the strip
     */
    public record Label(String text, Font font, Ss originX) {}

    /** A text of the row, which is placed by its ink. */
    private record MeasuredLabel(String text, Font font, InkBounds inkDocPx) {

        private static MeasuredLabel of(String text, Font font) {
            return new MeasuredLabel(text, font, TextMeasurement.inkBounds(text, font));
        }

        private double inkWidthSs() {
            return DocumentScale.pxToSs(inkDocPx.width());
        }

        private Label withInkFrom(double inkLeftSs) {
            return new Label(text, font, new Ss(inkLeftSs - DocumentScale.pxToSs(inkDocPx.leftBearing())));
        }
    }

    /** The space that holds the texts of a row: that between the side margins of a page, or a whole strip. */
    private record Span(PageSide side, double leftSs, double rightSs) {

        private static Span of(PageSetup setup, int pageIndex) {
            var leftSs = setup.marginsOn(pageIndex).left().value();

            return new Span(setup.sideOf(pageIndex), leftSs, leftSs + setup.lineWidth().value());
        }

        private static Span ofStrip(Ss width) {
            return new Span(PageSide.RIGHT_HAND, 0, width.value());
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
        return new PageFooter(numberFont);
    }

    private double inkAboveBaselineSs() {
        return DocumentScale.pxToSs(Math.max(copyrightLine.inkDocPx().aboveBaseline(), digitsInk.aboveBaseline()));
    }

    private double inkBelowBaselineSs() {
        return DocumentScale.pxToSs(Math.max(copyrightLine.inkDocPx().belowBaseline(), digitsInk.belowBaseline()));
    }

    private Ss baselineOn(PageSetup setup) {
        return new Ss(
            setup.paper().height().value() - PageMargins.PRINTABLE_MARGIN.value() - inkBelowBaselineSs());
    }

    private Row placeWithNumberIn(Span span, int pageIndex, Ss baseline) {
        var number = MeasuredLabel.of(String.valueOf(PageNumbering.numberOf(pageIndex)), numberFont);

        return new Row(span.atInside(copyrightLine), span.atOutside(number), baseline);
    }

    /** The ink of the copyright line is centered between the left and the right margin of the page. */
    Row placeWithoutNumber(PageSetup setup, int pageIndex) {
        var copyright = Span.of(setup, pageIndex).centered(copyrightLine);

        return new Row(copyright, null, baselineOn(setup));
    }

    /**
     * The ink of the copyright line starts or ends at the inner margin of the page, and that of the number
     * at the outer margin. With no mirrored margins, the inner margin is the left one.
     */
    Row placeWithNumber(PageSetup setup, int pageIndex) {
        return placeWithNumberIn(Span.of(setup, pageIndex), pageIndex, baselineOn(setup));
    }

    /**
     * The row of a strip that holds only the footer, {@code width} wide and {@link #inkHeight()} high.
     *
     * @param width of the strip. In one that is too narrow for both texts, their ink overlaps or goes past
     *     the edges: no text is cut or made smaller.
     * @param pageIndex of the page whose number the row shows
     * @return a row that always has a number, measured from the left and the top edge of the strip
     * @invariant the ink of the copyright line starts at the left edge of the strip
     * @invariant the ink of the number ends at the right edge of the strip
     * @invariant the baseline is the same for every width and every page: the highest ink of the copyright
     *     line and of the ten digits touches the top of the strip
     */
    public Row placeAcross(Ss width, int pageIndex) {
        return placeWithNumberIn(Span.ofStrip(width), pageIndex, new Ss(inkAboveBaselineSs()));
    }

    /**
     * @return the distance from the highest to the lowest ink of the copyright line and of the ten digits, on
     *     one baseline. It is the same for every page, whatever digits its number has.
     */
    public Ss inkHeight() {
        return new Ss(inkAboveBaselineSs() + inkBelowBaselineSs());
    }

    @Override
    public boolean equals(@Nullable Object other) {
        return other instanceof PageFooter otherFooter && numberFont.equals(otherFooter.numberFont);
    }

    @Override
    public int hashCode() {
        return numberFont.hashCode();
    }
}
