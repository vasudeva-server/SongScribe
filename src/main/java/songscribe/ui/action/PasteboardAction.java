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
 * An operation on the score's selection that the clipboard or a deletion defines. It runs only
 * while the score holds keyboard focus.
 */
public abstract class PasteboardAction extends UIAction {

    protected PasteboardAction(
        MainFrame mainFrame,
        String name,
        String actionCommand,
        int virtualKey,
        int modifiers,
        Flag... flags
    ) {
        super(mainFrame, name, actionCommand, virtualKey, modifiers, flags);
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

    /**
     * Overridden because the base handlers call the base version directly, which would
     * force-enable COPY/CUT/PASTE regardless of selection or clipboard content.
     */
    @Override
    public final boolean updateEnabledState() {
        if (!super.updateEnabledState()) {
            return false;
        }

        var isEnabled = updateScoreEnabledState();
        setEnabled(isEnabled);
        return isEnabled;
    }

    /**
     * The terminal may not be copied, cut, pasted over or deleted, so every pasteboard operation
     * is disabled while it is selected.
     */
    protected boolean isTerminalSelected() {
        return getScoreView().getSelectionCoordinator().isTerminalSelected();
    }

    protected boolean updateScoreEnabledState() {
        if (isTerminalSelected()) {
            return false;
        }

        var scoreView = getScoreView();

        return hasOperand(scoreView);
    }

    /**
     * Whether the score holds what this operation acts on. The default accepts any score:
     * {@link DeleteAction} adds its own checks in {@link #updateScoreEnabledState()}.
     */
    protected boolean hasOperand(ScoreView scoreView) {
        return true;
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
