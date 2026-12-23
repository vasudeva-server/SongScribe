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
import songscribe.dom.SyllableText;
import songscribe.font.LocalFonts;
import songscribe.font.LyricBoxMetrics;
import songscribe.font.SourceSans3Font;
import songscribe.font.TextMeasurement;

/**
 * A lyrics font and everything measured from it. All its values come from the one font, so the
 * renderer draws in the font that layout measured.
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

    /**
     * @param lyricsFont sized in document pixels
     */
    public static LyricFontMetrics forFont(Font lyricsFont) {
        return new LyricFontMetrics(lyricsFont);
    }

    /**
     * @return the font these metrics were built for, sized in document pixels
     */
    public Font lyricsFont() {
        return lyricsFont;
    }

    /** The lyrics font sized in staff spaces. */
    public Font scaledLyricsFont() {
        return scaledLyricsFont;
    }

    /**
     * Layout measures and the renderer draws the "?" for a missing lyric in this font, so the box
     * matches the drawn glyph. It is sized in document pixels.
     */
    public Font placeholderFont() {
        return placeholderFont;
    }

    public double placeholderWidthSs() {
        return placeholderWidthSs;
    }

    public LyricWidths widths() {
        return widths;
    }

    public LyricRowGeometry rowGeometry() {
        return rowGeometry;
    }

    public double lyricBoxWidthSs(SyllableText text) {
        return textWidthSs(text.value());
    }

    public double firstGraphemeWidthSs(SyllableText text) {
        var value = text.value();
        var graphemes = BreakIterator.getCharacterInstance();
        graphemes.setText(value);
        return textWidthSs(value.substring(0, graphemes.next()));
    }

    private double textWidthSs(String text) {
        return TextMeasurement.textWidthSs(lyricsFont, text).value();
    }

    /**
     * The box includes the glyph overhang, which the advance-only {@link #lyricBoxWidthSs} leaves
     * out.
     *
     * @param text may be empty, which yields {@link LyricBoxMetrics#EMPTY}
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
