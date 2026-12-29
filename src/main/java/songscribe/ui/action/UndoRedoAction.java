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

import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.UndoStateDidChangeNotification;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/** A command that moves one step through the undo history, and is labeled with that step. */
abstract class UndoRedoAction extends UIAction {

    /**
     * @param presentation without an accelerator: both actions use Z, with these modifiers
     */
    UndoRedoAction(
        MainFrame mainFrame, MessageCenter messageCenter, ActionPresentation presentation, int acceleratorModifiers
    ) {
        super(
            mainFrame, messageCenter,
            presentation.withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_Z, acceleratorModifiers)),
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT)
        );
    }

    abstract String currentLabel();

    abstract boolean stackHasStep();

    @Override
    protected final boolean enableFromOwnRule() {
        return stackHasStep();
    }

    @Handler
    public final void undoStateDidChange(UndoStateDidChangeNotification message) {
        refreshLabelAndState();
    }

    @Handler
    public final void documentDidLoad(DocumentDidLoadNotification message) {
        refreshLabelAndState();
    }

    private void refreshLabelAndState() {
        setName(currentLabel());
        updateEnabledState();
    }
}
