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

import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreViewController;

/**
 * An action that runs only while the score holds keyboard focus.
 */
public abstract class ScoreFocusedAction extends UIAction {

    protected ScoreFocusedAction(
        MainFrame mainFrame, MessageCenter messageCenter, ActionPresentation presentation, AvailabilityRules rules
    ) {
        super(mainFrame, messageCenter, presentation, rules);
    }

    /** Called only while the score holds keyboard focus. */
    protected abstract void performOn(ScoreViewController controller);

    @Override
    protected final void performAction(ActionEvent e) {
        // The menu and the accelerators reach this while another component holds focus, and
        // the operation then belongs to that component, not to the score's selection.
        if (!getScoreView().isFocusOwner()) {
            return;
        }

        performOn(getScoreViewController());
    }
}
