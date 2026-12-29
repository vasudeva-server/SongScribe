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
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.ui.Mode;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/** The entry of one {@link Mode}. Its check mark shows whether the score view is in that mode. */
public final class ModeAction extends MirroredUIAction {

    private static final int ICON_SIZE = 22;

    private final Mode mode;

    public static ModeAction createSelectModeAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new ModeAction(
            mainFrame, messageCenter,
            Mode.SELECT,
            ActionPresentation.named(Strings.ACTION_MODE_SELECT.get())
                .withGlyphIcon("\uF3D2", ICON_SIZE)
                .withCommand("select-mode")
                .withTooltip(Strings.ACTION_MODE_SELECT_TOOLTIP.get())
        );
    }

    public static ModeAction createEditModeAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new ModeAction(
            mainFrame, messageCenter,
            Mode.EDIT,
            ActionPresentation.named(Strings.ACTION_MODE_EDIT.get())
                .withGlyphIcon("\uEF63", ICON_SIZE)
                .withCommand("edit-mode")
                .withTooltip(Strings.ACTION_MODE_EDIT_TOOLTIP.get())
        );
    }

    private ModeAction(MainFrame mainFrame, MessageCenter messageCenter, Mode mode, ActionPresentation presentation) {
        super(mainFrame, messageCenter, presentation, AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING));
        this.mode = mode;
        setSelected(getScoreView().getMode() == mode);
    }

    @Override
    protected void performAction(ActionEvent e) {
        getScoreView().setMode(mode);
    }

    @Handler
    public void modeDidChange(ModeDidChangeNotification message) {
        setSelected(message.getMode() == mode);
    }
}
