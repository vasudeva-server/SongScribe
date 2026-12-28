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

import java.util.ArrayList;
import java.util.List;

import songscribe.Strings;
import songscribe.ui.ToolTip;
import songscribe.ui.action.Actions;
import songscribe.ui.action.SelectableUIAction;
import songscribe.util.GraphicUtils;

/**
 * The toolbar button that drops out a panel of the barline actions.
 */
public class BarlinePopupButton extends PopupToolbarButton {

    private static final String ICON = "barlines.svg";
    private static final int ICON_SIZE_VIEW_PX = 30;

    public BarlinePopupButton(Actions actions) {
        super(
            ToolTip.of(new ToolTip.Section(
                Strings.get(Strings.TOOLTIP_BARLINES_TITLE), Strings.get(Strings.TOOLTIP_BARLINES))),
            barlinesThenFinal(actions)
        );
        setIcon(GraphicUtils.getScaledThemedSVGIcon(ICON, ICON_SIZE_VIEW_PX));
    }

    private static List<SelectableUIAction> barlinesThenFinal(Actions actions) {
        var barlines = new ArrayList<SelectableUIAction>(actions.barlineActions);
        barlines.add(actions.finalDoubleBarlineAction);

        return barlines;
    }
}
