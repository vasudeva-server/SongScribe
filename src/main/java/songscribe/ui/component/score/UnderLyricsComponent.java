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

import songscribe.ui.component.ScoreView;

/**
 * Component that renders the main under-lyrics section.
 */
public class UnderLyricsComponent extends LyricsComponent {

    public UnderLyricsComponent(ScoreView scoreView, DoubleSupplier blockLeftViewPx) {
        super(scoreView, blockLeftViewPx);
    }

    @Override
    protected String getLyrics() {
        return getSong().getUnderLyrics();
    }

    @Override
    protected Font getLyricsFont() {
        return getFont();
    }

    @Override
    protected int marginTopViewPx() {
        return 0;
    }
}
