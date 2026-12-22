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
import java.text.BreakIterator;
import java.util.HashMap;
import java.util.Map;
import javax.swing.JTextField;

import songscribe.dom.DocumentScale;
import songscribe.dom.Ss;
import songscribe.font.LocalFonts;
import songscribe.font.LyricBoxMetrics;
import songscribe.font.ReferenceInk;
import songscribe.font.SourceSans3Font;
import songscribe.font.TextMeasurement;

/**
 * Lyrics-font-derived values computed once per relayout rather than per element.
 */
public final class LyricRenderMetrics {

    public static final double HYPHEN_WIDENING_FACTOR = 1.75;

    private final Font lyricsFont;
    private final Font scaledLyricsFont;
    private final Font placeholderFont;
    private final double placeholderWidthSs;
    private final double hyphenWidthSs;
    private final LyricLayoutBuilder.Widths layoutWidths;
    private final LyricRowGeometry rowGeometry;

    private LyricRenderMetrics(Font lyricsFont) {
        this.lyricsFont = lyricsFont;
        scaledLyricsFont = DocumentScale.fontSizedInSs(lyricsFont);
        // SemiBold so the mark stands out from the lyrics; the face ships with the
        // application, so every document draws the mark at the same weight.
        placeholderFont = LocalFonts.load(SourceSans3Font.STYLE_SEMIBOLD, lyricsFont.getSize2D());
        placeholderWidthSs =
            TextMeasurement.textWidthSs(placeholderFont, LyricLayoutBuilder.PLACEHOLDER_TEXT).value();
        hyphenWidthSs = TextMeasurement.textWidthSs(lyricsFont, "-").value();
        layoutWidths = new LyricLayoutBuilder.Widths(
            TextMeasurement.textWidthSs(lyricsFont, " ").value(),
            HYPHEN_WIDENING_FACTOR * hyphenWidthSs);
        var lyricInk = lyricInk(lyricsFont);
        rowGeometry = new LyricRowGeometry(
            lyricInk.heightSs(),
            LineSpacing.LYRICS_ROW_MARGIN_SS + lyricInk.aboveBaselineSs());
    }

    public static LyricRenderMetrics forFont(Font lyricsFont) {
        return new LyricRenderMetrics(lyricsFont);
    }

    /** In unscaled (pixel-size) units. */
    public Font lyricsFont() {
        return lyricsFont;
    }

    /** The lyrics font scaled to staff-space units. */
    public Font scaledLyricsFont() {
        return scaledLyricsFont;
    }

    /**
     * Layout measures and the renderer draws the "?" for a missing lyric in this font, so the box
     * matches the drawn glyph.
     */
    public Font placeholderFont() {
        return placeholderFont;
    }

    /** The width of the "?" for a missing lyric in {@link #placeholderFont()}. */
    public double placeholderWidthSs() {
        return placeholderWidthSs;
    }

    public double hyphenWidthSs() {
        return hyphenWidthSs;
    }

    public double spaceWidthSs() {
        return layoutWidths.spaceWidthSs();
    }

    public LyricLayoutBuilder.Widths layoutWidths() {
        return layoutWidths;
    }

    public LyricRowGeometry rowGeometry() {
        return rowGeometry;
    }

    public double preferredHyphenCellWidthSs() {
        return layoutWidths.hyphenCellWidthSs();
    }

    public double lyricBoxWidthSs(String text) {
        if (text.isEmpty()) {
            return 0.0;
        }

        return TextMeasurement.textWidthSs(lyricsFont, text).value();
    }

    /**
     * A grace note anchors only the first grapheme cluster on its notehead.
     */
    public double firstGraphemeWidthSs(String text) {
        if (text.isEmpty()) {
            return 0.0;
        }

        var graphemes = BreakIterator.getCharacterInstance();
        graphemes.setText(text);
        var firstBoundary = graphemes.next();

        if (firstBoundary == BreakIterator.DONE) {
            return lyricBoxWidthSs(text);
        }

        return lyricBoxWidthSs(text.substring(0, firstBoundary));
    }

    /**
     * Includes glyph overhang; plain layout callers want the advance-only {@link #lyricBoxWidthSs}.
     *
     * @param text the lyric text; empty yields {@link LyricBoxMetrics#EMPTY}
     */
    public LyricBoxMetrics lyricBoxMetricsSs(String text) {
        return TextMeasurement.lyricBoxMetricsSs(lyricsFont, text);
    }

    /**
     * Deliberately not {@link LyricRowGeometry#lyricBoxHeightSs}: {@link JTextField} lays out from
     * the font-wide ascent and descent, so sizing the editor from ink would clip glyphs mid-edit.
     */
    public Ss editorBoxHeightSs() {
        return new Ss(
            TextMeasurement.fontAscentSs(lyricsFont).value()
                + TextMeasurement.fontDescentSs(lyricsFont).value()
        );
    }

    private static final String LYRIC_EXTENT_REFERENCE = "Ājyg";

    private record FontInfo(String psName, float size) {}

    private static final Map<FontInfo, ReferenceInk> lyricInkCache = new HashMap<>();

    private static ReferenceInk lyricInk(Font font) {
        return lyricInkCache.computeIfAbsent(
            new FontInfo(font.getPSName(), font.getSize2D()),
            _ -> ReferenceInk.from(LYRIC_EXTENT_REFERENCE, font));
    }
}
