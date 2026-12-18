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

import net.engio.mbassy.listener.Handler;

import songscribe.message.notification.ClipboardDidChangeNotification;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.ScoreViewController;

/**
 * An edit on the score's selection that runs only while the score holds keyboard focus.
 */
public abstract class ScoreFocusedEditAction extends UIAction {

    protected ScoreFocusedEditAction(MainFrame mainFrame, ActionPresentation presentation, Flag... flags) {
        super(mainFrame, presentation, flags);
    }

    @Override
    @Handler
    public void musicSelectionDidChange(
        MusicSelectionDidChangeNotification message
    ) {
        updateEnabledState();
    }

    @Handler
    public void clipboardDidChange(ClipboardDidChangeNotification message) {
        updateEnabledState();
    }

    @Override
    protected final boolean enableFromOwnRule() {
        return !isTerminalSelected() && hasOperand(getScoreView());
    }

    /**
     * The terminal may not be copied, cut, pasted over or deleted, so every one of these edits
     * is disabled while it is selected.
     */
    protected boolean isTerminalSelected() {
        return getScoreView().getSelectionCoordinator().isTerminalSelected();
    }

    /** Whether the score holds what this operation acts on. */
    protected abstract boolean hasOperand(ScoreView scoreView);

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
