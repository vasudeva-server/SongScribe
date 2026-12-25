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

package songscribe.ui.component.toolbar;

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.awt.Insets;
import javax.swing.Box;
import javax.swing.JPanel;
import javax.swing.JToolBar;
import javax.swing.UIManager;

import songscribe.ui.FlatLafKey;
import songscribe.ui.action.Actions;
import songscribe.ui.component.ModeCycleButton;
import songscribe.ui.component.ScoreViewController;
import songscribe.ui.component.StaffAnnotationPopupButton;
import songscribe.ui.component.ThemeAwareMatteBorder;
import songscribe.ui.component.ToolbarToggleButton;

/**
 * The main toolbar panel for the application.
 */
public final class MainToolbarPanel extends JPanel {

    private static final int TOOLBAR_MARGIN = 40;

    static final int NO_BORDER = 0;
    static final int LEFT_BORDER = 1;
    static final int RIGHT_BORDER = 1 << 1;

    private static final String BACKGROUND_KEY = "ToolBar.background";

    public MainToolbarPanel(ScoreViewController controller) {
        setLayout(new BorderLayout());
        // The line below the toolbar belongs to the toolbar, so it runs across the window above
        // both the score and the Messages panel.
        setBorder(new ThemeAwareMatteBorder(1, 0, 1, 0, FlatLafKey.TOOLBAR_SEPARATOR_COLOR));
        var toolsPanel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
        toolsPanel.add(createModeToolbarPanel());
        toolsPanel.add(createDurationToolbarPanel());
        toolsPanel.add(createDotRestToolbarPanel());
        toolsPanel.add(createAccidentalToolbarPanel());
        toolsPanel.add(createArticulationToolbarPanel());
        toolsPanel.add(createConnectionToolbarPanel(controller));
        toolsPanel.add(createBarlineToolbarPanel());
        toolsPanel.add(createStaffAnnotationToolbarPanel());
        add(toolsPanel, BorderLayout.WEST);

        add(Box.createHorizontalStrut(TOOLBAR_MARGIN), BorderLayout.CENTER);

        add(createPlaybackToolbarPanel(), BorderLayout.EAST);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setBackground(UIManager.getColor(BACKGROUND_KEY));
    }

    static JPanel createToolbarPanel(int borders) {
        var panel = new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));

        panel.setBorder(
            new ThemeAwareMatteBorder(
                0,
                ((borders & LEFT_BORDER) != 0) ? 1 : 0,
                0,
                ((borders & RIGHT_BORDER) != 0) ? 1 : 0,
                FlatLafKey.TOOLBAR_SEPARATOR_COLOR
            )
        );

        return panel;
    }

    private static JToolBar createToolbar() {
        var toolbar = new JToolBar();
        toolbar.setFloatable(false);
        toolbar.setRollover(true);
        toolbar.setMargin(new Insets(0, 0, 0, 0));
        return toolbar;
    }

    private static JPanel createModeToolbarPanel() {
        var panel = createToolbarPanel(NO_BORDER);
        var toolbar = createToolbar();
        toolbar.add(new ModeCycleButton());
        panel.add(toolbar);
        return panel;
    }

    private static JPanel createDurationToolbarPanel() {
        var panel = createToolbarPanel(RIGHT_BORDER);
        panel.add(new DurationToolbar());
        return panel;
    }

    private static JPanel createDotRestToolbarPanel() {
        var panel = createToolbarPanel(RIGHT_BORDER);
        panel.add(new DotRestToolbar());
        return panel;
    }

    private static JPanel createAccidentalToolbarPanel() {
        var panel = createToolbarPanel(RIGHT_BORDER);
        panel.add(new AccidentalToolbar());
        return panel;
    }

    private static JPanel createBarlineToolbarPanel() {
        var panel = createToolbarPanel(RIGHT_BORDER);
        panel.add(new BarlineToolbar());
        return panel;
    }

    private static JPanel createConnectionToolbarPanel(ScoreViewController controller) {
        var panel = createToolbarPanel(RIGHT_BORDER);
        panel.add(new ModifyNoteToolbar(controller));
        return panel;
    }

    private static JPanel createArticulationToolbarPanel() {
        var panel = createToolbarPanel(RIGHT_BORDER);
        panel.add(new ArticulationToolbar());
        return panel;
    }

    private static JPanel createStaffAnnotationToolbarPanel() {
        var panel = createToolbarPanel(NO_BORDER);
        var toolbar = new Toolbar();
        toolbar.add(new StaffAnnotationPopupButton());
        toolbar.add(new ToolbarToggleButton(Actions.TOGGLE_MESSAGES_ACTION));
        panel.add(toolbar);
        return panel;
    }

    private static JPanel createPlaybackToolbarPanel() {
        var panel = createToolbarPanel(LEFT_BORDER);
        panel.add(new PlaybackToolbar());
        return panel;
    }
}
