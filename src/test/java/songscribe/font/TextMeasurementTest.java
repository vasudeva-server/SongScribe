/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.font;

import java.awt.Color;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Rectangle;
import java.awt.font.TextAttribute;
import java.awt.image.BufferedImage;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.util.GraphicUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/**
 * The measurements of {@link TextMeasurement} that apply a formula or a choice of their own to
 * what the font answers.
 */
class TextMeasurementTest extends UnitTest {

    private static final int FONT_SIZE = 12;

    private static final Font FONT = new Font(Font.SERIF, Font.PLAIN, FONT_SIZE);

    private static final String NARROW_LINE = "i";

    private static final String WIDE_LINE = "WWWW";

    private static final int MOST_LINES = 5;

    @Test
    void testTextBlockHeightAddsLeadingOnlyBetweenLinesNeverBelowTheLastDescender() {
        var ascent = 10;
        var descent = 3;
        var leading = 2;
        var metrics = mock(FontMetrics.class);
        when(metrics.getAscent()).thenReturn(ascent);
        when(metrics.getDescent()).thenReturn(descent);
        when(metrics.getLeading()).thenReturn(leading);

        var height = TextMeasurement.textBlockHeight(metrics, 1);

        assertThat(height).isEqualTo(ascent + descent);

        for (var lineCount = 2; lineCount <= MOST_LINES; lineCount++) {
            var tallerHeight = TextMeasurement.textBlockHeight(metrics, lineCount);

            assertThat(tallerHeight - height).as("height that line %d adds", lineCount)
                .isEqualTo(ascent + descent + leading);

            height = tallerHeight;
        }
    }

    /** The size of a font sized in staff spaces, at which an outline is visibly rounded. */
    private static final float SMALL_SIZE = 1.5f;

    /**
     * Large enough that a pixel, to which the edges of painted ink are known, is a quarter of
     * {@link #INK_TOLERANCE} at the small size.
     */
    private static final float LARGE_SIZE = SMALL_SIZE * 1024;

    /** The room around the drawing origin, in multiples of the font size, that holds the ink. */
    private static final int ROOM_LEFT = 1;
    private static final int ROOM_RIGHT = 2;
    private static final int ROOM_ABOVE = 1;
    private static final int ROOM_BELOW = 1;

    private static final float TRACKING = 0.05f;

    /** Finer than the rounding of an outline, which is a 64th of a unit. */
    private static final double INK_TOLERANCE = 1.0 / 256;

    /** A text with more than one glyph, so that tracking changes its width. */
    private static final String TRACKED_TEXT = "17.";

    /** A text whose glyphs stand closer together with kerning than without it. */
    private static final String KERNED_TEXT = "AV";

    private record InkCase(String description, String text, Map<TextAttribute, ?> attributes) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<InkCase> inkCases() {
        return Stream.of(
            new InkCase("no tracking", TRACKED_TEXT, Map.of(TextAttribute.TRACKING, 0f)),
            new InkCase("tracking", TRACKED_TEXT, Map.of(TextAttribute.TRACKING, TRACKING)),
            new InkCase(
                "kerning", KERNED_TEXT, Map.of(TextAttribute.KERNING, TextAttribute.KERNING_ON)
            )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("inkCases")
    void testTheInkOfASmallFontIsThatOfALargeSizeScaledDown(InkCase inkCase) {
        var text = inkCase.text();
        var font = LocalFonts.load("C059-Italic.otf", SMALL_SIZE).deriveFont(inkCase.attributes());
        var painted = paintedInk(text, font.deriveFont(LARGE_SIZE));
        var scale = SMALL_SIZE / LARGE_SIZE;

        var ink = TextMeasurement.inkBounds(text, font);

        assertThat(ink.leftBearing()).isCloseTo(painted.getX() * scale, within(INK_TOLERANCE));
        assertThat(ink.aboveBaseline()).isCloseTo(-painted.getY() * scale, within(INK_TOLERANCE));
        assertThat(ink.width()).isCloseTo(painted.getWidth() * scale, within(INK_TOLERANCE));
        assertThat(ink.height()).isCloseTo(painted.getHeight() * scale, within(INK_TOLERANCE));
    }

    /** @return the box of the pixels that the text paints, relative to its drawing origin */
    private static Rectangle paintedInk(String text, Font font) {
        var size = font.getSize();
        var originX = ROOM_LEFT * size;
        var baselineY = ROOM_ABOVE * size;
        var image = new BufferedImage(
            (ROOM_LEFT + ROOM_RIGHT) * size,
            (ROOM_ABOVE + ROOM_BELOW) * size,
            BufferedImage.TYPE_BYTE_GRAY);
        var graphics = image.createGraphics();

        try {
            GraphicUtils.setRenderingHints(graphics);
            graphics.setColor(Color.WHITE);
            graphics.setFont(font);
            graphics.drawString(text, originX, baselineY);
        } finally {
            graphics.dispose();
        }

        var ink = new Rectangle(-1, -1);
        var raster = image.getRaster();

        for (var y = 0; y < image.getHeight(); y++) {
            for (var x = 0; x < image.getWidth(); x++) {
                if (raster.getSample(x, y, 0) > 0) {
                    // Rectangle.add of a point does not take in the pixel right of and below it.
                    ink = ink.union(new Rectangle(x, y, 1, 1));
                }
            }
        }

        ink.translate(-originX, -baselineY);

        return ink;
    }

    @Test
    void testTheInkOfATrackedFontHoldsItsTracking() {
        var font = LocalFonts.load("C059-Italic.otf", SMALL_SIZE);
        var tracked = font.deriveFont(Map.of(TextAttribute.TRACKING, TRACKING));
        var gapCount = TRACKED_TEXT.length() - 1;

        var widening = TextMeasurement.inkBounds(TRACKED_TEXT, tracked).width()
            - TextMeasurement.inkBounds(TRACKED_TEXT, font).width();

        assertThat(widening).isCloseTo(gapCount * TRACKING * SMALL_SIZE, within(INK_TOLERANCE));
    }

    private record WidestLineCase(String description, String text, double expectedAdvance) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("widestLineCases")
    void testWidestLineAdvanceIsThatOfTheWidestLineAndZeroWithNoCharacters(WidestLineCase testCase) {
        assertThat(TextMeasurement.widestLineAdvance(FONT, testCase.text()))
            .isEqualTo(testCase.expectedAdvance());
    }

    static Stream<WidestLineCase> widestLineCases() {
        var wideAdvance = TextMeasurement.textAdvance(FONT, WIDE_LINE);

        return Stream.of(
            new WidestLineCase(
                "the widest line is not the first",
                NARROW_LINE + "\n" + WIDE_LINE + "\n" + NARROW_LINE, wideAdvance
            ),
            new WidestLineCase(
                "an empty line stands between two others",
                NARROW_LINE + "\n\n" + WIDE_LINE, wideAdvance
            ),
            new WidestLineCase("the text is empty", "", 0),
            new WidestLineCase("the text holds only line breaks", "\n\n", 0)
        );
    }
}
