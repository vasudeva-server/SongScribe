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

import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;

/**
 * An edit on the score's selection that runs only while the score holds keyboard focus.
 *
 * <p>The terminal may not be copied, cut, pasted over or deleted, so every one of these edits
 * is disabled while it is selected.
 */
public abstract class ScoreFocusedEditAction extends ScoreFocusedAction {

    protected ScoreFocusedEditAction(
        MainFrame mainFrame, MessageCenter messageCenter, ActionPresentation presentation, AvailabilityRules rules
    ) {
        super(mainFrame, messageCenter, presentation, rules);
    }

    @Override
    protected final boolean enableFromOwnRule() {
        return !isTerminalSelected() && hasOperand(getScoreView());
    }

    private boolean isTerminalSelected() {
        return getScoreView().getSelectionCoordinator().isTerminalSelected();
    }

    protected abstract boolean hasOperand(ScoreView scoreView);
}
