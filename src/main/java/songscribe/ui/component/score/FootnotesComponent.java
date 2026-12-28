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

import org.jspecify.annotations.Nullable;

import songscribe.dom.Ss;
import songscribe.font.FontKey;
import songscribe.ui.component.ScoreView;

/** The song's footnotes, at the foot of the score. */
final class FootnotesComponent extends TextBlockComponent {

    private static final Ss FOOTNOTES_MIN_MARGIN_TOP_SS = new Ss(5.0);
    private static final double MAX_CENTERED_WIDTH_FRACTION = 2.0 / 3.0;

    FootnotesComponent(ScoreView scoreView) {
        super(scoreView);
    }

    @Override
    @Nullable TextBlockContent content() {
        var footnotes = getSong().getFootnotes();

        return footnotes.isEmpty() ? null : new TextLines(footnotes, viewFont(FontKey.FOOTNOTE));
    }

    @Override
    int marginTopViewPx() {
        return toViewPx(FOOTNOTES_MIN_MARGIN_TOP_SS).positionPx();
    }

    @Override
    double centeredWidthViewPx(double contentWidthViewPx) {
        var maxWidthViewPx = toViewPx(getSong().getLineWidthSs()).value() * MAX_CENTERED_WIDTH_FRACTION;

        return Math.min(contentWidthViewPx, maxWidthViewPx);
    }
}
