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
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import javax.swing.JComponent;
import javax.swing.JToolTip;
import javax.swing.SwingUtilities;

/**
 * Where the tooltip of a lint mark goes. A mark's tooltip shows at the same place whether the
 * hover tooltip or the callout shows it.
 * <p>
 * The rule, in this order:
 * <ol>
 *   <li>The tooltip goes below the item, its top on the item's bottom edge, when it fits on the
 *       usable screen there. Otherwise it goes above the item, its bottom on the item's top
 *       edge. Either way, its left side is on the item's left edge.</li>
 *   <li>The tooltip is pushed onto the usable screen: the screen less what the system keeps at
 *       its edges, such as the menu bar and the Dock. This is the area the tooltip manager keeps
 *       a tooltip inside, so the manager never moves a tooltip placed here.</li>
 * </ol>
 */
final class LintToolTipPlacement {

    private LintToolTipPlacement() {
    }

    record Placed(JToolTip toolTip, Point locationOnScreenViewPx) {

        Point locationInViewPx(Component component) {
            var locationViewPx = new Point(locationOnScreenViewPx);
            SwingUtilities.convertPointFromScreen(locationViewPx, component);
            return locationViewPx;
        }
    }

    /**
     * What {@link #arrange} places, all in screen coordinates.
     *
     * @param itemOnScreenViewPx the item the mark is drawn on
     * @param toolTipSizeViewPx  the tooltip's size
     * @param usableScreenViewPx the usable screen, which must be non-empty
     */
    record Request(Rectangle itemOnScreenViewPx, Dimension toolTipSizeViewPx, Rectangle usableScreenViewPx) { }

    static Placed place(Rectangle itemBoundsViewPx, JComponent component, String text) {
        var itemOriginViewPx = itemBoundsViewPx.getLocation();
        SwingUtilities.convertPointToScreen(itemOriginViewPx, component);
        var itemOnScreenViewPx = new Rectangle(itemOriginViewPx, itemBoundsViewPx.getSize());

        var toolTip = component.createToolTip();
        toolTip.setTipText(text);

        var locationOnScreenViewPx = arrange(new Request(
            itemOnScreenViewPx, toolTip.getPreferredSize(), usableScreenViewPx(component)));

        return new Placed(toolTip, locationOnScreenViewPx);
    }

    /**
     * Places a tooltip at an item by the rule in the class comment.
     *
     * @param request the item, the tooltip's size and the usable screen
     * @return the tooltip's top-left corner, in screen coordinates
     * @invariant the tooltip goes below the item exactly when its bottom, placed there, is at or
     *            above the usable screen's bottom; a tooltip that fits exactly goes below
     * @invariant below the item, the tooltip's top is the item's bottom; above it, the tooltip's
     *            bottom is the item's top; in both, the tooltip's left side is the item's left
     *            side; all before the push onto the usable screen
     * @invariant a tooltip no wider than the usable screen lies within it horizontally, and one
     *            no taller lies within it vertically; on an axis where the tooltip is larger than
     *            the usable screen, its top or left side is the usable screen's
     * @invariant on an axis where the unpushed tooltip already lies within the usable screen, it
     *            is not moved
     */
    static Point arrange(Request request) {
        var itemViewPx = request.itemOnScreenViewPx();
        var sizeViewPx = request.toolTipSizeViewPx();
        var usableViewPx = request.usableScreenViewPx();
        var itemBottomYViewPx = itemViewPx.y + itemViewPx.height;
        var usableBottomYViewPx = usableViewPx.y + usableViewPx.height;
        var fitsBelow = itemBottomYViewPx + sizeViewPx.height <= usableBottomYViewPx;
        var unpushedYViewPx = fitsBelow ? itemBottomYViewPx : itemViewPx.y - sizeViewPx.height;

        var xViewPx = pushOnto(
            itemViewPx.x, usableViewPx.x, usableViewPx.x + usableViewPx.width - sizeViewPx.width);
        var yViewPx = pushOnto(unpushedYViewPx, usableViewPx.y, usableBottomYViewPx - sizeViewPx.height);

        return new Point(xViewPx, yViewPx);
    }

    /** The result is {@code minViewPx} when the range is empty because the tooltip is larger than the screen. */
    private static int pushOnto(int positionViewPx, int minViewPx, int maxViewPx) {
        return Math.max(minViewPx, Math.min(positionViewPx, maxViewPx));
    }

    private static Rectangle usableScreenViewPx(Component component) {
        var configuration = component.getGraphicsConfiguration();
        var screenViewPx = configuration.getBounds();
        var screenInsetsViewPx = Toolkit.getDefaultToolkit().getScreenInsets(configuration);

        return new Rectangle(
            screenViewPx.x + screenInsetsViewPx.left,
            screenViewPx.y + screenInsetsViewPx.top,
            screenViewPx.width - screenInsetsViewPx.left - screenInsetsViewPx.right,
            screenViewPx.height - screenInsetsViewPx.top - screenInsetsViewPx.bottom);
    }
}
