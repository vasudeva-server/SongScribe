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
package songscribe.ui.dialog;

import java.awt.BorderLayout;
import java.awt.CardLayout;
import java.awt.Container;
import java.util.Arrays;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import javax.swing.DefaultListModel;
import javax.swing.DefaultListSelectionModel;
import javax.swing.JComponent;
import javax.swing.JList;
import javax.swing.JPanel;
import javax.swing.ListModel;
import javax.swing.ListSelectionModel;
import javax.swing.UIManager;

import com.formdev.flatlaf.FlatClientProperties;
import org.jspecify.annotations.Nullable;

import songscribe.ui.FlatLafKey;
import songscribe.ui.component.ThemeAwareMatteBorder;
import songscribe.util.UIUtils;

/**
 * The tabs of a dialog: a full-height sidebar that lists them, beside the tab that is selected.
 */
final class TabbedContent {

    private final List<BaseDialog.Tab> tabs;
    private final JList<String> tabList;
    private final JPanel tabCards = new JPanel(new CardLayout());
    // The column to the right of the full-height sidebar: holds the tab cards and,
    // for a StandardDialog, its button panel — so the sidebar spans the full dialog
    // height while the buttons sit only under the content (macOS System Settings look).
    private final JPanel tabContentArea = new JPanel(new BorderLayout());
    private final JPanel component = new JPanel(new BorderLayout());

    TabbedContent(BaseDialog.Tab first, BaseDialog.Tab... rest) {
        tabs = Stream.concat(Stream.of(first), Arrays.stream(rest)).toList();

        var tabListModel = new DefaultListModel<String>();

        for (var i = 0; i < tabs.size(); i++) {
            var tab = tabs.get(i);
            tab.build();
            tabCards.add(tab, cardName(i));
            tabListModel.addElement(tab.getTitle());
        }

        tabList = buildTabList(tabListModel);
        tabList.addListSelectionListener(event -> {
            if (event.getValueIsAdjusting()) {
                return;
            }

            showSelected(tabList.getSelectedIndex());
        });

        tabContentArea.add(tabCards, BorderLayout.CENTER);
        component.add(new SidebarPanel(tabList), BorderLayout.WEST);
        component.add(tabContentArea, BorderLayout.CENTER);
    }

    JComponent component() {
        return component;
    }

    Container buttonRowContainer() {
        return tabContentArea;
    }

    BaseDialog.Tab firstTab() {
        return tabs.getFirst();
    }

    void select(BaseDialog.Tab tab) {
        tabList.setSelectedIndex(tabs.indexOf(tab));
    }

    /** Null when the tab names no control to hold the caret. */
    @Nullable
    JComponent initialFocus(BaseDialog.Tab tab) {
        return tab.getInitialFocus();
    }

    void tabsWillHide() {
        for (var tab : tabs) {
            tab.tabWillHide();
        }
    }

    void windowDidLoseFocus() {
        for (var tab : tabs) {
            tab.windowDidLoseFocus();
        }
    }

    private static String cardName(int index) {
        return String.valueOf(index);
    }

    private static JList<String> buildTabList(ListModel<String> model) {
        var list = new JList<>(model) {
            @Override
            public void updateUI() {
                // Fired from JComponent's ctor (via setUI) BEFORE our init runs —
                // reference no instance fields; the static lookup is safe.
                super.updateUI();
                setBackground(FlatLafKey.DIALOG_SIDEBAR_BACKGROUND.get());
            }
        };
        list.setName(BaseDialog.TAB_LIST);
        list.setSelectionModel(new KeptSelectionModel());
        list.setOpaque(true);
        list.setFixedCellHeight(FlatLafKey.DIALOG_LIST_CELL_HEIGHT.get());
        list.setBorder(UIUtils.spacingBorder(FlatLafKey.DIALOG_SIDEBAR_PADDING));
        list.putClientProperty(
            FlatClientProperties.STYLE,
            "selectionArc: " + FlatLafKey.DIALOG_LIST_SELECTION_ARC.get()
        );
        return list;
    }

    private void showSelected(int index) {
        // Every other tab is told to hide, one that was never shown included, so tabWillHide
        // must be safe to repeat.
        for (var i = 0; i < tabs.size(); i++) {
            var tab = tabs.get(i);

            if (i == index) {
                tab.tabWillShow();
            } else {
                tab.tabWillHide();
            }
        }

        ((CardLayout) tabCards.getLayout()).show(tabCards, cardName(index));

        // A tab appears either because the dialog is opening or because the user switched
        // to it. The show path handles the first case; here the window is already up and
        // that path has come and gone, so honor the tab's own leading control now. Read
        // after the card swap above, or the control is not yet displayable.
        if (tabCards.isShowing()) {
            BaseDialog.requestFocusLater(initialFocus(tabs.get(index)));
        }
    }

    /** A selection of one tab that the user cannot clear. */
    private static final class KeptSelectionModel extends DefaultListSelectionModel {

        private KeptSelectionModel() {
            setSelectionMode(ListSelectionModel.SINGLE_SELECTION);
        }

        // A menu-shortcut click or Space on the selected row comes here (BasicListUI).
        @Override
        public void removeSelectionInterval(int firstIndex, int lastIndex) {}

        // The clearSelection action of the list's key bindings, such as Control-Backslash,
        // comes here (BasicListUI).
        @Override
        public void clearSelection() {}
    }

    private static final class SidebarPanel extends JPanel {
        private SidebarPanel(JComponent tabList) {
            super(new BorderLayout());
            setOpaque(true);

            setBorder(new ThemeAwareMatteBorder(
                Set.of(ThemeAwareMatteBorder.Side.RIGHT), FlatLafKey.DIALOG_SIDEBAR_BORDER_COLOR
            ));
            add(tabList, BorderLayout.CENTER);
        }

        @Override
        public void updateUI() {
            // Fired from JComponent's ctor (via setUI) BEFORE our init runs —
            // reference no instance fields; the static lookup is safe.
            super.updateUI();
            setBackground(UIManager.getColor("TabbedPane.background"));
        }
    }
}
