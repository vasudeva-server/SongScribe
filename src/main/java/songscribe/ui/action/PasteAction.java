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

import net.engio.mbassy.listener.Handler;

import songscribe.Strings;
import songscribe.dom.OpName;
import songscribe.message.notification.ClipboardDidChangeNotification;
import songscribe.ui.UIUtils;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.ScoreViewController;

/** The command that pastes the clipboard into the score. */
public final class PasteAction extends ScoreFocusedEditAction {

    public static PasteAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new PasteAction(mainFrame, messageCenter);
    }

    private PasteAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_EDIT_PASTE.get())
                .withCommand("edit-paste")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_V, UIUtils.MENU_SHORTCUT_MASK)),
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT)
        );
    }

    @Handler
    public void clipboardDidChange(ClipboardDidChangeNotification message) {
        updateEnabledState();
    }

    @Override
    public OpName getUndoOpName() {
        return OpName.of(Strings.ACTION_EDIT_OP_PASTE);
    }

    @Override
    protected boolean hasOperand(ScoreView scoreView) {
        return scoreView.hasClipboardContent();
    }

    @Override
    protected void performOn(ScoreViewController controller) {
        controller.paste();
    }
}
