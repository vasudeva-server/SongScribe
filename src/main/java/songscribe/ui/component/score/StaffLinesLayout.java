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

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.LayoutManager2;

import songscribe.layout.StaffSpacing;

/**
 * Lays out the {@link LineComponent} children of a {@link StaffPanel} as {@link StaffSpacing}
 * places them. A component's bounds are its line's paint extents, and the bounds of two lines never
 * overlap, because a line takes the mouse events of its bounds, and a staff position that another
 * line covers cannot be pointed at.
 */
public class StaffLinesLayout implements LayoutManager2 {

    private final StaffPanel staffPanel;

    public StaffLinesLayout(StaffPanel staffPanel) {
        this.staffPanel = staffPanel;
    }

    private StaffSpacing computeSpacing() {
        return StaffSpacing.of(staffPanel.layOutLines());
    }

    @Override
    public void layoutContainer(Container parent) {
        synchronized (parent.getTreeLock()) {
            var spacing = computeSpacing();
            var viewScale = staffPanel.viewScale();
            var insetsViewPx = parent.getInsets();
            var widthViewPx = parent.getWidth() - insetsViewPx.left - insetsViewPx.right;
            var lineComponents = staffPanel.getLineComponents();
            var lineCount = lineComponents.size();

            for (var i = 0; i < lineCount; i++) {
                // Positions round to nearest so lines stay centered on their midline;
                // sizes round up so no content is clipped at the component edge.
                var yViewPx = viewScale.toViewPx(spacing.lineTop(i)).positionPx();
                var heightViewPx = viewScale.toViewPx(spacing.lineHeight(i)).sizePx();

                // The two roundings can put the bottom of a line one pixel into the next line.
                if (i < lineCount - 1) {
                    var nextYViewPx = viewScale.toViewPx(spacing.lineTop(i + 1)).positionPx();
                    heightViewPx = Math.min(heightViewPx, nextYViewPx - yViewPx);
                }

                lineComponents.get(i).setBounds(
                    insetsViewPx.left, insetsViewPx.top + yViewPx, widthViewPx, heightViewPx);
            }
        }
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        synchronized (parent.getTreeLock()) {
            var spacing = computeSpacing();

            var widthViewPx = 0;

            for (var lineComponent : staffPanel.getLineComponents()) {
                widthViewPx = Math.max(widthViewPx, lineComponent.getPreferredSize().width);
            }

            var insetsViewPx = parent.getInsets();
            var heightViewPx = staffPanel.viewScale().toViewPx(spacing.totalHeight()).sizePx();

            return new Dimension(
                widthViewPx + insetsViewPx.left + insetsViewPx.right,
                heightViewPx + insetsViewPx.top + insetsViewPx.bottom
            );
        }
    }

    @Override
    public Dimension minimumLayoutSize(Container parent) {
        return preferredLayoutSize(parent);
    }

    @Override
    public Dimension maximumLayoutSize(Container parent) {
        return preferredLayoutSize(parent);
    }

    @Override
    public void addLayoutComponent(Component component, Object constraints) {
        // No per-child constraints: a child's geometry comes entirely from its LayoutResult.
    }

    @Override
    public void addLayoutComponent(String name, Component component) {
        // No per-child constraints: a child's geometry comes entirely from its LayoutResult.
    }

    @Override
    public void removeLayoutComponent(Component component) {
        // Nothing to forget: no per-child state is kept.
    }

    @Override
    public float getLayoutAlignmentX(Container parent) {
        return 0.0f;
    }

    @Override
    public float getLayoutAlignmentY(Container parent) {
        return 0.0f;
    }

    @Override
    public void invalidateLayout(Container parent) {
        // Nothing to discard: every measurement is recomputed from the line layouts on
        // each pass, so there is no cached state that could go stale.
    }
}
