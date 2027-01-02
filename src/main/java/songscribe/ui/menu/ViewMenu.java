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
package songscribe.ui.menu;

import java.util.List;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuItem;

import songscribe.Strings;
import songscribe.ui.ZoomStop;
import songscribe.ui.action.Actions;

/** The View menu. */
final class ViewMenu extends JMenu {

    private static final List<ZoomStop> ZOOM_TO_STOPS = List.of(
        ZoomStop.LOWEST,
        ZoomStop.NATURAL,
        ZoomStop.PERCENT_200,
        ZoomStop.PERCENT_300,
        ZoomStop.PERCENT_400,
        ZoomStop.HIGHEST
    );

    ViewMenu(Actions actions) {
        super(Strings.MENU_VIEW.get());

        add(actions.zoomInAction);
        add(actions.zoomOutAction);
        add(createZoomToMenu(actions));
        add(createActualSizeItem(actions));
        add(actions.fitPageAction);

        addSeparator();

        add(actions.showHideMarginsAction);
        add(actions.showHideCopyrightAction);
        add(new JCheckBoxMenuItem(actions.alwaysShowPageNumbersAction));
    }

    private static JMenu createZoomToMenu(Actions actions) {
        var menu = new JMenu(Strings.MENU_VIEW_ZOOM_TO.get());

        for (var stop : ZOOM_TO_STOPS) {
            menu.add(new JCheckBoxMenuItem(actions.zoomStopAction(stop)));
        }

        return menu;
    }

    private static JMenuItem createActualSizeItem(Actions actions) {
        var item = new JMenuItem(actions.zoomStopAction(ZoomStop.NATURAL));
        item.setText(Strings.MENU_VIEW_ACTUAL_SIZE.get());

        return item;
    }
}
