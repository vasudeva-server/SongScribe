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

import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.List;

import songscribe.layout.ScorePages.Content;
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.MeasuredTextRenderer;

/**
 * A text above or below the staves. One component draws all the parts of a text that breaks across
 * pages. With no text, it has no hit area.
 */
class TextBlockComponent extends ScoreComponent {

    /** @param topLeftViewPx in the coordinates of the component */
    record PlacedPart(Content.Text text, Point2D.Double topLeftViewPx) {}

    private List<PlacedPart> parts = List.of();

    /** @param name one of the names that {@link songscribe.ui.component.ComponentNames} gives */
    TextBlockComponent(ScoreView scoreView, String name) {
        super(scoreView);
        setName(name);
    }

    final void setParts(List<PlacedPart> newParts) {
        if (!parts.equals(newParts)) {
            parts = List.copyOf(newParts);
            repaint();
        }
    }

    @Override
    protected final void render(Graphics2D g2) {
        for (var part : parts) {
            MeasuredTextRenderer.render(part.text(), g2, part.topLeftViewPx(), getViewScale());
        }
    }
}
