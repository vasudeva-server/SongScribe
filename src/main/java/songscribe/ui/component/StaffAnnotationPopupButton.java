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

package songscribe.ui.component;

import java.util.List;
import javax.swing.JMenuItem;

import songscribe.Strings;
import songscribe.ui.ToolTip;
import songscribe.ui.action.UIAction;
import songscribe.util.GraphicUtils;

/** The toolbar button that opens the menu of the staff annotations. */
public final class StaffAnnotationPopupButton extends BasePopupButton {

    private static final int ICON_SIZE_VIEW_PX = 20;

    public StaffAnnotationPopupButton(List<UIAction> staffAnnotationActions) {
        super(
            staffAnnotationActions,
            ToolTip.of(new ToolTip.Section(
                Strings.get(Strings.TOOLTIP_STAFF_ANNOTATIONS_TITLE), Strings.get(Strings.TOOLTIP_STAFF_ANNOTATIONS))),
            () -> false
        );

        for (var action : staffAnnotationActions) {
            popup().add(new JMenuItem(action));
        }

        setIcon(GraphicUtils.getScaledThemedSVGIcon("plus.svg", ICON_SIZE_VIEW_PX));
    }
}
