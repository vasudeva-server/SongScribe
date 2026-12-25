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

import java.awt.Dimension;
import javax.swing.BoxLayout;
import javax.swing.JPanel;

import songscribe.ui.component.ScoreView;

/**
 * Container panel for under-lyrics text sections.
 */
public class TextPanel extends JPanel {

    private final UnderLyricsComponent underLyricsComponent;

    private final BanglaLyricsComponent banglaLyricsComponent;

    private final TranslationComponent translationComponent;

    private final ScoreView scoreView;

    public TextPanel(ScoreView scoreView) {
        this.scoreView = scoreView;
        setLayout(new BoxLayout(this, BoxLayout.Y_AXIS));
        setOpaque(false);

        underLyricsComponent = new UnderLyricsComponent(scoreView, this::blockLeftViewPx);
        underLyricsComponent.setAlignmentX(LEFT_ALIGNMENT);

        banglaLyricsComponent = new BanglaLyricsComponent(scoreView, this::blockLeftViewPx);
        banglaLyricsComponent.setAlignmentX(LEFT_ALIGNMENT);

        translationComponent = new TranslationComponent(scoreView, this::blockLeftViewPx);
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

    public UnderLyricsComponent getUnderLyricsComponent() {
        return underLyricsComponent;
    }

    public BanglaLyricsComponent getBanglaLyricsComponent() {
        return banglaLyricsComponent;
    }

    public TranslationComponent getTranslationComponent() {
        return translationComponent;
    }

    private double blockLeftViewPx() {
        // The union width is measured with zoom-scaled fonts, so center against
        // the view-scaled (zoomed) line width.
        // A centering bound, not a size: rounding it to a whole pixel would throw away
        // half a pixel of centering, and drawString takes a float anyway.
        var lineWidthViewPx = scoreView.getViewScale().toViewPx(scoreView.getSong().getLineWidthSs()).value();
        return (lineWidthViewPx - calculateUnionWidthViewPx()) / 2;
    }

    private double calculateUnionWidthViewPx() {
        double maxWidthViewPx = 0;

        maxWidthViewPx = Math.max(maxWidthViewPx, underLyricsComponent.getTextWidthViewPx());
        maxWidthViewPx = Math.max(maxWidthViewPx, banglaLyricsComponent.getTextWidthViewPx());
        maxWidthViewPx = Math.max(maxWidthViewPx, translationComponent.getTextWidthViewPx());

        return maxWidthViewPx;
    }

    @Override
    public Dimension getPreferredSize() {
        var underLyricsSizeViewPx = underLyricsComponent.getPreferredSize();
        var banglaLyricsSizeViewPx = banglaLyricsComponent.getPreferredSize();
        var translationSizeViewPx = translationComponent.getPreferredSize();

        var widthViewPx = Math.max(
            underLyricsSizeViewPx.width,
            Math.max(banglaLyricsSizeViewPx.width, translationSizeViewPx.width)
        );
        var heightViewPx = underLyricsSizeViewPx.height + banglaLyricsSizeViewPx.height + translationSizeViewPx.height;

        return new Dimension(widthViewPx, heightViewPx);
    }

    @Override
    public Dimension getMaximumSize() {
        return getPreferredSize();
    }
}
