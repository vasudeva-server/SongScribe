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
import songscribe.message.notification.ModifiedStateDidChangeNotification;
import songscribe.ui.component.MainFrame;

public final class RevertToSavedAction extends UIAction {

    public static RevertToSavedAction createAction(MainFrame mainFrame) {
        return new RevertToSavedAction(mainFrame);
    }

    private RevertToSavedAction(MainFrame mainFrame) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_FILE_REVERT_TO_SAVED)).withCommand("revert-to-saved"),
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING)
        );

        // UIAction's constructor never calls updateEnabledState(), so a fresh action stays
        // enabled (AbstractAction's default) until a notification this action listens for
        // fires. Nothing does at launch — there's no save, undo, or song change yet — so
        // without this call the action is wrongly enabled from startup until one occurs.
        updateEnabledState();
    }

    @Override
    protected boolean enableFromOwnRule() {
        var document = getScoreView().getDocument();
        return document.getFile() != null && document.getUndoHistory().isModified();
    }

    // Two reasons the inherited song-change handlers are not enough, so do not narrow this to
    // saves: a save leaves the document unmodified but posts no SongDidChangeNotification; and
    // after an edit, SongDidChangeNotification arrives before the undo history has recorded the
    // step, so those handlers read the modified state from before the edit. This notification
    // follows every edit, undo and redo, and is what enables Revert after the first edit.
    @Handler
    public void modifiedStateDidChange(ModifiedStateDidChangeNotification message) {
        updateEnabledState();
    }

    @Override
    protected void performAction(ActionEvent e) {
        getMainFrame().revertToSaved();
    }
}
