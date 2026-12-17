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
import java.util.List;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.AttributionLines;
import songscribe.dom.DocumentScale;
import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.font.TextMeasurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The ink of each attribution line sits centered in the block, and the block is as wide as the
 * widest ink. The ink is measured here in document pixels and converted to staff spaces, so each
 * position is checked as a relation between the margins on either side of the ink rather than
 * recomputed with the production formula.
 */
class TextBlockAttributionTest extends UnitTest {

    /** Point size of the stand-in attribution font, in document pixels. */
    private static final int ATTRIBUTION_FONT_SIZE_PX = 16;

    /**
     * Point size of the stand-in sub-attribution font, in document pixels. Deliberately unlike the
     * attribution size, so the two line boxes cannot stand in for each other.
     */
    private static final int SUB_ATTRIBUTION_FONT_SIZE_PX = 11;

    private static final Font ATTRIBUTION_FONT =
        new Font(Font.SERIF, Font.PLAIN, ATTRIBUTION_FONT_SIZE_PX);

    private static final Font SUB_ATTRIBUTION_FONT =
        new Font(Font.SANS_SERIF, Font.ITALIC, SUB_ATTRIBUTION_FONT_SIZE_PX);

    private static final List<String> CREDITS = List.of("Words: Sri Chinmoy", "Music: Sri Chinmoy");

    private static final List<String> DETAILS = List.of("New York, 5 May 1974");

    private static final double TOLERANCE_SS = 1.0e-9;

    private static final Offset<Double> TOLERANCE = within(TOLERANCE_SS);

    private record SourceLine(String text, Font font) {}

    @Test
    void testEachLineCentersItsInkWithinTheBlockWidth() {
        var sourceLines = Stream.concat(
            CREDITS.stream().map(text -> new SourceLine(text, ATTRIBUTION_FONT)),
            DETAILS.stream().map(text -> new SourceLine(text, SUB_ATTRIBUTION_FONT))
        ).toList();
        var fonts = DocumentFonts.defaultFonts()
            .withFont(FontKey.ATTRIBUTION, ATTRIBUTION_FONT)
            .withFont(FontKey.SUB_ATTRIBUTION, SUB_ATTRIBUTION_FONT);
        var block = TextBlock.forAttributionLines(new AttributionLines(CREDITS, DETAILS), fonts);
        var typesetLines = block.lines();

        assertThat(typesetLines).hasSameSizeAs(sourceLines);

        var leftBearingsSs = sourceLines.stream()
            .map(line -> DocumentScale.pxToSs(
                TextMeasurement.requireVisualBounds(line.text(), line.font()).getX()))
            .toList();

        assertThat(leftBearingsSs)
            .describedAs("at least one line needs a left bearing, or the test cannot tell the"
                + " ink's edge from the drawing origin")
            .anyMatch(bearingSs -> Math.abs(bearingSs) > TOLERANCE_SS);

        var maxInkWidthSs = 0.0;

        for (var i = 0; i < sourceLines.size(); i++) {
            var sourceLine = sourceLines.get(i);
            var typesetLine = typesetLines.get(i);
            var inkPx = TextMeasurement.requireVisualBounds(sourceLine.text(), sourceLine.font());
            var inkWidthSs = DocumentScale.pxToSs(inkPx.getWidth());
            var inkLeftSs = typesetLine.xSs() + DocumentScale.pxToSs(inkPx.getX());
            var spaceRightSs = block.widthSs() - (inkLeftSs + inkWidthSs);

            maxInkWidthSs = Math.max(maxInkWidthSs, inkWidthSs);

            assertThat(typesetLine.text()).isEqualTo(sourceLine.text());
            assertThat(typesetLine.scaledFont())
                .describedAs(sourceLine.text())
                .isEqualTo(DocumentScale.fontSizedInSs(sourceLine.font()));
            assertThat(inkLeftSs).describedAs(sourceLine.text()).isCloseTo(spaceRightSs, TOLERANCE);
        }

        assertThat(block.widthSs()).isCloseTo(maxInkWidthSs, TOLERANCE);
    }
}
