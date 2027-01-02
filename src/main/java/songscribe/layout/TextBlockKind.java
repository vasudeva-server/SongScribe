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
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.DocumentScale;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.font.FontKey;

/**
 * The text blocks below the staves, in their order down the score. Each is a block of its own,
 * because a page can break between any two of them.
 */
public enum TextBlockKind {

    UNDER_LYRICS(
        SpaceAbove.UNDER_LYRICS,
        song -> songText(song, song.getUnderLyrics(), FontKey.BLOCK_TEXT)
    ),

    BANGLA(
        SpaceAbove.BANGLA,
        song -> songText(song, song.getBanglaLyrics(), FontKey.BANGLA)
    ),

    TRANSLATION(
        SpaceAbove.TRANSLATION,
        TextBlockKind::translation
    ),

    FOOTNOTES(
        SpaceAbove.FOOTNOTES,
        song -> footnotes(
            song.getFootnotes(), song.getFonts().getFont(FontKey.FOOTNOTE), song.getLineWidthSs())
    );

    /** A longer line of running text is hard to read. */
    public static final int MAX_FOOTNOTE_WIDTH_EMS = 30;

    /**
     * The one kind that stands at the bottom of the last page, whatever space is above it. Every other
     * kind follows the staves and the blocks before it.
     */
    public static final TextBlockKind PINNED_TO_LAST_PAGE = FOOTNOTES;

    private static final class SpaceAbove {

        private static final Ss UNDER_LYRICS = new Ss(0);
        private static final Ss BANGLA = new Ss(2.0);
        private static final Ss TRANSLATION = new Ss(2.0);
        private static final Ss FOOTNOTES = new Ss(5.0);
    }

    private static final double HEADER_GAP_FONT_SIZE_DIVISOR = 4;

    private final Ss spaceAbove;

    private final Function<Song, MeasuredText> measure;

    TextBlockKind(Ss spaceAbove, Function<Song, MeasuredText> measure) {
        this.spaceAbove = spaceAbove;
        this.measure = measure;
    }

    /** @return {@code null} when the song has no text for this block, which then takes no space */
    public @Nullable ScoreTextBlock block(Song song) {
        var text = measure.apply(song);

        return text.lines().isEmpty() ? null : new ScoreTextBlock(text, spaceAbove);
    }

    /**
     * The lines share one left edge. The text is at most {@value #MAX_FOOTNOTE_WIDTH_EMS} ems of
     * {@code font} wide and never wider than {@code lineWidth}, except for a single word that is too
     * wide, which is not split. A line breaks inside a typed line only where the next word would pass
     * that width.
     *
     * @param font sized in document pixels
     */
    public static MeasuredText footnotes(String text, Font font, Ss lineWidth) {
        var maxWidthSs = DocumentScale.pxToSs(MAX_FOOTNOTE_WIDTH_EMS * font.getSize2D());

        return MeasuredText.paragraphs(text, font, new Ss(Math.min(maxWidthSs, lineWidth.value())));
    }

    private static MeasuredText songText(Song song, String text, FontKey fontKey) {
        return MeasuredText.of(text, song.getFonts().getFont(fontKey));
    }

    private static MeasuredText translation(Song song) {
        var body = songText(song, song.getTranslatedLyrics(), FontKey.BLOCK_TEXT);

        if (!song.hasTranslation()) {
            return body;
        }

        var bodyFont = song.getFonts().getFont(FontKey.BLOCK_TEXT);
        var fontSizeDocPx = bodyFont.getSize2D();
        var header = MeasuredText.of(
            translationHeader(song), bodyFont.deriveFont(Font.BOLD, fontSizeDocPx));
        var gap = new Ss(DocumentScale.pxToSs(fontSizeDocPx / HEADER_GAP_FONT_SIZE_DIVISOR));

        return MeasuredText.headed(new MeasuredText.Headed(header, gap, body));
    }

    private static String translationHeader(Song song) {
        var key = song.getMetadata().attribution().unofficialTranslation()
            ? Strings.TRANSLATION_HEADER_UNOFFICIAL
            : Strings.TRANSLATION_HEADER_OFFICIAL;

        return key.get();
    }
}
