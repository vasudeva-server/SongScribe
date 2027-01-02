/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.ui.component.score;

import java.awt.Dimension;
import java.awt.Graphics;
import java.awt.Graphics2D;
import javax.swing.JComponent;

import songscribe.dom.Ss;
import songscribe.layout.PageFooter;
import songscribe.ui.ViewScale;
import songscribe.ui.renderer.PageFooterRenderer;
import songscribe.util.RenderingQuality;

/**
 * Shows the footer row of a page as the page draws it, at its natural size: no zoom applies. The font set
 * on the component itself has no effect.
 * <p>
 * Give the preview its preferred size, because it does not center the row in a larger one.
 */
public final class FooterPreview extends JComponent {

    /** The index of page 12, whose number shows two different digits. */
    private static final int PAGE_INDEX = 11;

    public record Content(PageFooter footer, Ss lineWidth) {

        private Shown shown() {
            return new Shown(
                new PageFooterRenderer.Footer(
                    footer.placeAcross(lineWidth, PAGE_INDEX), PageFooterRenderer.CopyrightLine.SHOWN),
                new PreviewBlock(lineWidth, footer.inkHeight()));
        }
    }

    /** @param strip the size of the strip that {@code footer} is placed in */
    private record Shown(PageFooterRenderer.Footer footer, PreviewBlock strip) {}

    private Shown shown;

    public FooterPreview(Content content) {
        shown = content.shown();
    }

    public void setContent(Content content) {
        shown = content.shown();
        revalidate();
        repaint();
    }

    @Override
    protected void paintComponent(Graphics g) {
        super.paintComponent(g);

        var g2 = (Graphics2D) g;
        RenderingQuality.apply(g2);

        var strip = shown.strip();
        PageFooterRenderer.render(
            shown.footer(),
            strip.boundsAt(strip.paddedBounds().originInBoundsViewPx()),
            g2,
            ViewScale.NATURAL);
    }

    @Override
    public Dimension getPreferredSize() {
        return shown.strip().paddedBounds().boundsViewPx().getSize();
    }
}
