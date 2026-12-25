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

package songscribe.ui.renderer;

import java.awt.BasicStroke;
import java.awt.Color;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.AffineTransform;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;
import songscribe.util.GraphicUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * A replay of recorded ink paints what the painter paints directly, and the ink bounds cover it. The
 * comparison is of pixels, to within {@value #PIXEL_SLACK} pixel, because a replay fills the outline
 * of a stroke or a text that a direct drawing rasterizes in its own way.
 */
class DisplayListTest extends UnitTest {

    private static final int IMAGE_SIZE_PX = 400;
    private static final double PX_PER_SS = 20;
    private static final int PIXEL_SLACK = 1;

    // A pixel that one image covers this much must be covered at least faintly in the other.
    private static final int SOLID_ALPHA = 192;
    private static final int FAINT_ALPHA = 32;

    private static final double TOLERANCE_SS = 0.0001;

    private static final int LOW = -4;
    private static final int HIGH = 4;
    private static final int SPAN = HIGH - LOW;
    private static final int ROUNDING = 3;
    private static final int ARC_START_DEGREES = 30;
    private static final int ARC_SWEEP_DEGREES = 200;
    private static final float WIDE_STROKE_SS = 1.2f;
    private static final float NARROW_STROKE_SS = 0.3f;
    private static final double ANGLE_RADIANS = Math.PI / 6;
    private static final double STRETCH = 1.5;
    private static final double SHEAR = 0.4;
    private static final float TEXT_SIZE_SS = 4;
    private static final float GLYPH_SIZE_FACTOR = 1.5f;

    // A star whose outline crosses itself, so that the winding rule decides what is filled.
    private static final int[] STAR_XS = {0, 3, -4, 4, -3};
    private static final int[] STAR_YS = {-4, 4, -1, -1, 4};

    private record PainterCase(String description, Consumer<Graphics2D> painter) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<PainterCase> painterCases() {
        var box = new Rectangle2D.Double(LOW, LOW, SPAN, HIGH);
        var music = BravuraFont.font();
        var largeMusic = music.deriveFont(music.getSize2D() * GLYPH_SIZE_FACTOR);
        var text = new Font(Font.DIALOG, Font.PLAIN, 1).deriveFont(TEXT_SIZE_SS);
        var clef = SMuFLGlyph.G_CLEF.asString();
        var noteheads = SMuFLGlyph.NOTEHEAD_BLACK.asString() + SMuFLGlyph.NOTEHEAD_HALF.asString();

        return Stream.of(
            new PainterCase("fill", g2 -> g2.fill(new Ellipse2D.Double(LOW, LOW, SPAN, HIGH))),
            new PainterCase("draw with a wide stroke", g2 -> {
                g2.setStroke(new BasicStroke(WIDE_STROKE_SS));
                g2.draw(box);
            }),
            new PainterCase("stroke under a rotation and an uneven scale", g2 -> {
                g2.rotate(ANGLE_RADIANS);
                g2.scale(STRETCH, 1 / STRETCH);
                g2.setStroke(new BasicStroke(WIDE_STROKE_SS));
                g2.draw(box);
            }),
            new PainterCase("transform and stroke changed between two drawings", g2 -> {
                g2.setStroke(new BasicStroke(NARROW_STROKE_SS));
                g2.draw(box);
                g2.translate(1.0, HIGH);
                g2.shear(SHEAR, 0);
                g2.setStroke(new BasicStroke(WIDE_STROKE_SS));
                g2.draw(box);
            }),
            new PainterCase("concatenated and replaced transforms", g2 -> {
                g2.translate(1, 1);
                g2.rotate(ANGLE_RADIANS, 1, 1);
                g2.fill(box);

                var transform = g2.getTransform();
                transform.concatenate(AffineTransform.getTranslateInstance(0, HIGH));
                g2.setTransform(transform);
                g2.fill(box);

                g2.transform(AffineTransform.getScaleInstance(1 / STRETCH, STRETCH));
                g2.draw(box);
            }),
            new PainterCase("drawing on a copy, then on the original", g2 -> {
                g2.translate(LOW, 0);
                var copy = (Graphics2D) g2.create();
                copy.translate(HIGH, LOW);
                copy.fillRect(0, 0, HIGH, HIGH);
                copy.dispose();
                g2.fillRect(0, 0, HIGH, HIGH);
            }),
            new PainterCase("drawLine", g2 -> g2.drawLine(LOW, LOW, HIGH, HIGH)),
            new PainterCase("drawRect", g2 -> g2.drawRect(LOW, LOW, SPAN, SPAN)),
            new PainterCase("fillRect", g2 -> g2.fillRect(LOW, LOW, SPAN, HIGH)),
            new PainterCase("drawRoundRect",
                g2 -> g2.drawRoundRect(LOW, LOW, SPAN, SPAN, ROUNDING, ROUNDING)),
            new PainterCase("fillRoundRect",
                g2 -> g2.fillRoundRect(LOW, LOW, SPAN, SPAN, ROUNDING, ROUNDING)),
            new PainterCase("drawOval", g2 -> g2.drawOval(LOW, LOW, SPAN, HIGH)),
            new PainterCase("fillOval", g2 -> g2.fillOval(LOW, LOW, SPAN, HIGH)),
            new PainterCase("drawArc",
                g2 -> g2.drawArc(LOW, LOW, SPAN, SPAN, ARC_START_DEGREES, ARC_SWEEP_DEGREES)),
            new PainterCase("fillArc",
                g2 -> g2.fillArc(LOW, LOW, SPAN, SPAN, ARC_START_DEGREES, ARC_SWEEP_DEGREES)),
            new PainterCase("drawPolyline", g2 -> g2.drawPolyline(STAR_XS, STAR_YS, STAR_XS.length)),
            new PainterCase("drawPolygon", g2 -> g2.drawPolygon(STAR_XS, STAR_YS, STAR_XS.length)),
            new PainterCase("fillPolygon that crosses itself",
                g2 -> g2.fillPolygon(STAR_XS, STAR_YS, STAR_XS.length)),
            new PainterCase("music glyph at int coordinates", g2 -> {
                g2.setFont(music);
                g2.drawString(clef, 1, 1);
            }),
            new PainterCase("music glyph at another size under a transform", g2 -> {
                g2.setFont(largeMusic);
                g2.rotate(ANGLE_RADIANS);
                g2.drawString(clef, -1.0f, 1.0f);
            }),
            new PainterCase("glyph of a slanted music font", g2 -> {
                g2.setFont(music.deriveFont(Font.ITALIC));
                g2.drawString(clef, 0, 0);
            }),
            new PainterCase("two music glyphs in one string", g2 -> {
                g2.setFont(music);
                g2.drawString(noteheads, LOW, 0);
            }),
            new PainterCase("text", g2 -> {
                g2.setFont(text);
                g2.drawString("Ag", LOW, 1);
            }),
            new PainterCase("glyph vector", g2 -> {
                var glyphVector = text.createGlyphVector(g2.getFontRenderContext(), "Ag");
                g2.drawGlyphVector(glyphVector, LOW, 1);
            })
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("painterCases")
    void testAReplayPaintsWhatThePainterDrew(PainterCase testCase) {
        var direct = image(testCase.painter());
        var list = DisplayList.record(testCase.painter()::accept);
        var replayed = image(g2 -> list.replay(g2, Color.BLACK));

        assertThat(uncoveredPixels(direct, replayed)).as("drawn but not replayed").isZero();
        assertThat(uncoveredPixels(replayed, direct)).as("replayed but not drawn").isZero();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("painterCases")
    void testTheInkBoundsCoverEverythingThatAReplayPaints(PainterCase testCase) {
        var list = DisplayList.record(testCase.painter()::accept);
        var replayed = image(g2 -> list.replay(g2, Color.BLACK));

        var boundsSs = list.inkBoundsSs();
        assertThat(boundsSs).isNotNull();

        var covered = image(g2 -> {
            var slackSs = PIXEL_SLACK / PX_PER_SS;
            g2.fill(new Rectangle2D.Double(
                boundsSs.leftSs() - slackSs,
                boundsSs.topSs() - slackSs,
                boundsSs.widthSs() + 2 * slackSs,
                boundsSs.heightSs() + 2 * slackSs));
        });

        assertThat(uncoveredPixels(replayed, covered)).isZero();
    }

    @ParameterizedTest
    @EnumSource
    void testAGlyphOfTheMusicFontCountsAsItsMetadataBox(SMuFLGlyph glyph) {
        var font = BravuraFont.font().deriveFont(BravuraFont.font().getSize2D() * GLYPH_SIZE_FACTOR);

        var list = DisplayList.record(g2 -> {
            g2.setFont(font);
            g2.translate(LOW, HIGH);
            g2.drawString(glyph.asString(), 0, 0);
        });

        var expectedSs = SMuFLMetadata.bboxSs(glyph)
            .scale(font.getSize2D() / BravuraFont.SIZE_SS)
            .translateXSs(LOW)
            .translateYSs(HIGH);
        var boundsSs = list.inkBoundsSs();
        assertThat(boundsSs).isNotNull();
        assertThat(boundsSs.leftSs()).isCloseTo(expectedSs.leftSs(), within(TOLERANCE_SS));
        assertThat(boundsSs.topSs()).isCloseTo(expectedSs.topSs(), within(TOLERANCE_SS));
        assertThat(boundsSs.rightSs()).isCloseTo(expectedSs.rightSs(), within(TOLERANCE_SS));
        assertThat(boundsSs.bottomSs()).isCloseTo(expectedSs.bottomSs(), within(TOLERANCE_SS));
    }

    /** An image of what {@code painter} draws, in staff spaces about the center of the image. */
    private static BufferedImage image(Consumer<Graphics2D> painter) {
        var image = new BufferedImage(IMAGE_SIZE_PX, IMAGE_SIZE_PX, BufferedImage.TYPE_INT_ARGB);
        var g2 = image.createGraphics();
        GraphicUtils.setRenderingHints(g2);
        g2.translate(IMAGE_SIZE_PX / 2, IMAGE_SIZE_PX / 2);
        g2.scale(PX_PER_SS, PX_PER_SS);
        painter.accept(g2);
        g2.dispose();

        return image;
    }

    /**
     * How many solid pixels of {@code ink} have no pixel of {@code other} within
     * {@value #PIXEL_SLACK}. Fails if {@code ink} has no solid pixel, which would compare nothing.
     */
    private static int uncoveredPixels(BufferedImage ink, BufferedImage other) {
        var solid = 0;
        var uncovered = 0;

        for (var x = 0; x < IMAGE_SIZE_PX; x++) {
            for (var y = 0; y < IMAGE_SIZE_PX; y++) {
                if (alpha(ink, x, y) < SOLID_ALPHA) {
                    continue;
                }

                solid++;

                if (!hasInkNear(other, x, y)) {
                    uncovered++;
                }
            }
        }

        assertThat(solid).as("solid pixels").isPositive();

        return uncovered;
    }

    private static boolean hasInkNear(BufferedImage image, int x, int y) {
        for (var i = Math.max(0, x - PIXEL_SLACK); i <= Math.min(IMAGE_SIZE_PX - 1, x + PIXEL_SLACK); i++) {
            for (var j = Math.max(0, y - PIXEL_SLACK); j <= Math.min(IMAGE_SIZE_PX - 1, y + PIXEL_SLACK); j++) {
                if (alpha(image, i, j) >= FAINT_ALPHA) {
                    return true;
                }
            }
        }

        return false;
    }

    private static int alpha(BufferedImage image, int x, int y) {
        return new Color(image.getRGB(x, y), true).getAlpha();
    }
}
