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
import java.awt.Graphics2D;
import java.awt.geom.Point2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ViewPx;
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.ScoreColors;
import songscribe.util.GraphicsState;

/**
 * A text block below the staves. With no content it has no size and draws nothing. With content it
 * is as wide as the line width and as high as its top margin plus the content.
 */
abstract class TextBlockComponent extends ScoreComponent {

    TextBlockComponent(ScoreView scoreView) {
        super(scoreView);
    }

    /** @return {@code null} when the song has no text for this block */
    abstract @Nullable TextBlockContent content();

    abstract int marginTopViewPx();

    /** @return the width that the block centers in the line, which positions its left edge */
    abstract double centeredWidthViewPx(double contentWidthViewPx);

    final double getTextWidthViewPx() {
        var content = content();

        return content == null ? 0 : content.widthViewPx();
    }

    @Override
    protected final void render(Graphics2D g2) {
        var content = content();

        if (content == null) {
            return;
        }

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.ELEMENT_COLOR);

            // The content width is measured with zoom-scaled fonts, so center against the
            // view-scaled (zoomed) line width.
            // A centering bound, not a size: rounding it to a whole pixel would throw away
            // half a pixel of centering, and drawString takes a float anyway.
            var lineWidthViewPx = toViewPx(getSong().getLineWidthSs()).value();
            var leftViewPx = (float) ((lineWidthViewPx - centeredWidthViewPx(content.widthViewPx())) / 2);
            content.draw(new Point2D.Float(leftViewPx, marginTopViewPx()), g2);
        }
    }

    @Override
    public final Dimension getPreferredSize() {
        var content = content();

        if (content == null) {
            return new Dimension(0, 0);
        }

        return new Dimension(
            toViewPx(getSong().getLineWidthSs()).sizePx(),
            new ViewPx(marginTopViewPx() + content.heightViewPx()).sizePx());
    }
}
