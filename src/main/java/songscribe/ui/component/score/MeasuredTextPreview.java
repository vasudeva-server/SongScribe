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

import songscribe.layout.MeasuredText;
import songscribe.layout.ScorePages;
import songscribe.ui.ViewScale;
import songscribe.ui.renderer.MeasuredTextRenderer;
import songscribe.util.RenderingQuality;

/**
 * Shows text as the page draws it, at its natural size: no zoom applies. The font set on the component
 * itself has no effect.
 * <p>
 * The preferred size is that of the text as drawn, and zero for text with no visible text. Give the
 * preview that size, because it does not center the text in a larger one.
 */
public class MeasuredTextPreview extends JComponent {

    private MeasuredText measuredText;

    public MeasuredTextPreview(MeasuredText measuredText) {
        this.measuredText = measuredText;
    }

    public final void setText(MeasuredText text) {
        measuredText = text;
        revalidate();
        repaint();
    }

    private PaddedBounds paddedBounds() {
        return new PreviewBlock(measuredText.width(), measuredText.height()).paddedBounds();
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
