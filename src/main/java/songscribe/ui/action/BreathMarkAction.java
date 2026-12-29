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

/** The entry of the breath mark. */
public final class BreathMarkAction extends ElementTypeAction {

    public static BreathMarkAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new BreathMarkAction(mainFrame, messageCenter);
    }

    private BreathMarkAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ElementType.BREATH_MARK,
            ActionPresentation.named(Strings.ACTION_BREATH_MARK.get())
                .withCommand("breath-mark")
                .withTooltip(Strings.ACTION_BREATH_MARK_TOOLTIP.get())
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, 0)),
            NON_DURATION_RULES
        );
    }

    @Override
    public @Nullable StaffElement admit(StaffElement element) {
        return element.getType() == ElementType.BREATH_MARK ? element : null;
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        // Every selection that enables the entry holds breath marks, so the entry is then checked,
        // and a checked sticky action is not performed.
        choose();
    }
}
