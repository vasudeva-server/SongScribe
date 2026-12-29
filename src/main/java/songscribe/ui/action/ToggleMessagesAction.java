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
import songscribe.ui.UIUtils;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ReportStatus;

/**
 * Shows or hides the Messages panel. {@link #setPanelShown} must be
 * called each time the panel is shown or hidden, and {@link #setStatus} each time the panel's
 * status changes; this keeps the selected state, the tooltip and the icon current.
 */
public final class ToggleMessagesAction extends MirroredUIAction {

    private static final int ICON_SIZE = 20;

    public static ToggleMessagesAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new ToggleMessagesAction(mainFrame, messageCenter);
    }

    // No DISABLE_WHEN_EDITING_TEXT: during an in-place text edit the editor, not the panel, holds
    // focus, so neither showing nor hiding the panel moves it and the edit goes on.
    private ToggleMessagesAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_WINDOW_MESSAGES.get())
                .withCommand("window-messages")
                .withTooltip(Strings.ACTION_WINDOW_MESSAGES_SHOW_TOOLTIP.get())
                .withAccelerator(
                    KeyStroke.getKeyStroke(KeyEvent.VK_M, UIUtils.MENU_SHORTCUT_MASK | InputEvent.SHIFT_DOWN_MASK)
                ),
            // Shows and hides the panel only; the document is untouched.
            AvailabilityRules.DEFAULT.and(Flag.ENABLED_DURING_GRACE_ENTRY)
        );

        setStatus(ReportStatus.EMPTY);
    }

    public void setPanelShown(boolean shown) {
        setSelected(shown);

        var tooltipKey = shown ? Strings.ACTION_WINDOW_MESSAGES_HIDE_TOOLTIP : Strings.ACTION_WINDOW_MESSAGES_SHOW_TOOLTIP;
        putValue(SHORT_DESCRIPTION, tooltipKey.get());
    }

    public void setStatus(ReportStatus status) {
        setIcon(new ActionPresentation.Icon.Image(status.icon(ICON_SIZE)));
    }

    @Override
    protected void performAction(ActionEvent e) {
        var messagesSplit = getMainFrame().getMessagesSplit();

        if (messagesSplit.isMessagesPanelVisible()) {
            messagesSplit.hideMessagesPanel();
        } else {
            messagesSplit.showMessagesPanel();
        }
    }
}
