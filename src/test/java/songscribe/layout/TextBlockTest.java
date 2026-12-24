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
import java.awt.geom.Rectangle2D;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.Attribution;
import songscribe.dom.Direction;
import songscribe.dom.DocumentScale;
import songscribe.font.AttributionFonts;
import songscribe.font.TextMeasurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The contracts of the {@link TextBlock} factories.
 *
 * <p>{@link TextBlock#forAnnotation}: left-aligned lines top to bottom, a width that is the widest
 * line's advance, and line boxes that depend on the font alone.
 *
 * <p>{@link TextBlock#forAttributionLines}: the ink of each line sits centered in the block and has
 * a region of its own, and the block is as wide as the widest ink. The ink is measured here in
 * document pixels and converted to staff spaces, so each position is checked as a relation between
 * the margins on either side of the ink rather than recomputed with the production formula.
 */
class TextBlockTest extends UnitTest {

    private static final double TOLERANCE_SS = 1.0e-9;

    private static final Offset<Double> TOLERANCE = within(TOLERANCE_SS);

    private static List<TextItem> topToBottom(TextBlock block) {
        return block.items().stream()
            .sorted(Comparator.comparingDouble(TextItem::baselineOffsetSs))
            .toList();
    }

    @Nested
    class ForAnnotation {

        private static final int ANNOTATION_FONT_SIZE_DOC_PX = 14;

        private static final List<Font> FONTS = List.of(
            new Font(Font.SERIF, Font.PLAIN, ANNOTATION_FONT_SIZE_DOC_PX),
            new Font(Font.SERIF, Font.ITALIC, ANNOTATION_FONT_SIZE_DOC_PX));

        /** Capitals and round lowercase, no descender: the text every row is compared with. */
        private static final String COMPARED_TEXT = "Chorus";

        private record InkCase(String description, String text, Font font) {

            @Override
            public String toString() {
                return description + ", " + font.getFontName();
            }
        }

        private static Stream<InkCase> inkCases() {
            return FONTS.stream().flatMap(font -> Stream.of(
                new InkCase("descenders", "gyp", font),
                new InkCase("no capitals", "rit.", font),
                new InkCase("parentheses", "(Fine)", font),
                new InkCase("capitals only", "FINE", font)));
        }

        private static TextBlock block(List<String> lines, Font font) {
            return TextBlock.forAnnotation(
                Annotation.of(String.join("\n", lines), Annotation.DEFAULT_ALIGNMENT, Direction.DOWN), font);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("inkCases")
        void testEveryAnnotationInOneFontHasTheSameBoxesAndBaselinesWhateverItsInk(InkCase inkCase) {
            var compared = block(List.of(COMPARED_TEXT, COMPARED_TEXT), inkCase.font());
            var content = block(List.of(inkCase.text(), inkCase.text()), inkCase.font());
            var comparedBaselinesSs = topToBottom(compared).stream()
                .mapToDouble(TextItem::baselineOffsetSs)
                .toArray();

            assertThat(content.heightSs()).isCloseTo(compared.heightSs(), TOLERANCE);
            assertThat(topToBottom(content).stream().mapToDouble(TextItem::baselineOffsetSs).toArray())
                .containsExactly(comparedBaselinesSs, TOLERANCE);
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("fonts")
        void testLinesAreLeftAlignedInOrderAndTheBlockIsAsWideAsItsWidestAdvance(Font font) {
            var lines = List.of("Chorus", "gyp", "a much longer third line", "ii");
            var content = block(lines, font);

            assertThat(topToBottom(content)).extracting(TextItem::text).containsExactlyElementsOf(lines);
            assertThat(content.items()).extracting(TextItem::xSs).containsOnly(0.0);
            assertThat(content.widthSs()).isCloseTo(
                lines.stream().mapToDouble(line -> TextMeasurement.textWidthSs(font, line).value()).max().orElseThrow(),
                TOLERANCE);
        }

        private static Stream<Font> fonts() {
            return FONTS.stream();
        }
    }

    @Nested
    class ForAttributionLines {

        private static final int ATTRIBUTION_FONT_SIZE_DOC_PX = 16;

        /**
         * Deliberately unlike the attribution size, so the two line boxes cannot stand in for each
         * other.
         */
        private static final int SUB_ATTRIBUTION_FONT_SIZE_DOC_PX = 11;

        private static final Font ATTRIBUTION_FONT =
            new Font(Font.SERIF, Font.PLAIN, ATTRIBUTION_FONT_SIZE_DOC_PX);

        private static final Font SUB_ATTRIBUTION_FONT =
            new Font(Font.SANS_SERIF, Font.ITALIC, SUB_ATTRIBUTION_FONT_SIZE_DOC_PX);

        /** Credits on two lines, and a place below them. */
        private static final Attribution.Lines LINES = new Attribution(
            "New York", Attribution.DEFAULT.music(), Attribution.DEFAULT.words(), false).lines(false);

        private record SourceLine(String text, Font font) {

            private Rectangle2D inkPx() {
                return TextMeasurement.requireVisualBounds(text, font);
            }

            private double leftBearingSs() {
                return DocumentScale.pxToSs(inkPx().getX());
            }

            private double inkWidthSs() {
                return DocumentScale.pxToSs(inkPx().getWidth());
            }
        }

        private static List<SourceLine> sourceLines() {
            return Stream.concat(
                LINES.credits().stream().map(text -> new SourceLine(text, ATTRIBUTION_FONT)),
                LINES.details().stream().map(text -> new SourceLine(text, SUB_ATTRIBUTION_FONT))
            ).toList();
        }

        private static TextBlock block() {
            return TextBlock.forAttributionLines(
                LINES, new AttributionFonts(ATTRIBUTION_FONT, SUB_ATTRIBUTION_FONT));
        }

        @Test
        void testEachLineHasARegionOfItsOwnAsWideAsItsInk() {
            var sourceLines = sourceLines();
            var block = block();
            var typesetLines = topToBottom(block);
            var regions = block.regions().all().stream()
                .sorted(Comparator.comparingDouble(CollisionRegion::yOffsetSs))
                .toList();

            assertThat(regions).hasSameSizeAs(sourceLines);
            assertThat(regions)
                .describedAs("at least one line has to leave space beside it for the case to be reached")
                .anyMatch(region -> region.widthSs() < block.widthSs() - TOLERANCE_SS);

            var previousBottomSs = 0.0;

            for (var i = 0; i < sourceLines.size(); i++) {
                var sourceLine = sourceLines.get(i);
                var typesetLine = typesetLines.get(i);
                var region = regions.get(i);

                assertThat(region.xOffsetSs())
                    .describedAs(sourceLine.text())
                    .isCloseTo(typesetLine.xSs() + sourceLine.leftBearingSs(), TOLERANCE);
                assertThat(region.widthSs())
                    .describedAs(sourceLine.text())
                    .isCloseTo(sourceLine.inkWidthSs(), TOLERANCE);
                assertThat(typesetLine.baselineOffsetSs())
                    .describedAs(sourceLine.text())
                    .isBetween(region.yOffsetSs(), region.bottomYSs());
                assertThat(region.yOffsetSs())
                    .describedAs(sourceLine.text())
                    .isGreaterThanOrEqualTo(previousBottomSs);

                previousBottomSs = region.bottomYSs();
            }
        }

        @Test
        void testEachLineCentersItsInkTopToBottomWithinTheWidestInkWidth() {
            var sourceLines = sourceLines();
            var block = block();
            var typesetLines = topToBottom(block);

            assertThat(typesetLines).hasSameSizeAs(sourceLines);

            var leftBearingsSs = sourceLines.stream().map(SourceLine::leftBearingSs).toList();

            assertThat(leftBearingsSs)
                .describedAs("at least one line needs a left bearing, or the test cannot tell the"
                    + " ink's edge from the drawing origin")
                .anyMatch(bearingSs -> Math.abs(bearingSs) > TOLERANCE_SS);

            var maxInkWidthSs = 0.0;

            for (var i = 0; i < sourceLines.size(); i++) {
                var sourceLine = sourceLines.get(i);
                var typesetLine = typesetLines.get(i);
                var inkWidthSs = sourceLine.inkWidthSs();
                var inkLeftSs = typesetLine.xSs() + sourceLine.leftBearingSs();
                var spaceRightSs = block.widthSs() - (inkLeftSs + inkWidthSs);

                maxInkWidthSs = Math.max(maxInkWidthSs, inkWidthSs);

                assertThat(typesetLine.text()).isEqualTo(sourceLine.text());
                assertThat(typesetLine.scaledFont().awtFont())
                    .describedAs(sourceLine.text())
                    .isEqualTo(DocumentScale.fontSizedInSs(sourceLine.font()).awtFont());
                assertThat(inkLeftSs).describedAs(sourceLine.text()).isCloseTo(spaceRightSs, TOLERANCE);
            }

            assertThat(block.widthSs()).isCloseTo(maxInkWidthSs, TOLERANCE);
        }
    }
}
