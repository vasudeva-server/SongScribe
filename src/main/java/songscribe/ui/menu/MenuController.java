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

import java.awt.GraphicsEnvironment;
import java.awt.Toolkit;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import javax.swing.Action;
import javax.swing.Icon;
import javax.swing.ImageIcon;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JMenu;
import javax.swing.JMenuBar;
import javax.swing.JMenuItem;

import com.formdev.flatlaf.util.SystemInfo;
import com.uber.nullaway.annotations.Initializer;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.error.RuntimeError;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.ui.action.Actions;
import songscribe.ui.action.OpenRecentAction;
import songscribe.ui.action.QuitAction;
import songscribe.ui.component.MainFrame;
import songscribe.ui.platform.mac.MacNativeMenuController;

public class MenuController {

    private static final Logger LOG = LoggerFactory.getLogger(MenuController.class);

    private final MainFrame mainFrame;
    private final Actions actions;
    JMenu openRecentMenu;

    // The current generation of per-entry actions. Each subscribes itself to the bus in its
    // constructor, so a rebuild disposes the outgoing generation rather than leaving it to
    // handle every notification until the collector reaches it.
    private List<OpenRecentAction> openRecentActions = List.of();

    // Never disposed: the controller lives as long as the process.
    private final Bindings processBindings = new Bindings();

    /** Call it once: nothing releases what it creates. */
    public static void init(MainFrame mainFrame) {
        new MenuController(mainFrame);
    }

    private MenuController(MainFrame mainFrame) {
        this.mainFrame = mainFrame;
        actions = mainFrame.getActions();
        initMenus();
        processBindings.onNotify(RecentDocumentsManager.recents(), this::rebuildOpenRecentMenu);
    }

    void initMenus() {
        var menuBar = new JMenuBar();

        menuBar.add(initFileMenu());
        menuBar.add(initEditMenu());
        menuBar.add(new NotationMenu(actions));
        menuBar.add(initWindowMenu());

        if (SystemInfo.isMacOS) {
            // Desktop.getDesktop().setDefaultMenuBar(menuBar) is broken in macOS.
            // We have to use setJMenuBar() in conjunction with
            // apple.laf.useScreenMenuBar (set in SongScribe.main).
            mainFrame.setJMenuBar(menuBar);
        }

        if (SystemInfo.isMacOS) {
            try {
                new MacNativeMenuController(actions);
            } catch (Throwable e) {
                if (GraphicsEnvironment.isHeadless()) {
                    LOG.debug("MacNativeMenuController not available: {}", e.getMessage());
                } else {
                    throw RuntimeError.exit("MacNativeMenuController not available", e);
                }
            }
        }
    }

    @Initializer
    JMenu initFileMenu() {
        var menu = new JMenu(Strings.get(Strings.MENU_FILE));
        menu.add(actions.newAction);
        menu.add(actions.openAction);
        openRecentMenu = new JMenu(Strings.get(Strings.MENU_FILE_OPEN_RECENT));
        rebuildOpenRecentMenu();
        menu.add(openRecentMenu);
        menu.add(actions.closeWindowAction);

        menu.addSeparator();

        menu.add(actions.saveAction);
        menu.add(actions.saveAsAction);
        menu.add(actions.revertToSavedAction);

        menu.addSeparator();

        menu.add(actions.songSettingsAction);

        menu.addSeparator();

        menu.add(actions.printAction);

        if (!SystemInfo.isMacOS) {
            menu.addSeparator();
            var quitAction = QuitAction.createQuitAction(mainFrame);
            quitAction.updateEnabledState();
            menu.add(quitAction);
        }

        return menu;
    }

    void rebuildOpenRecentMenu() {
        openRecentMenu.removeAll();
        openRecentActions.forEach(OpenRecentAction::dispose);
        var recents = RecentDocumentsManager.getRecents();

        if (recents.isEmpty()) {
            openRecentActions = List.of();
            var noRecentItem = new JMenuItem(Strings.get(Strings.MENU_FILE_NO_RECENT_DOCUMENTS));
            noRecentItem.setEnabled(false);
            openRecentMenu.add(noRecentItem);
        } else {
            var labels = buildLabels(recents);
            var recentActions = new ArrayList<OpenRecentAction>(recents.size());

            for (var i = 0; i < recents.size(); i++) {
                var recentAction = new OpenRecentAction(mainFrame, labels.get(i), recents.get(i));
                recentAction.updateEnabledState();
                recentActions.add(recentAction);
            }

            openRecentActions = List.copyOf(recentActions);
            openRecentActions.forEach(openRecentMenu::add);
            openRecentMenu.addSeparator();
            openRecentMenu.add(actions.clearRecentsAction);
        }
    }

