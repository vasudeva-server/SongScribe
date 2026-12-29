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

import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * An action whose check mark follows what the song holds over the selection.
 */
public abstract class SelectionMirroredUIAction extends MirroredUIAction {

    protected SelectionMirroredUIAction(
        MainFrame mainFrame, MessageCenter messageCenter, ActionPresentation presentation, AvailabilityRules rules
    ) {
        super(mainFrame, messageCenter, presentation, rules);
    }

    @Handler
    public final void musicSelectionDidChange(MusicSelectionDidChangeNotification message) {
        setSelected(mirroredState());
    }

    /**
     * A span that undo or redo adds or removes leaves the selection range intact, so no
     * {@link MusicSelectionDidChangeNotification} comes, and without this handler the checked
     * state stays stale.
     */
    @Handler
    public final void songDidChange(SongDidChangeNotification message) {
        setSelected(mirroredState());
    }

    /** Read also while the action is disabled, and while nothing is selected. */
    protected abstract boolean mirroredState();

    @Override
    protected final void performAction(ActionEvent e) {
        performEdit();

        // A Swing button or menu item flips the check mark before it performs the action, and an edit that
        // changes nothing posts no notification that would set the mark right.
        setSelected(mirroredState());
    }

    protected abstract void performEdit();
}
