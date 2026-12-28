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
import javax.swing.JComponent;
import javax.swing.JToolTip;
import javax.swing.SwingUtilities;

import songscribe.ui.UsableArea;

/**
 * Where the tooltip of a lint mark goes. A mark's tooltip shows at the same place whether the
 * hover tooltip or the callout shows it.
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
     * The input of one tooltip placement, all in screen coordinates.
     *
     * @param usableScreen the usable area of the item's screen
     */
    record Request(Rectangle itemOnScreenViewPx, Dimension toolTipSizeViewPx, UsableArea usableScreen) {

        /**
         * The tooltip is moved onto the usable screen by {@link UsableArea#clamp}, the area the
         * tooltip manager keeps a tooltip inside, so the manager never moves a tooltip placed here.
         *
         * @return the tooltip's top-left corner, in screen coordinates
         * @invariant the tooltip goes below the item exactly when its bottom, placed there, is at or
         *            above the usable screen's bottom; a tooltip that fits exactly goes below
         * @invariant below the item, the tooltip's top is the item's bottom; above it, the tooltip's
         *            bottom is the item's top; in both, the tooltip's left side is the item's left
         *            side; all before the move onto the usable screen
         * @invariant the result is the location of the tooltip's rectangle, placed below or above
         *            the item, after {@link UsableArea#clamp}
         */
        Point arrange() {
            var usableViewPx = usableScreen.area();
            var itemBottomYViewPx = itemOnScreenViewPx.y + itemOnScreenViewPx.height;
            var fitsBelow = itemBottomYViewPx + toolTipSizeViewPx.height <= usableViewPx.y + usableViewPx.height;
            var yViewPx = fitsBelow ? itemBottomYViewPx : itemOnScreenViewPx.y - toolTipSizeViewPx.height;
            var toolTipViewPx = new Rectangle(new Point(itemOnScreenViewPx.x, yViewPx), toolTipSizeViewPx);

            return usableScreen.clamp(toolTipViewPx).getLocation();
        }
    }

    /**
     * @param itemBoundsViewPx in {@code component}'s coordinates
     * @param component        a component in a window
     */
    static Placed place(Rectangle itemBoundsViewPx, JComponent component, String text) {
        var itemOriginViewPx = itemBoundsViewPx.getLocation();
        SwingUtilities.convertPointToScreen(itemOriginViewPx, component);
        var itemOnScreenViewPx = new Rectangle(itemOriginViewPx, itemBoundsViewPx.getSize());

        var toolTip = component.createToolTip();
        toolTip.setTipText(text);

        var request = new Request(
            itemOnScreenViewPx,
            toolTip.getPreferredSize(),
            UsableArea.of(component.getGraphicsConfiguration()));

        return new Placed(toolTip, request.arrange());
    }
}
