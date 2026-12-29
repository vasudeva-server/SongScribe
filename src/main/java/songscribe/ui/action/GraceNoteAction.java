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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.StaffElement;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/** The entry of the grace note. */
public final class GraceNoteAction extends ElementTypeAction {

    public static GraceNoteAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new GraceNoteAction(mainFrame, messageCenter);
    }

    private GraceNoteAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ElementType.GRACE_QUAVER,
            ActionPresentation.named(Strings.ACTION_DURATION_GRACE.get())
                .withSvgIcon("grace.svg", 26)
                .withCommand("duration-grace-eighth")
                .withTooltip(Strings.ACTION_DURATION_GRACE_TOOLTIP.get())
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_G, 0)),
            DURATION_RULES.and(Flag.DISABLE_IN_REST_MODE, Flag.DISABLE_IN_SELECT_MODE)
        );
    }

    @Override
    public @Nullable StaffElement admit(StaffElement element) {
        // The entry cannot be applied to a selection, so it must not show as pressed for a selected
        // grace note either.
        return null;
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        choose();
    }
}
