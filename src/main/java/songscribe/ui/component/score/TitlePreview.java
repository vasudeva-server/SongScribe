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
import java.awt.Font;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import javax.swing.JComponent;

import songscribe.dom.Ss;
import songscribe.layout.MeasuredText;
import songscribe.layout.ScorePages;
import songscribe.ui.ViewScale;
import songscribe.ui.renderer.MeasuredTextRenderer;
import songscribe.util.RenderingQuality;

/**
 * Shows unsaved title or subtitle text as the page draws it, at its natural size: no zoom
 * applies. The font set on the component itself has no effect.
 * <p>
 * The preferred size is that of the text as drawn, and zero for text with no visible text. Give the
 * preview that size, because it does not center the text in a larger one.
 */
public final class TitlePreview extends JComponent {

    /**
     * What a preview shows.
     *
     * @param font sized in document pixels
     */
    public record Content(String text, Font font, Ss wrapWidthSs) {}

    private final TitleKind kind;

    private MeasuredText measuredText;

    public TitlePreview(TitleKind kind, Content content) {
        this.kind = kind;
        measuredText = measured(kind, content);
    }

    public void setContent(Content content) {
        measuredText = measured(kind, content);
        revalidate();
        repaint();
    }

    private static MeasuredText measured(TitleKind kind, Content content) {
        return kind.block(content.text(), content.font(), content.wrapWidthSs()).text();
    }

    private PaddedBounds paddedBounds() {
        var inkViewPx = new Rectangle2D.Double(
            0,
            0,
            ViewScale.NATURAL.toViewPx(measuredText.width()).value(),
            ViewScale.NATURAL.toViewPx(measuredText.height()).value());

        return PaddedBounds.of(new Point2D.Double(), inkViewPx);
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        var g2 = (Graphics2D) g;
        RenderingQuality.apply(g2);
        MeasuredTextRenderer.render(
            new ScorePages.Content.Text(measuredText, measuredText.contentFit()),
            g2,
            paddedBounds().originInBoundsViewPx(),
            ViewScale.NATURAL);
    }

    @Override
    public Dimension getPreferredSize() {
        return measuredText.lines().isEmpty()
            ? new Dimension(0, 0)
            : paddedBounds().boundsViewPx().getSize();
    }
}
