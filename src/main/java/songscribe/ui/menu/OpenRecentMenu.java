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

import java.util.ArrayList;
import java.util.List;
import javax.swing.Action;
import javax.swing.JMenu;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.ui.action.OpenRecentAction;
import songscribe.ui.component.MainFrame;

/** The menu of the recently opened files, which follows the list of them. */
final class OpenRecentMenu extends JMenu {

    private final MainFrame mainFrame;
    private final Action clearRecentsAction;

    // The current generation of per-entry actions. Each subscribes itself to the bus in its
    // constructor, so a rebuild disposes the outgoing generation rather than leaving it to
    // handle every notification until the collector reaches it.
    private List<OpenRecentAction> openRecentActions = List.of();

    // Never disposed: the menu lives as long as the process.
    private final Bindings processBindings = new Bindings();

    OpenRecentMenu(MainFrame mainFrame, Action clearRecentsAction) {
        super(Strings.get(Strings.MENU_FILE_OPEN_RECENT));
        this.mainFrame = mainFrame;
        this.clearRecentsAction = clearRecentsAction;
        rebuild();
        processBindings.onNotify(RecentDocumentsManager.recents(), this::rebuild);
    }

    private void rebuild() {
        removeAll();
        openRecentActions.forEach(OpenRecentAction::dispose);
        var recents = RecentDocumentsManager.getRecents();

        var paths = recents.paths();

        if (paths.isEmpty()) {
            openRecentActions = List.of();
            add(new PlaceholderMenuItem(Strings.get(Strings.MENU_FILE_NO_RECENT_DOCUMENTS)));
        } else {
            var labels = recents.labels();
            var recentActions = new ArrayList<OpenRecentAction>(paths.size());

            for (var i = 0; i < paths.size(); i++) {
                var recentAction = new OpenRecentAction(mainFrame, labels.get(i), paths.get(i));
                recentAction.updateEnabledState();
                recentActions.add(recentAction);
            }

            openRecentActions = List.copyOf(recentActions);
            openRecentActions.forEach(this::add);
            addSeparator();
            add(clearRecentsAction);
        }
    }
}
