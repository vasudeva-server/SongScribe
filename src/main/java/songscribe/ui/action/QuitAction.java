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
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.lifecycle.Shutdown;
import songscribe.ui.component.MainFrame;

/**
 * Asks to quit the app. The Close command is this action too, because closing the main window quits.
 */
public final class QuitAction extends UIAction {

    /** For systems other than macOS, which provides its own Quit item. */
    public static QuitAction createQuitAction(MainFrame mainFrame) {
        return new QuitAction(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_FILE_EXIT))
                .withCommand("quit")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F4, InputEvent.ALT_DOWN_MASK))
        );
    }

    public static QuitAction createCloseWindowAction(MainFrame mainFrame) {
        return new QuitAction(mainFrame, ActionPresentation.named(Strings.get(Strings.ACTION_FILE_CLOSE)));
    }

    // Not ENABLED_DURING_GRACE_ENTRY: shutdown ends a grace note entry, which removes the grace note that
    // waits for its host, even when the user then cancels the shutdown.
    private QuitAction(MainFrame mainFrame, ActionPresentation presentation) {
        super(mainFrame, presentation, AvailabilityRules.DEFAULT);
    }

    @Override
    protected void performAction(ActionEvent e) {
        Shutdown.requestQuit();
    }
}
