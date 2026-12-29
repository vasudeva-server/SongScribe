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
import java.nio.file.Path;

import songscribe.lifecycle.Disposable;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * Opens one recent file. Whoever builds an instance must dispose it when its menu item is discarded.
 */
public final class OpenRecentAction extends UIAction implements Disposable {

    private final Path path;

    public OpenRecentAction(MainFrame mainFrame, MessageCenter messageCenter, String label, Path path) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(label),
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING)
        );
        this.path = path;
    }

    @Override
    protected void performAction(ActionEvent e) {
        getMainFrame().openFile(path.toFile());
    }

    @Override
    public void dispose() {
        endSubscription();
    }
}
