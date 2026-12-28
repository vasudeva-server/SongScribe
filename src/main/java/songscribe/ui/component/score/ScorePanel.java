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

import java.awt.Component;
import java.awt.Dimension;
import java.awt.GridBagLayout;
import java.awt.Rectangle;
import javax.swing.BorderFactory;
import javax.swing.JPanel;
import javax.swing.Scrollable;
import javax.swing.SwingConstants;

import songscribe.ui.FlatLafKey;

/** The surround of the page in the score's scroll pane. */
public class ScorePanel extends JPanel implements Scrollable {

    private static final int UNIT_INCREMENT_VIEW_PX = 30;

    private static final int VERTICAL_BLOCK_DECREMENT_VIEW_PX = 10;

    private static final int HORIZONTAL_BLOCK_DECREMENT_VIEW_PX = 20;

    private final Component content;

    private int minHorizontalPaddingViewPx;

    private int minVerticalPaddingViewPx;

    public ScorePanel(Component content) {
        this.content = content;
        setLayout(new GridBagLayout());
        setBorder(BorderFactory.createEmptyBorder());
        add(content);
    }

    @Override
    public void updateUI() {
        // The JPanel constructor calls this method before the fields of this class are set,
        // so read none of them here.
        super.updateUI();

        setBackground(FlatLafKey.SCORE_PANEL_BACKGROUND.get());
        minHorizontalPaddingViewPx = FlatLafKey.SCORE_PANEL_MIN_HORIZONTAL_PADDING.get();
        minVerticalPaddingViewPx = FlatLafKey.SCORE_PANEL_MIN_VERTICAL_PADDING.get();
    }

    @Override
    public Dimension getPreferredSize() {
        // Not stretched to the viewport height, unlike the width, which
        // getScrollableTracksViewportWidth stretches: the layout centers the content, and a page
        // shorter than the viewport stays at its top.
        var heightViewPx = content.getPreferredSize().height + 2 * minVerticalPaddingViewPx;
        return new Dimension(paddedContentWidthViewPx(), heightViewPx);
    }

    private int paddedContentWidthViewPx() {
        return content.getPreferredSize().width + 2 * minHorizontalPaddingViewPx;
    }

    @Override
    public Dimension getPreferredScrollableViewportSize() {
        // Not getPreferredSize(): the main window takes its width from this size, and the padding
        // would widen it.
        return content.getPreferredSize();
    }

    @Override
    public int getScrollableUnitIncrement(
        Rectangle visibleRect,
        int orientation,
        int direction
    ) {
        return UNIT_INCREMENT_VIEW_PX;
    }

    @Override
    public int getScrollableBlockIncrement(
        Rectangle visibleRect,
        int orientation,
        int direction
    ) {
        return (orientation == SwingConstants.VERTICAL)
            ? (visibleRect.height - VERTICAL_BLOCK_DECREMENT_VIEW_PX)
            : (visibleRect.width - HORIZONTAL_BLOCK_DECREMENT_VIEW_PX);
    }

    @Override
    public boolean getScrollableTracksViewportWidth() {
        return getParent().getWidth() >= paddedContentWidthViewPx();
    }

    @Override
    public boolean getScrollableTracksViewportHeight() {
        return false;
    }
}
