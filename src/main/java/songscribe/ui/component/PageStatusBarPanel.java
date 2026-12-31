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

package songscribe.ui.component;

import java.awt.FlowLayout;
import javax.swing.JMenuItem;
import javax.swing.JPanel;

import songscribe.Strings;
import songscribe.binding.Bindings;

/** Status-bar indicator of the current page, which also goes to a page. */
final class PageStatusBarPanel extends JPanel {

    private final ScoreView scoreView;

    private final StatusBarMenuButton pageButton = new StatusBarMenuButton();

    // Never disposed: the status bar lives for the process, so there is no retirement to release
    // it at.
    private final Bindings bindings = new Bindings();

    PageStatusBarPanel(ScoreView scoreView) {
        super(new FlowLayout(FlowLayout.CENTER, 0, 0));
        this.scoreView = scoreView;
        setOpaque(false);

        pageButton.setName(ComponentNames.PAGE_INDICATOR_BUTTON);
        add(pageButton);

        bindings.bind(this::updateState, scoreView.pageStatus());
    }

    private void updateState(PageStatus status) {
        pageButton.setMenuText(Strings.STATUS_PAGE_INDICATOR.format(
            PageStatus.pageNumber(status.pageIndex()),
            status.pageCount()
        ));

        var menu = pageButton.popupMenu();

        if (menu.getComponentCount() == status.pageCount()) {
            return;
        }

        menu.removeAll();

        for (var i = 0; i < status.pageCount(); i++) {
            var pageIndex = i;
            var item = new JMenuItem(Strings.STATUS_PAGE_ITEM.format(PageStatus.pageNumber(pageIndex)));
            item.addActionListener(_ -> scoreView.scrollToPage(pageIndex));
            menu.add(item);
        }
    }
}
