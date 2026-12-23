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
import javax.swing.JTextField;

import songscribe.dom.DocumentScale;
import songscribe.dom.Ss;
import songscribe.font.LocalFonts;
import songscribe.font.LyricBoxMetrics;
import songscribe.font.SourceSans3Font;
import songscribe.font.TextMeasurement;

/**
 * Lyrics-font-derived values computed once per relayout rather than per element.
 */
public final class LyricFontMetrics {

    public static final String PLACEHOLDER_TEXT = "?";

    private final Font lyricsFont;
    private final Font scaledLyricsFont;
    private final Font placeholderFont;
    private final double placeholderWidthSs;
    private final LyricWidths widths;
    private final LyricRowGeometry rowGeometry;

    private LyricFontMetrics(Font lyricsFont) {
        this.lyricsFont = lyricsFont;
        scaledLyricsFont = DocumentScale.fontSizedInSs(lyricsFont);
        // SemiBold so the mark stands out from the lyrics; the face ships with the
        // application, so every document draws the mark at the same weight.
        placeholderFont = LocalFonts.load(SourceSans3Font.STYLE_SEMIBOLD, lyricsFont.getSize2D());
        placeholderWidthSs = TextMeasurement.textWidthSs(placeholderFont, PLACEHOLDER_TEXT).value();
        widths = LyricWidths.forFont(lyricsFont);
        rowGeometry = LyricRowGeometry.forFont(lyricsFont);
    }

    public static LyricFontMetrics forFont(Font lyricsFont) {
        return new LyricFontMetrics(lyricsFont);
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

    public LyricWidths widths() {
        return widths;
    }

    public LyricRowGeometry rowGeometry() {
        return rowGeometry;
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
}
