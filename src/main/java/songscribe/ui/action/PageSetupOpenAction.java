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

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.ui.dialog.DisplayLength;
import songscribe.ui.dialog.PageSetupController;
import songscribe.ui.dialog.PageSetupDialog;

import static songscribe.ui.UIUtils.MENU_SHORTCUT_MASK;

/**
 * Opens the Page Setup dialog.
 */
public final class PageSetupOpenAction extends DialogOpenAction<PageSetupDialog> {

    public static PageSetupOpenAction createAction(ActionContext context) {
        return new PageSetupOpenAction(context);
    }

    private PageSetupOpenAction(ActionContext context) {
        super(
            context,
            ActionPresentation.named(Strings.ACTION_FILE_PAGE_SETUP.get())
                .withCommand("page-setup")
                .withAccelerator(KeyStroke.getKeyStroke(
                    KeyEvent.VK_P, MENU_SHORTCUT_MASK | InputEvent.SHIFT_DOWN_MASK)),
            frame -> {
                var scoreView = frame.getScoreView();
                var display = DisplayLength.ofPreference();
                var controller = new PageSetupController(scoreView.getSong(), display);

                return new PageSetupDialog(frame, context.messageCenter(), controller.ops(), display);
            },
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING)
        );
    }
}
