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

import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.ui.UIUtils;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreViewController;

/** The command that clears the selection. */
public final class DeselectAction extends ScoreFocusedAction {

    public static DeselectAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new DeselectAction(mainFrame, messageCenter);
    }

    private DeselectAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_EDIT_DESELECT.get())
                .withCommand("deselect")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_D, UIUtils.MENU_SHORTCUT_MASK)),
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING)
        );
    }

    @Override
    protected boolean enableFromOwnRule() {
        return getScoreView().getSelectionCoordinator().hasSelection();
    }

    @Override
    protected void performOn(ScoreViewController controller) {
        getScoreView().getSelectionCoordinator().clearSelection();
    }
}
