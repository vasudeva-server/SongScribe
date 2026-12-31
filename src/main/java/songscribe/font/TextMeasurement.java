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

import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics2D;
import java.awt.GraphicsEnvironment;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.font.TextLayout;
import java.awt.geom.Rectangle2D;
import java.awt.image.BufferedImage;
import java.text.AttributedString;
import javax.swing.JComponent;

import songscribe.dom.DocumentScale;
import songscribe.dom.Ss;
import songscribe.error.RuntimeError;
import songscribe.util.RenderingQuality;

/**
 * Every text measurement the application makes.
 * <p>
 * A query here answers exactly one of three questions, and they are not interchangeable:
 * <b>advance</b> (how far the pen moves), <b>ink</b> (where the marks land, which can overshoot
 * the advance or start before the drawing origin), or <b>the font's own vertical design</b>
 * (ascent, descent, leading). Sizing a box from the advance where ink is meant clips the glyph.
 * <p>
 * Every answer comes from one measuring instrument, and a second one must not exist: metrics
 * taken without the fractional-metrics hint that {@link RenderingQuality#apply} turns
 * on wrap a paragraph at a different word than the paint pass does.
 * <p>
 * An answer is in the unit the measured font was sized in, which a query cannot know: a font
 * sized in staff spaces answers in staff spaces, and one sized in document pixels answers in
 * document pixels. Text is measured at document scale with no view, so one layout holds at every
 * zoom; a measurement taken off a live {@code Graphics2D} is valid only at that paint pass's
 * zoom, so it is drawn from at once and never stored or fed into layout.
 * <p>
 * Text that is measured here and later drawn is also <em>shaped</em> here, through
 * {@link #glyphVector} and {@link #textLayout}.
 */
public final class TextMeasurement {

    /**
     * Deliberately never disposed: it is the application's measuring instrument.
     */
    private static final Graphics2D MEASURING_GRAPHICS;

    /**
     * Package-private on purpose: every use crossing the package boundary goes through a named
     * query ({@link #glyphVector}, {@link #textLayout}, {@link #textAdvance} and the rest).
     */
    static final FontRenderContext SCREEN_FRC;

    private static final int INK_MEASURE_ENLARGEMENT = 64;

    static {
        if (GraphicsEnvironment.isHeadless()) {
            MEASURING_GRAPHICS = new BufferedImage(1, 1, BufferedImage.TYPE_INT_ARGB).createGraphics();
        } else {
            var config = GraphicsEnvironment.getLocalGraphicsEnvironment()
                .getDefaultScreenDevice()
                .getDefaultConfiguration();
            MEASURING_GRAPHICS = config.createCompatibleImage(1, 1).createGraphics();
        }

        RenderingQuality.apply(MEASURING_GRAPHICS);
        SCREEN_FRC = MEASURING_GRAPHICS.getFontRenderContext();
    }

    private TextMeasurement() {}

    /**
     * A vector built under another context shifts glyph ink against everything measured through
     * this class. The visual bounds of the vector are rounded to a 64th of the unit that the font is
     * sized in, so they are not the extent of the ink, which {@link #inkBounds} gives.
     *
     * @param text may be empty, which yields a vector of no glyphs
     */
    public static GlyphVector glyphVector(String text, Font font) {
        // Font.createGlyphVector does not apply kerning.
        return font.layoutGlyphVector(
            SCREEN_FRC, text.toCharArray(), 0, text.length(), Font.LAYOUT_LEFT_TO_RIGHT);
    }

    /**
     * @param text must carry a font attribute and must not be empty
     */
    public static TextLayout textLayout(AttributedString text) {
        return new TextLayout(text.getIterator(), SCREEN_FRC);
    }

    /**
     * The advance, not the ink.
     *
     * @param text a single line of text, which must not be empty
     */
    public static double textAdvance(Font font, String text) {
        return new TextLayout(text, font, SCREEN_FRC).getAdvance();
    }

