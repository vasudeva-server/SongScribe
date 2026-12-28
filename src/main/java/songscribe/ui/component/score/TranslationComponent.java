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
import java.util.function.DoubleSupplier;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.ui.component.ScoreView;

/**
 * Component that renders translated lyrics with header.
 */
public class TranslationComponent extends TextBlockComponent {

    private static final Ss TRANSLATION_TOP_MARGIN_SS = new Ss(2.0);

    private final DoubleSupplier sharedWidthViewPx;

    public TranslationComponent(ScoreView scoreView, DoubleSupplier sharedWidthViewPx) {
        super(scoreView);
        this.sharedWidthViewPx = sharedWidthViewPx;
    }

    @Override
    @Nullable TextBlockContent content() {
        var song = getSong();

        if (!song.hasTranslation()) {
            return null;
        }

        var lyricsFont = toViewFont(getFont());
        var headerFont = lyricsFont.deriveFont(Font.BOLD, lyricsFont.getSize2D());

        return new HeadedTextLines(
            new TextLines(headerText(song), headerFont),
            new TextLines(song.getTranslatedLyrics(), lyricsFont));
    }

    @Override
    int marginTopViewPx() {
        return toViewPx(TRANSLATION_TOP_MARGIN_SS).positionPx();
    }

    @Override
    double centeredWidthViewPx(double contentWidthViewPx) {
        return sharedWidthViewPx.getAsDouble();
    }

    private static String headerText(Song song) {
        return Strings.get(song.getMetadata().attribution().unofficialTranslation()
            ? Strings.TRANSLATION_HEADER_UNOFFICIAL
            : Strings.TRANSLATION_HEADER_OFFICIAL);
    }
}
