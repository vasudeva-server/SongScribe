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

package songscribe.ui.action;

import java.awt.event.ActionEvent;

import songscribe.Strings;
import songscribe.dom.OpName;
import songscribe.ui.component.MainFrame;

/**
 * Makes a first/second ending from the selection. It judges the selection again when
 * it runs, so it acts on the selection as it is then.
 */
public final class FirstSecondEndingAction extends UIAction {

    FirstSecondEndingAction(MainFrame mainFrame) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_ENDING_MAKE)).withCommand("first-second-ending"),
            AvailabilityRules.DEFAULT
                .onSelectedLine(LineRule.DISABLES)
                .and(Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT)
        );
    }

    @Override
    public OpName getUndoOpName() {
        return OpName.of(Strings.ACTION_EDIT_OP_MAKE_ENDING);
    }

    @Override
    protected boolean enableFromOwnRule() {
        return getMusicEditOperations().canMakeFirstSecondEnding();
    }

    @Override
    protected void performAction(ActionEvent e) {
        getScoreViewController().makeFirstSecondEnding();
    }
}
