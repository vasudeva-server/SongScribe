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

import javax.swing.BoxLayout;
import javax.swing.JPanel;

import songscribe.font.DocumentFonts;
import songscribe.font.FontKey;
import songscribe.message.mutation.LyricsField;
import songscribe.ui.component.ScoreView;

/** The lyric text blocks below the staves, which share one left edge. */
final class TextPanel extends JPanel {

    private final LyricsComponent underLyricsComponent;

    private final LyricsComponent banglaLyricsComponent;

    private final TranslationComponent translationComponent;

    TextPanel(ScoreView scoreView) {
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        underLyricsComponent = new LyricsComponent(scoreView, LyricsKind.UNDER, this::calculateUnionWidthViewPx);
        underLyricsComponent.setAlignmentX(LEFT_ALIGNMENT);

        banglaLyricsComponent = new LyricsComponent(scoreView, LyricsKind.BANGLA, this::calculateUnionWidthViewPx);
        banglaLyricsComponent.setAlignmentX(LEFT_ALIGNMENT);

        translationComponent = new TranslationComponent(scoreView, this::calculateUnionWidthViewPx);
        translationComponent.setAlignmentX(LEFT_ALIGNMENT);

        add(underLyricsComponent);
        add(banglaLyricsComponent);
        add(translationComponent);
    }

    /** Call after the score view installs a new song. */
    void songDidChange() {
        underLyricsComponent.invalidate();
        banglaLyricsComponent.invalidate();
        translationComponent.invalidate();
    }

    void applySongFonts(DocumentFonts fonts) {
        var lyricsFont = fonts.getFont(FontKey.LYRICS);

        underLyricsComponent.setFont(lyricsFont);
        banglaLyricsComponent.setFont(fonts.getFont(FontKey.BANGLA));
        translationComponent.setFont(lyricsFont);
    }

    void lyricsDidChange(LyricsField field) {
        var component = switch (field) {
            case UNDER -> underLyricsComponent;
            case BANGLA -> banglaLyricsComponent;
            case TRANSLATED -> translationComponent;
        };

        component.contentDidChange();
    }

    private double calculateUnionWidthViewPx() {
        double maxWidthViewPx = 0;

        maxWidthViewPx = Math.max(maxWidthViewPx, underLyricsComponent.getTextWidthViewPx());
        maxWidthViewPx = Math.max(maxWidthViewPx, banglaLyricsComponent.getTextWidthViewPx());
        maxWidthViewPx = Math.max(maxWidthViewPx, translationComponent.getTextWidthViewPx());

        return maxWidthViewPx;
    }
}
