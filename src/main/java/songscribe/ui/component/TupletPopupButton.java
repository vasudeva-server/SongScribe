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

import songscribe.Strings;
import songscribe.dom.TupletGrade;
import songscribe.ui.ToolTip;
import songscribe.ui.action.Actions;
import songscribe.ui.action.TupletAction;
import songscribe.ui.menu.TupletMenuItems;

/** The toolbar button that opens the menu of the tuplet commands. */
public final class TupletPopupButton extends BasePopupButton {

    private final List<TupletAction> tupletActions;

    public TupletPopupButton(Actions actions) {
        super(
            actions.tupletActions,
            ToolTip.of(new ToolTip.Section(
                Strings.get(Strings.TOOLTIP_TUPLET_TITLE), Strings.get(Strings.TOOLTIP_TUPLET))),
            () -> false
        );
        tupletActions = actions.tupletActions;
        actions.tupletAction(TupletGrade.TRIPLET).showFaceOn(this);
    }

    @Override
    protected void popupWillOpen() {
        TupletMenuItems.rebuild(popup(), tupletActions);
    }
}
