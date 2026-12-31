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
import songscribe.font.PageFont;
import songscribe.layout.ScoreTextBlock.Centering;

/**
 * The text blocks below the staves, in their order down the score. Each is a block of its own,
 * because a page can break between any two of them.
 */
public enum TextBlockKind {

    UNDER_LYRICS(
        Position.FLOW,
        SpaceAbove.UNDER_LYRICS,
        Centering.WHOLE_WIDTH,
        song -> songText(song, song.getUnderLyrics(), FontKey.LYRICS)
    ),

    BANGLA(
        Position.FLOW,
        SpaceAbove.BANGLA,
        Centering.WHOLE_WIDTH,
        song -> songText(song, song.getBanglaLyrics(), FontKey.BANGLA)
    ),

    TRANSLATION(
        Position.FLOW,
        SpaceAbove.TRANSLATION,
        Centering.WHOLE_WIDTH,
        TextBlockKind::translation
    ),

    FOOTNOTES(
        Position.PINNED_TO_LAST_PAGE,
        SpaceAbove.FOOTNOTES,
        Centering.AT_MOST_TWO_THIRDS_OF_LINE,
        song -> songText(song, song.getFootnotes(), FontKey.FOOTNOTE)
    ),

    COPYRIGHT(
        Position.PINNED_TO_LAST_PAGE,
        SpaceAbove.COPYRIGHT,
        Centering.WHOLE_WIDTH,
        _ -> MeasuredText.of(Strings.SONG_COPYRIGHT_NOTICE.get(), PageFont.COPYRIGHT.font())
    );

    public enum Position {

        /** After the staves and the blocks before it. */
        FLOW,

        /** At the bottom of the last page, whatever space is above it. */
        PINNED_TO_LAST_PAGE
    }

    private static final class SpaceAbove {

        private static final Ss UNDER_LYRICS = new Ss(0);
        private static final Ss BANGLA = new Ss(2.0);
        private static final Ss TRANSLATION = new Ss(2.0);
        private static final Ss FOOTNOTES = new Ss(5.0);
        private static final Ss COPYRIGHT = new Ss(2.0);
    }

    private static final double HEADER_GAP_FONT_SIZE_DIVISOR = 4;

    private final Position position;

    private final Ss spaceAbove;

    private final Centering centering;

    private final Function<Song, MeasuredText> measure;

    TextBlockKind(Position position, Ss spaceAbove, Centering centering, Function<Song, MeasuredText> measure) {
        this.position = position;
        this.spaceAbove = spaceAbove;
        this.centering = centering;
        this.measure = measure;
    }

    public Position position() {
        return position;
    }

    /** @return {@code null} when the song has no text for this block, which then takes no space */
    public @Nullable ScoreTextBlock block(Song song) {
        var text = measure.apply(song);

        return text.lines().isEmpty() ? null : new ScoreTextBlock(text, spaceAbove, centering);
    }

    private static MeasuredText songText(Song song, String text, FontKey fontKey) {
        return MeasuredText.of(text, song.getFonts().getFont(fontKey));
    }

    private static MeasuredText translation(Song song) {
        var body = songText(song, song.getTranslatedLyrics(), FontKey.LYRICS);

        if (!song.hasTranslation()) {
            return body;
        }

        var lyricsFont = song.getFonts().getFont(FontKey.LYRICS);
        var fontSizeDocPx = lyricsFont.getSize2D();
        var header = MeasuredText.of(
            translationHeader(song), lyricsFont.deriveFont(Font.BOLD, fontSizeDocPx));
        var gap = new Ss(DocumentScale.pxToSs(fontSizeDocPx / HEADER_GAP_FONT_SIZE_DIVISOR));

        return MeasuredText.headed(header, gap, body);
    }

    private static String translationHeader(Song song) {
        var key = song.getMetadata().attribution().unofficialTranslation()
            ? Strings.TRANSLATION_HEADER_UNOFFICIAL
            : Strings.TRANSLATION_HEADER_OFFICIAL;

        return key.get();
    }
}