    /**
     * The advance, not the ink: centering an ink width against a pen origin displaces the text by
     * the left side bearing of its first glyph.
     *
     * @param text lines separated by {@code \n}, any of which may be empty
     * @return 0 when no line holds a character
     */
    public static double widestLineAdvance(Font font, String text) {
        var widestAdvance = 0d;

        for (var line : text.split("\n")) {
            if (!line.isEmpty()) {
                widestAdvance = Math.max(widestAdvance, textAdvance(font, line));
            }
        }

        return widestAdvance;
    }

    /**
     * @param font sized in document pixels
     * @param text a single line of text, which must not be empty
     */
    public static Ss textWidthSs(Font font, String text) {
        return new Ss(DocumentScale.pxToSs(textAdvance(font, text)));
    }

    /**
     * @param font sized in document pixels
     * @param text empty yields {@link LyricBoxMetrics#EMPTY}
     */
    public static LyricBoxMetrics lyricBoxMetricsSs(Font font, String text) {
        if (text.isEmpty()) {
            return LyricBoxMetrics.EMPTY;
        }

        var layout = new TextLayout(text, font, SCREEN_FRC);
        var bounds = layout.getBounds();
        return new LyricBoxMetrics(
            DocumentScale.pxToSs(layout.getAdvance()),
            DocumentScale.pxToSs(bounds.getX()),
            DocumentScale.pxToSs(bounds.getX() + bounds.getWidth())
        );
    }

    /**
     * @param text must not be empty: empty text is shown as a fatal error and the application exits
     * @return the extent of the ink
     * @invariant the extent is that of the glyphs painted at any zoom, kerning and tracking
     *     included, also for a font sized at a few units
     */
    public static InkBounds inkBounds(String text, Font font) {
        if (text.isEmpty()) {
            throw RuntimeError.exit("cannot measure the ink of empty text");
        }

        // The outline of a glyph is rounded to a 64th of a unit of the size it is shaped at, so it is
        // shaped at a large size. Painting a scaled glyph does not round in this way.
        var enlargedFont = font.deriveFont(font.getSize2D() * INK_MEASURE_ENLARGEMENT);
        var enlarged = new TextLayout(text, enlargedFont, SCREEN_FRC).getBounds();

        return new InkBounds(new Rectangle2D.Double(
            enlarged.getX() / INK_MEASURE_ENLARGEMENT,
            enlarged.getY() / INK_MEASURE_ENLARGEMENT,
            enlarged.getWidth() / INK_MEASURE_ENLARGEMENT,
            enlarged.getHeight() / INK_MEASURE_ENLARGEMENT));
    }

    /**
     * Measure through this rather than a component's own {@link JComponent#getFontMetrics(Font)},
     * which lacks the fractional-metrics hint and so can wrap at a different word than the paint
     * pass.
     */
    public static FontMetrics fontMetrics(Font font) {
        return MEASURING_GRAPHICS.getFontMetrics(font);
    }

    /**
     * @param metrics   the metrics of the font the block is set in
     * @param lineCount the number of lines in the block, at least 1
     * @return the block's tight height in the units {@code metrics} answers in: each line is
     *     ascent + descent tall, with the font's leading only between lines, never below the last
     *     descender
     */
    public static int textBlockHeight(FontMetrics metrics, int lineCount) {
        var glyphHeight = metrics.getAscent() + metrics.getDescent();
        return lineCount * glyphHeight + (lineCount - 1) * metrics.getLeading();
    }

    /**
     * @param font sized in document pixels
     */
    public static Ss fontAscentSs(Font font) {
        return new Ss(DocumentScale.pxToSs(font.getLineMetrics("", SCREEN_FRC).getAscent()));
    }

    /**
     * @param font sized in document pixels
     */
    public static Ss fontDescentSs(Font font) {
        return new Ss(DocumentScale.pxToSs(font.getLineMetrics("", SCREEN_FRC).getDescent()));
    }

    /**
     * @param font sized in document pixels
     * @return the space that the font asks for between the descent of one line and the ascent of the
     *     next
     */
    public static Ss fontLeadingSs(Font font) {
        return new Ss(DocumentScale.pxToSs(font.getLineMetrics("", SCREEN_FRC).getLeading()));
    }

}
