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

/** The command that copies the selected range to the clipboard. */
public final class CopyAction extends RangeEditAction {

    public static CopyAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new CopyAction(mainFrame, messageCenter);
    }

    private CopyAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_EDIT_COPY.get())
                .withCommand("edit-copy")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_C, UIUtils.MENU_SHORTCUT_MASK))
        );
    }

    @Override
    protected void performOn(ScoreViewController controller) {
        controller.copy();
    }
}
