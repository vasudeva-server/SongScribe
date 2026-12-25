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
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Ss;
import songscribe.layout.LayoutResult;

/**
 * Lays out the {@link LinePanel} children of a {@link StaffPanel} so that the distance
 * between adjacent staff midlines is uniform down the whole song, while each line is
 * sized to its own content. The distance is the worst adjacent pair, so adjacent lines'
 * <em>content</em> is always at least the inter-line gap apart, and content above the first
 * line's staff translates the whole block without widening the spacing.
 * <p>
 * Component <em>bounds</em> are the line's paint extents
 * ({@link LayoutResult#paintAboveMidlineSs} / {@link LayoutResult#paintBelowMidlineSs}). The
 * bounds of two lines never overlap, because a line takes the mouse events of its bounds, and a
 * staff position that another line covers cannot be pointed at.
 */
public class StaffLinesLayout implements LayoutManager2 {

    private static final double INTER_LINE_GAP_SS = 3.0;

    private final StaffPanel staffPanel;

    public StaffLinesLayout(StaffPanel staffPanel) {
        this.staffPanel = staffPanel;
    }

    private record Geometry(List<LayoutResult> lineLayouts, double spacingSs) {

        int count() {
            return lineLayouts.size();
        }

        double midlineYSs(int index) {
            // Anchored on the painted extent so the first line's headroom cannot fall above
            // y = 0, where the panel edge would clip it.
            return lineLayouts.getFirst().paintAboveMidlineSs() + index * spacingSs;
        }

        Ss topYSs(int index) {
            return new Ss(midlineYSs(index) - lineLayouts.get(index).paintAboveMidlineSs());
        }

        Ss heightSs(int index) {
            return lineLayouts.get(index).paintLineHeightSs();
        }

        Ss totalHeightSs() {
            var last = count() - 1;
            return new Ss(midlineYSs(last) + lineLayouts.get(last).paintBelowMidlineSs());
        }
    }

    /**
     * @return null when there is no line to lay out
     */
    private @Nullable Geometry computeGeometry() {
        var results = staffPanel.layOutLines();
        var count = results.size();

        if (count == 0) {
            return null;
        }

        // With a single child there are no pairs, so the spacing stays 0 and it sits at y = 0.
        var spacingSs = 0.0;

        for (var i = 0; i < count - 1; i++) {
            var contentPairSs =
                results.get(i).belowMidlineSs() + INTER_LINE_GAP_SS + results.get(i + 1).aboveMidlineSs();
            var boundsPairSs =
                results.get(i).paintBelowMidlineSs() + results.get(i + 1).paintAboveMidlineSs();
            spacingSs = Math.max(spacingSs, Math.max(contentPairSs, boundsPairSs));
        }

        return new Geometry(results, spacingSs);
    }

    @Override
    public void layoutContainer(Container parent) {
        synchronized (parent.getTreeLock()) {
            var geometry = computeGeometry();

            if (geometry == null) {
                return;
            }

            var viewScale = staffPanel.viewScale();
            var insetsViewPx = parent.getInsets();
            var widthViewPx = parent.getWidth() - insetsViewPx.left - insetsViewPx.right;
            var linePanels = staffPanel.getLinePanels();

            for (var i = 0; i < geometry.count(); i++) {
                // Positions round to nearest so lines stay centered on their midline;
                // sizes round up so no content is clipped at the component edge.
                var yViewPx = viewScale.toViewPx(geometry.topYSs(i)).positionPx();
                var heightViewPx = viewScale.toViewPx(geometry.heightSs(i)).sizePx();

                // The two roundings can put the bottom of a line one pixel into the next line.
                if (i < geometry.count() - 1) {
                    var nextYViewPx = viewScale.toViewPx(geometry.topYSs(i + 1)).positionPx();
                    heightViewPx = Math.min(heightViewPx, nextYViewPx - yViewPx);
                }

                linePanels.get(i).setBounds(
                    insetsViewPx.left, insetsViewPx.top + yViewPx, widthViewPx, heightViewPx);
            }
        }
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        synchronized (parent.getTreeLock()) {
            var geometry = computeGeometry();

            if (geometry == null) {
                return new Dimension(0, 0);
            }

            var widthViewPx = 0;

            for (var linePanel : staffPanel.getLinePanels()) {
                widthViewPx = Math.max(widthViewPx, linePanel.getPreferredSize().width);
            }

            var insetsViewPx = parent.getInsets();
            var heightViewPx = staffPanel.viewScale().toViewPx(geometry.totalHeightSs()).sizePx();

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
