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

/** Zooms and scrolls the score so that the current page is wholly in the window. */
public final class FitPageAction extends UIAction {

    public static FitPageAction createAction(ActionContext context) {
        return new FitPageAction(context);
    }

    private FitPageAction(ActionContext context) {
        super(
            context,
            ActionPresentation.named(Strings.ACTION_ZOOM_FIT_PAGE.get())
                .withCommand("zoom-fit-page")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_0, UIUtils.MENU_SHORTCUT_MASK)),
            AvailabilityRules.VIEW_ONLY
        );
    }

    @Override
    protected void performAction(ActionEvent e) {
        getScoreView().fitPageInWindow();
    }
}
