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
import java.awt.Rectangle;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.layout.PageModel;
import songscribe.layout.ScorePages;
import songscribe.layout.ScorePages.Content;
import songscribe.layout.ScorePages.Placement;
import songscribe.ui.ViewScale;

/**
 * Lays out the children of the {@link MainPanel} on the pages of its song, and makes those pages the
 * shown ones. The bounds of two staff lines never overlap, because a line takes the mouse events of its
 * bounds, and a staff position that another line covers cannot be pointed at.
 */
final class ScorePagesLayout implements LayoutManager2 {

    private final MainPanel mainPanel;

    ScorePagesLayout(MainPanel mainPanel) {
        this.mainPanel = mainPanel;
    }

    /**
     * The conversion from a placement to the coordinates of the main panel, which are those of the page
     * stack.
     *
     * @param contentX the left edge of the content area of every page
     */
    private record PanelSpace(PageStack pageStack, ViewScale viewScale, int contentX) {

        private static PanelSpace of(ScorePages pages, PageStack pageStack, ViewScale viewScale) {
            var horizontalMargin = PageModel.getHorizontalMargin(pages.pageSize(), pages.lineWidth());

            return new PanelSpace(pageStack, viewScale, viewScale.toViewPx(horizontalMargin).positionPx());
        }

        private int yOf(Placement<?> placement) {
            return pageStack.contentY(placement.pageIndex(), placement.top());
        }

        /** A pad then never paints in a gap, and a tall staff line never covers the next page. */
        private Rectangle cutToPage(Rectangle bounds, int pageIndex) {
            return pageStack.cutToPage(bounds, pageIndex);
        }
    }

    @Override
    public void layoutContainer(Container parent) {
        synchronized (parent.getTreeLock()) {
            var pages = mainPanel.pages();
            var pageStack = mainPanel.pageStack();
            var space = PanelSpace.of(pages, pageStack, mainPanel.viewScale());

            layOutLines(pages.lines(), space);

            mainPanel.titleComponents().forEach((kind, component) -> layOutText(
                component,
                switch (kind) {
                    case TITLE -> pages.title();
                    case SUBTITLE -> pages.subtitle();
                },
                space));
            mainPanel.textBlockComponents().forEach(
                (kind, component) -> layOutText(component, pages.textBlock(kind), space));

            mainPanel.setShownPageStack(pageStack);
        }
    }

    private void layOutLines(List<Placement<Content.StaffLine>> placements, PanelSpace space) {
        var lineComponents = mainPanel.getLineComponents();
        var viewScale = space.viewScale();

        for (var i = 0; i < placements.size(); i++) {
            var placement = placements.get(i);
            var pageIndex = placement.pageIndex();

            // Positions round to nearest so lines stay centered on their midline;
            // sizes round up so no content is clipped at the component edge.
            var y = space.yOf(placement);
            var height = viewScale.toViewPx(placement.height()).sizePx();

            // The two roundings can put the bottom of a line one pixel into the next line.
            if (i < placements.size() - 1) {
                var next = placements.get(i + 1);

                if (next.pageIndex() == pageIndex) {
                    height = Math.min(height, space.yOf(next) - y);
                }
            }

            var x = space.contentX() + viewScale.toViewPx(placement.left()).positionPx();
            var width = viewScale.toViewPx(placement.width()).sizePx();
            lineComponents.get(i).setBounds(space.cutToPage(new Rectangle(x, y, width, height), pageIndex));
        }
    }

    private static void layOutText(
        TextBlockComponent component, List<Placement<Content.Text>> placements, PanelSpace space
    ) {
        var viewScale = space.viewScale();
        var topLefts = new ArrayList<Point2D.Double>();
        Rectangle union = null;

        for (var placement : placements) {
            var topLeft = new Point2D.Double(
                space.contentX() + viewScale.toViewPx(placement.left()).value(), space.yOf(placement));
            var ink = new Rectangle2D.Double(
                topLeft.x,
                topLeft.y,
                viewScale.toViewPx(placement.width()).value(),
                viewScale.toViewPx(placement.height()).value());
            var bounds = space.cutToPage(PaddedBounds.of(topLeft, ink).boundsViewPx(), placement.pageIndex());

            topLefts.add(topLeft);
            union = unionOf(union, bounds);
        }

        // Text that the song does not have leaves no hit area.
        var componentBounds = union == null ? new Rectangle() : union;
        var parts = new ArrayList<TextBlockComponent.PlacedPart>();

        for (var i = 0; i < placements.size(); i++) {
            var topLeft = topLefts.get(i);
            parts.add(new TextBlockComponent.PlacedPart(
                placements.get(i).content().text(),
                new Point2D.Double(topLeft.x - componentBounds.x, topLeft.y - componentBounds.y)));
        }

        component.setBounds(componentBounds);
        component.setParts(parts);
    }

    private static Rectangle unionOf(@Nullable Rectangle union, Rectangle bounds) {
        return union == null ? bounds : union.union(bounds);
    }

    @Override
    public Dimension preferredLayoutSize(Container parent) {
        synchronized (parent.getTreeLock()) {
            // The whole width of the pages, not that of a line: a panel cuts what its children paint
            // outside it, and a text can be wider than the lines.
            return mainPanel.pageStack().size();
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
    public void addLayoutComponent(Component component, @Nullable Object constraints) {
        // No per-child constraints: the place of a child comes entirely from the pages.
    }

    @Override
    public void addLayoutComponent(String name, Component component) {
        // No per-child constraints: the place of a child comes entirely from the pages.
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
        // Nothing to discard: MainPanel.pages compares its inputs on each ask.
    }
}
