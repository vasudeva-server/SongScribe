/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.component;

import java.awt.KeyboardFocusManager;
import java.awt.event.ComponentAdapter;
import java.awt.event.ComponentEvent;
import java.awt.event.MouseAdapter;
import java.awt.event.MouseEvent;
import javax.swing.JSplitPane;
import javax.swing.SwingUtilities;
import javax.swing.plaf.basic.BasicSplitPaneUI;

import songscribe.binding.ObservableValue;
import songscribe.binding.ValueProperty;
import songscribe.message.MessageCenter;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;

/**
 * The score beside the Messages panel, which can be shown and hidden. The panel shows at the width
 * that the user last gave it, also after a change of the theme.
 *
 * <p>EDT only.
 */
public final class MessagesSplit {

    private final ScoreView scoreView;
    private final ReportPanel reportPanel;
    private final JSplitPane splitPane = new JSplitPane(JSplitPane.HORIZONTAL_SPLIT);

    private final int messagesDividerSize;

    private final ValueProperty<Boolean> panelShown = new ValueProperty<>(false);

    MessagesSplit(ScoreView scoreView, MessageCenter messageCenter) {
        this.scoreView = scoreView;
        reportPanel = new ReportPanel(this, scoreView, messageCenter);
        splitPane.setLeftComponent(scoreView.getScrollPane());
        splitPane.setRightComponent(reportPanel);

        // A window resize goes entirely to the score, so the panel keeps its width.
        splitPane.setResizeWeight(1);
        messagesDividerSize = splitPane.getDividerSize();

        // A theme change installs a new UI, and with it a new divider.
        installDividerReleaseListener();
        splitPane.addPropertyChangeListener("UI", _ -> installDividerReleaseListener());

        applyMessagesPanelVisible(false);
    }

    JSplitPane splitPane() {
        return splitPane;
    }

    public ObservableValue<Boolean> panelShown() {
        return panelShown;
    }

    public ObservableValue<ReportStatus> status() {
        return reportPanel.status();
    }

    /** Leaves keyboard focus where it is. */
    public void showMessagesPanel() {
        if (reportPanel.isVisible()) {
            return;
        }

        applyMessagesPanelVisible(true);
    }

    /** Keyboard focus stays where it is, or moves to the score when the panel holds it. */
    public void hideMessagesPanel() {
        if (!reportPanel.isVisible()) {
            return;
        }

        // A hidden component gives its focus to the next one in the traversal order, which is not
        // always the score.
        var focusOwner = KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner();
        var panelHadFocus = focusOwner != null && SwingUtilities.isDescendingFrom(focusOwner, reportPanel);

        applyMessagesPanelVisible(false);

        if (panelHadFocus) {
            scoreView.requestFocusInWindow();
        }
    }

    public boolean isMessagesPanelVisible() {
        return reportPanel.isVisible();
    }

    /**
     * The width is saved on release, not on each divider move: every preference write saves the
     * whole file.
     */
    private void installDividerReleaseListener() {
        var ui = (BasicSplitPaneUI) splitPane.getUI();

        ui.getDivider().addMouseListener(new MouseAdapter() {
            @Override
            public void mouseReleased(MouseEvent e) {
                if (reportPanel.isVisible()) {
                    Prefs.put(
                        PrefsKey.MESSAGES_PANEL_WIDTH,
                        messagesPanelRight() - splitPane.getDividerLocation()
                    );
                }
            }
        });
    }

    private void applyMessagesPanelVisible(boolean visible) {
        reportPanel.setVisible(visible);
        panelShown.set(visible);
        splitPane.setDividerSize(visible ? messagesDividerSize : 0);

        if (visible) {
            placeDividerAtSavedWidth();
        }
    }

    private void placeDividerAtSavedWidth() {
        if (splitPane.getWidth() <= 0) {
            splitPane.addComponentListener(new ComponentAdapter() {
                @Override
                public void componentResized(ComponentEvent e) {
                    splitPane.removeComponentListener(this);
                    placeDividerAtSavedWidth();
                }
            });
            return;
        }

        var panelWidth = Prefs.get(PrefsKey.MESSAGES_PANEL_WIDTH);
        splitPane.setDividerLocation(Math.max(0, messagesPanelRight() - panelWidth));
    }

    private int messagesPanelRight() {
        return splitPane.getWidth()
            - splitPane.getInsets().right
            - splitPane.getDividerSize();
    }
}
