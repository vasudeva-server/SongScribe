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

import songscribe.Strings;
import songscribe.message.Message;
import songscribe.message.MessageCenter;
import songscribe.message.command.RevertToSavedCommand;
import songscribe.message.notification.DocumentWasSavedNotification;
import songscribe.message.notification.UndoStateDidChangeNotification;
import songscribe.ui.component.MainFrame;
import songscribe.undo.UndoController;

public final class RevertToSavedAction extends UIAction {

    public static RevertToSavedAction createAction(MainFrame mainFrame) {
        return new RevertToSavedAction(mainFrame);
    }

    private RevertToSavedAction(MainFrame mainFrame) {
        super(
            mainFrame,
            Strings.get(Strings.ACTION_FILE_REVERT_TO_SAVED),
            "revert-to-saved",
            Flag.DISABLE_WHEN_PLAYING
        );

        // UIAction's constructor never calls updateEnabledState(), so a fresh action stays
        // enabled (AbstractAction's default) until a notification this action listens for
        // fires. Nothing does at launch — there's no save, undo, or song change yet — so
        // without this call the action is wrongly enabled from startup until one occurs.
        updateEnabledState();
    }

    @Override
    public boolean updateEnabledState() {
        var enabledState = super.updateEnabledState() &&
            getMainFrame().getCurrentFile() != null &&
            UndoController.isModified();
        setEnabled(enabledState);
        return enabledState;
    }

    // A save leaves the document unmodified but posts no SongDidChangeNotification, so the
    // inherited handlers never re-run; listen for the save directly to disable the action.
    @Handler(priority = Message.MEDIUM_PRIORITY)
    public void documentWasSaved(DocumentWasSavedNotification message) {
        updateEnabledState();
    }

    // Undo/redo posts SongDidChangeNotification before UndoController moves the step, so
    // isModified() still gives the answer from before the replay. Refresh again once the step
    // has moved, so this action doesn't stay enabled after undoing back to a clean state.
    @Handler
    public void undoStateDidChange(UndoStateDidChangeNotification message) {
        updateEnabledState();
    }

    @Override
    protected void performAction(ActionEvent e) {
        MessageCenter.post(new RevertToSavedCommand());
    }
}
