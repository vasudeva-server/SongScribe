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
import java.util.Set;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JPanel;

import songscribe.ui.FlatLafKey;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.action.Actions;
import songscribe.ui.component.ModeCycleButton;
import songscribe.ui.component.StaffAnnotationPopupButton;
import songscribe.ui.component.ThemeAwareMatteBorder;
import songscribe.ui.component.ThemeAwareMatteBorder.Side;
import songscribe.ui.component.ToolbarToggleButton;
import songscribe.ui.playback.PlaybackActions;

/**
 * The main toolbar panel for the application.
 */
public final class MainToolbarPanel extends JPanel {

    private static final int TOOLBAR_MARGIN = 40;

    public MainToolbarPanel(
        MusicEditOperations operations, Actions actions, PlaybackActions playbackActions
    ) {
        setLayout(new BorderLayout());
        // The line below the toolbar belongs to the toolbar, so it runs across the window above
        // both the score and the Messages panel.
        setBorder(new ThemeAwareMatteBorder(Set.of(Side.TOP, Side.BOTTOM), FlatLafKey.TOOLBAR_SEPARATOR_COLOR));
        var toolsPanel = createRowPanel();
        toolsPanel.add(createModeToolbarPanel(actions));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), new DurationToolbar(actions.durationActionGroup)));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), new DotRestToolbar(actions)));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), new AccidentalToolbar(actions)));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), new ArticulationToolbar(actions)));
        var modifyNoteToolbar = new ModifyNoteToolbar(operations, actions);
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), modifyNoteToolbar));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), new BarlineToolbar(actions)));
        toolsPanel.add(createStaffAnnotationToolbarPanel(actions));
        add(toolsPanel, BorderLayout.WEST);

        add(Box.createHorizontalStrut(TOOLBAR_MARGIN), BorderLayout.CENTER);

        add(createToolbarPanel(Set.of(Side.LEFT), new PlaybackToolbar(playbackActions)), BorderLayout.EAST);
    }

    @Override
    public void updateUI() {
        super.updateUI();
        setBackground(FlatLafKey.TOOLBAR_BACKGROUND.get());
    }

    private static JPanel createRowPanel() {
        return new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    }

    private static JPanel createUnseparatedToolbarPanel(JComponent toolbar) {
        var panel = createRowPanel();
        panel.add(toolbar);
        return panel;
    }

    private static JPanel createToolbarPanel(Set<Side> separatedSides, JComponent toolbar) {
        var panel = createUnseparatedToolbarPanel(toolbar);
        panel.setBorder(new ThemeAwareMatteBorder(separatedSides, FlatLafKey.TOOLBAR_SEPARATOR_COLOR));
        return panel;
    }

    private static JPanel createModeToolbarPanel(Actions actions) {
        var toolbar = new Toolbar();
        toolbar.add(new ModeCycleButton(actions));
        return createUnseparatedToolbarPanel(toolbar);
    }

    private static JPanel createStaffAnnotationToolbarPanel(Actions actions) {
        var toolbar = new Toolbar();
        toolbar.add(new StaffAnnotationPopupButton(actions.staffAnnotationActions));
        toolbar.add(new ToolbarToggleButton(actions.toggleMessagesAction));
        return createUnseparatedToolbarPanel(toolbar);
    }
}
