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
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.ui.UIUtils;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * Saves the open song.
 */
public final class SaveAction extends UIAction {

    // Not ENABLED_DURING_GRACE_ENTRY: a save ends a grace note entry, which removes the grace note that
    // waits for its host.
    static final AvailabilityRules SAVE_RULES = AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING);

    public static SaveAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new SaveAction(mainFrame, messageCenter);
    }

    private SaveAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_FILE_SAVE.get())
                .withCommand("save")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_S, UIUtils.MENU_SHORTCUT_MASK)),
            SAVE_RULES
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        getMainFrame().save();
    }
}
