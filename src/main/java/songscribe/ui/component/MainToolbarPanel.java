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

import java.awt.BorderLayout;
import java.awt.FlowLayout;
import java.util.ArrayList;
import java.util.List;
import java.util.Set;
import javax.swing.Box;
import javax.swing.JComponent;
import javax.swing.JPanel;

import songscribe.message.MessageCenter;
import songscribe.ui.FlatLafKey;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.ThemeAwareMatteBorder.Side;
import songscribe.ui.playback.PlaybackActions;

/**
 * The main toolbar panel for the application.
 */
public final class MainToolbarPanel extends ToolbarSurfacePanel {

    private static final int MIN_GAP_BEFORE_PLAYBACK_VIEW_PX = 40;

    public MainToolbarPanel(Actions actions, PlaybackActions playbackActions, MessageCenter messageCenter) {
        super(new BorderLayout());
        // The line below the toolbar belongs to the toolbar, so it runs across the window above
        // both the score and the Messages panel.
        setBorder(new ThemeAwareMatteBorder(Set.of(Side.TOP, Side.BOTTOM), FlatLafKey.TOOLBAR_SEPARATOR_COLOR));
        var toolsPanel = createRowPanel();
        toolsPanel.add(createUnseparatedToolbarPanel(createModeToolbar(actions, messageCenter)));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), createDurationToolbar(actions)));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), createDotRestToolbar(actions)));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), createAccidentalToolbar(actions)));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), createArticulationToolbar(actions)));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), createModifyNoteToolbar(actions)));
        toolsPanel.add(createToolbarPanel(Set.of(Side.RIGHT), createRepeatAndBarlineToolbar(actions, this)));
        toolsPanel.add(createUnseparatedToolbarPanel(createAnnotationAndMessagesToolbar(actions)));
        add(toolsPanel, BorderLayout.WEST);

        add(Box.createHorizontalStrut(MIN_GAP_BEFORE_PLAYBACK_VIEW_PX), BorderLayout.CENTER);

        add(createToolbarPanel(Set.of(Side.LEFT), createPlaybackToolbar(playbackActions)), BorderLayout.EAST);
    }

    private static JPanel createRowPanel() {
        return new JPanel(new FlowLayout(FlowLayout.LEFT, 0, 0));
    }

    private static JPanel createUnseparatedToolbarPanel(Toolbar toolbar) {
        var panel = createRowPanel();
        panel.add(toolbar);
        return panel;
    }

    private static JPanel createToolbarPanel(Set<Side> separatedSides, Toolbar toolbar) {
        var panel = createUnseparatedToolbarPanel(toolbar);
        panel.setBorder(new ThemeAwareMatteBorder(separatedSides, FlatLafKey.TOOLBAR_SEPARATOR_COLOR));
        return panel;
    }

    private static List<ToolbarToggleButton> toggleButtonsOf(List<? extends UIAction> actions) {
        return actions.stream().map(ToolbarToggleButton::new).toList();
    }

    private static Toolbar toolbarOf(JComponent... buttons) {
        return toolbarOf(List.of(buttons));
    }

    private static Toolbar toolbarOf(List<? extends JComponent> buttons) {
        var toolbar = new Toolbar();

        for (var button : buttons) {
            toolbar.add(button);
        }

        return toolbar;
    }

    private static Toolbar createModeToolbar(Actions actions, MessageCenter messageCenter) {
        return toolbarOf(new ModeCycleButton(actions, messageCenter));
    }

    private static Toolbar createDurationToolbar(Actions actions) {
        return toolbarOf(toggleButtonsOf(actions.durationActionGroup.getActions()));
    }

    private static Toolbar createDotRestToolbar(Actions actions) {
        return toolbarOf(
            new ToolbarToggleButton(actions.dotAction),
            new ToolbarToggleButton(actions.restAction)
        );
    }

    private static Toolbar createAccidentalToolbar(Actions actions) {
        return toolbarOf(
            new ToolbarToggleButton(actions.doubleFlatAction),
            new ToolbarToggleButton(actions.flatAction),
            new ToolbarToggleButton(actions.naturalAction),
            new ToolbarToggleButton(actions.sharpAction)
        );
    }

    private static Toolbar createArticulationToolbar(Actions actions) {
        return toolbarOf(
            new ToolbarToggleButton(actions.accentAction),
            new ToolbarToggleButton(actions.staccatoAction)
        );
    }

    private static Toolbar createModifyNoteToolbar(Actions actions) {
        return toolbarOf(
            new ToolbarButton(actions.glissandoAction),
            new ToolbarButton(actions.fallAction),
            new ToolbarButton(actions.toggleBeamAction),
            new ToolbarButton(actions.toggleTieAction),
            new TupletPopupButton(actions),
            new ToolbarButton(actions.flipStemDirectionAction),
            new ToolbarButton(actions.editLyricAction)
        );
    }

    private static Toolbar createRepeatAndBarlineToolbar(Actions actions, JComponent popupAnchor) {
        var buttons = new ArrayList<JComponent>(toggleButtonsOf(actions.repeatActions));
        buttons.add(new BarlinePopupButton(actions, popupAnchor));

        return toolbarOf(buttons);
    }

    private static Toolbar createAnnotationAndMessagesToolbar(Actions actions) {
        return toolbarOf(
            new StaffAnnotationPopupButton(actions.staffAnnotationActions),
            new ToolbarToggleButton(actions.toggleMessagesAction)
        );
    }

    private static Toolbar createPlaybackToolbar(PlaybackActions actions) {
        return toolbarOf(
            new ToolbarButton(actions.rewind()),
            new ToolbarButton(actions.playStop()),
            new ToolbarToggleButton(actions.playWithRepeats()),
            new ToolbarToggleButton(actions.loopPlayback())
        );
    }
}
