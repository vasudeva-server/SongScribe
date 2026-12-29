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

package songscribe.ui.component.score;

import java.awt.Font;
import java.util.ArrayList;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.font.FontKey;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.component.ScoreView;

/** The lyrics below the staves and their translation, which share one left edge. */
final class LyricBlocksComponent extends TextBlockComponent {

    private static final Ss TRANSLATION_TOP_MARGIN_SS = new Ss(2.0);

    LyricBlocksComponent(ScoreView scoreView) {
        super(scoreView);
        setName(ComponentNames.LYRIC_BLOCKS);
    }

    @Override
    @Nullable TextBlockContent content() {
        var song = getSong();
        var entries = new ArrayList<TextBlockStack.Entry>();

        for (var kind : LyricsKind.values()) {
            var lyrics = kind.songText(song);

            if (!lyrics.isEmpty()) {
                entries.add(entry(kind.topMargin(), new TextLines(lyrics, viewFont(kind.fontKey()))));
            }
        }

        if (song.hasTranslation()) {
            entries.add(entry(TRANSLATION_TOP_MARGIN_SS, translation(song)));
        }

        return entries.isEmpty() ? null : new TextBlockStack(entries);
    }

    @Override
    int marginTopViewPx() {
        return 0;
    }

    private TextBlockStack.Entry entry(Ss topMargin, TextBlockContent content) {
        return new TextBlockStack.Entry(toViewPx(topMargin).positionPx(), content);
    }

    private HeadedTextLines translation(Song song) {
        var lyricsFont = viewFont(FontKey.LYRICS);
        var headerFont = lyricsFont.deriveFont(Font.BOLD, lyricsFont.getSize2D());

        return new HeadedTextLines(
            new TextLines(translationHeader(song), headerFont),
            new TextLines(song.getTranslatedLyrics(), lyricsFont));
    }

    private static String translationHeader(Song song) {
        var key = song.getMetadata().attribution().unofficialTranslation()
            ? Strings.TRANSLATION_HEADER_UNOFFICIAL
            : Strings.TRANSLATION_HEADER_OFFICIAL;

        return key.get();
    }
}
