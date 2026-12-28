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

import java.util.function.DoubleSupplier;

import org.jspecify.annotations.Nullable;

import songscribe.ui.component.ScoreView;

/** One of the song's lyric text blocks below the staves. */
public final class LyricsComponent extends TextBlockComponent {

    private final LyricsKind kind;

    private final DoubleSupplier sharedWidthViewPx;

    LyricsComponent(ScoreView scoreView, LyricsKind kind, DoubleSupplier sharedWidthViewPx) {
        super(scoreView);
        this.kind = kind;
        this.sharedWidthViewPx = sharedWidthViewPx;
    }

    @Override
    @Nullable TextBlockContent content() {
        var lyrics = kind.songText(getSong());

        return lyrics.isEmpty() ? null : new TextLines(lyrics, toViewFont(getFont()));
    }

    @Override
    int marginTopViewPx() {
        return toViewPx(kind.topMargin()).positionPx();
    }

    @Override
    double centeredWidthViewPx(double contentWidthViewPx) {
        return sharedWidthViewPx.getAsDouble();
    }
}
