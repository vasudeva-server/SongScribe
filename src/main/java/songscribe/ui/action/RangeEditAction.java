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
 * An edit whose operand is the selected range.
 */
public abstract class RangeEditAction extends ScoreFocusedEditAction {

    protected RangeEditAction(MainFrame mainFrame, MessageCenter messageCenter, ActionPresentation presentation) {
        super(
            mainFrame, messageCenter,
            presentation,
            AvailabilityRules.DEFAULT.and(
                Flag.DISABLE_WHEN_PLAYING,
                // Acts only on a range selection, and none can exist during a grace note entry: it runs
                // inside EDIT mode, where a lyric is the only selectable thing.
                Flag.ENABLED_DURING_GRACE_ENTRY
            )
        );
    }

    @Override
    protected final boolean hasOperand(ScoreView scoreView) {
        return scoreView.getSelectionCoordinator().getRangeSize() > 0;
    }
}