    /**
     * A file name that is in the list once is the whole label. Files with the same name get the
     * name, " — " and their folder, with the smallest number of folder names, the same for each of
     * them, that makes the labels differ. A folder with no more names than that is given as its
     * whole path, with the home folder as {@code ~}.
     *
     * @param paths each absolute, and none in the list twice
     * @return the labels, in the order of the paths
     * @invariant Different files get different labels.
     */
    static List<String> buildLabels(List<? extends Path> paths) {
        var nameToIndices = new LinkedHashMap<String, List<Integer>>();

        for (var i = 0; i < paths.size(); i++) {
            var filename = paths.get(i).getFileName().toString();
            nameToIndices.computeIfAbsent(filename, k -> new ArrayList<>()).add(i);
        }

        var labels = new String[paths.size()];

        for (var entry : nameToIndices.entrySet()) {
            var filename = entry.getKey();
            var indices = entry.getValue();

            if (indices.size() == 1) {
                labels[indices.getFirst()] = filename;
            } else {
                disambiguate(paths, indices, filename, labels);
            }
        }

        return List.of(labels);
    }

    private static void disambiguate(
        List<? extends Path> paths,
        List<Integer> indices,
        String filename,
        String[] labels
    ) {
        var folderTexts = new ArrayList<String>(indices.size());
        var wantedNameCount = 0;

        do {
            wantedNameCount++;
            folderTexts.clear();

            for (var index : indices) {
                var path = paths.get(index);
                var folder = path.getParent();

                if (folder == null) {
                    throw new IllegalArgumentException("Path is not absolute: " + path);
                }

                folderTexts.add(folderText(folder, wantedNameCount));
            }
        } while (new HashSet<>(folderTexts).size() < folderTexts.size());

        for (var i = 0; i < indices.size(); i++) {
            labels[indices.get(i)] = filename + " — " + folderTexts.get(i);
        }
    }

    private static String folderText(Path folder, int wantedNameCount) {
        var nameCount = folder.getNameCount();

        if (nameCount > wantedNameCount) {
            return folder.subpath(nameCount - wantedNameCount, nameCount).toString();
        }

        return tildeSubstitute(folder);
    }

    private static String tildeSubstitute(Path path) {
        var homePath = Path.of(System.getProperty("user.home"));

        if (path.startsWith(homePath)) {
            return Path.of("~").resolve(homePath.relativize(path)).toString();
        }

        return path.toString();
    }

    JMenu initWindowMenu() {
        var menu = new JMenu(Strings.get(Strings.MENU_WINDOW));

        // The native check mark matches the system menus. The menu bar is installed on macOS
        // only, so this image URL is always available where the menu shows.
        var checkmark = new ImageIcon(
            Toolkit.getDefaultToolkit().createImage("NSImage://NSMenuOnStateTemplate")
        );

        menu.add(actions.minimizeWindowAction);
        menu.add(actions.zoomWindowAction);
        menu.addSeparator();
        menu.add(checkItem(actions.toggleMessagesAction, checkmark));
        menu.addSeparator();
        menu.add(checkItem(actions.focusScoreAction, checkmark));

        return menu;
    }

    private static JCheckBoxMenuItem checkItem(Action action, Icon checkmark) {
        var item = new JCheckBoxMenuItem(action);
        item.setSelectedIcon(checkmark);
        return item;
    }

    JMenu initEditMenu() {
        var menu = new JMenu(Strings.get(Strings.MENU_EDIT));

        menu.add(actions.undoAction);
        menu.add(actions.redoAction);
        menu.addSeparator();

        menu.add(actions.cutAction);
        menu.add(actions.copyAction);
        menu.add(actions.pasteAction);
        menu.add(actions.deleteAction);
        menu.add(actions.selectAllElementsAction);
        menu.add(actions.deselectAction);

        menu.addSeparator();

        var lineMenu = new JMenu(Strings.get(Strings.MENU_SONG_LINE));
        lineMenu.add(actions.addLineAction);
        lineMenu.add(actions.insertLineBeforeAction);
        lineMenu.add(actions.insertLineAfterAction);
        menu.add(lineMenu);

        if (!SystemInfo.isMacOS) {
            menu.addSeparator();
            menu.add(actions.preferencesAction);
        }

        return menu;
    }

}
