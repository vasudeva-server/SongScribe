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
import java.util.ArrayList;
import java.util.List;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JLabel;
import javax.swing.JPanel;

import songscribe.Strings;
import songscribe.binding.Bindings;

/** Status-bar indicator of the current page, which also goes to a page. */
final class PageStatusBarPanel extends JPanel {

    private static final int CONTROL_GAP_VIEW_PX = 2;

    private final ScoreView scoreView;

    private final StatusBarMenuButton pageButton = new StatusBarMenuButton();

    /** By page index. */
    private final List<JCheckBoxMenuItem> pageItems = new ArrayList<>();

    private final JLabel pageCountLabel = new JLabel();

    // Never disposed: the status bar lives for the process, so there is no retirement to release
    // it at.
    private final Bindings bindings = new Bindings();

    PageStatusBarPanel(ScoreView scoreView) {
        super(new FlowLayout(FlowLayout.CENTER, CONTROL_GAP_VIEW_PX, 0));
        this.scoreView = scoreView;
        setOpaque(false);

        add(new JLabel(Strings.STATUS_PAGE_LABEL.get()));
        pageButton.setName(ComponentNames.PAGE_INDICATOR_BUTTON);
        add(pageButton);
        pageCountLabel.setName(ComponentNames.PAGE_COUNT_LABEL);
        add(pageCountLabel);

        bindings.bind(this::updateState, scoreView.pageStatus());
    }

    private void updateState(PageStatus status) {
        pageButton.setMenuText(numberText(status.pageIndex()));
        pageCountLabel.setText(Strings.STATUS_PAGE_COUNT.format(status.pageCount()));

        if (pageItems.size() != status.pageCount()) {
            rebuildMenu(status.pageCount());
        }

        pageButton.checkOnly(pageItems.get(status.pageIndex()));
    }

    private void rebuildMenu(int pageCount) {
        pageButton.removeAllChoices();
        pageItems.clear();

        for (var i = 0; i < pageCount; i++) {
            var pageIndex = i;
            var item = pageButton.addChoice(numberText(pageIndex));
            item.addActionListener(_ -> scoreView.scrollToPage(pageIndex));
            pageItems.add(item);
        }
    }

    private static String numberText(int pageIndex) {
        return Strings.STATUS_PAGE_NUMBER.format(PageStatus.pageNumber(pageIndex));
    }
}
