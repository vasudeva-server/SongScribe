/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.action;

import java.awt.event.ActionEvent;

import songscribe.Strings;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.AboutDialog;

/**
 * Opens the About window.
 */
public final class AboutOpenAction extends UIAction {

    public static AboutOpenAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new AboutOpenAction(mainFrame, messageCenter);
    }

    private AboutOpenAction(MainFrame mainFrame, MessageCenter messageCenter) {
        // Modeless and touching no document: a grace note entry keeps going underneath it.
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_ABOUT.get()).withCommand("about"),
            AvailabilityRules.DEFAULT.and(Flag.OPENS_DIALOG, Flag.ENABLED_DURING_GRACE_ENTRY)
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        AboutDialog.show(getMainFrame(), getMessageCenter());
    }
}
