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

import java.awt.Dimension;
import java.awt.FlowLayout;
import java.util.HashMap;
import java.util.Map;
import javax.swing.Action;
import javax.swing.ButtonGroup;
import javax.swing.JButton;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JPanel;
import javax.swing.JPopupMenu;
import javax.swing.JSlider;

import com.formdev.flatlaf.FlatClientProperties;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.ZoomController;
import songscribe.ui.ZoomStop;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.util.UIUtils;

/** Status-bar cluster of zoom controls. */
public final class ZoomStatusBarPanel extends JPanel {

    private static final int BUTTON_SIZE_VIEW_PX = 24;
    private static final Dimension BUTTON_DIMENSION = new Dimension(BUTTON_SIZE_VIEW_PX, BUTTON_SIZE_VIEW_PX);

    private static final int CONTROL_GAP_VIEW_PX = 2;

    private static final String DROP_DOWN_ARROW = " ▾";

    private final JButton percentButton = new JButton();
    private final JPopupMenu percentMenu = new JPopupMenu();

    private final Map<ZoomPercent, JCheckBoxMenuItem> stopItems = new HashMap<>();

    // A click reverses the mark of an ungrouped check box item, even when the zoom does not change
    // and so nothing sets the mark again. A group does not let a click clear its selected item.
    private final ButtonGroup stopGroup = new ButtonGroup();

    private final JSlider zoomSlider = new JSlider(
        ZoomPercent.MIN.value(),
        ZoomPercent.MAX.value(),
        ZoomController.DEFAULT_ZOOM_PERCENT.value()
    );

    // The effect that keeps this panel current. Never disposed: the status bar lives for
    // the process, so there is no retirement to release it at.
    private final Bindings bindings = new Bindings();

    public ZoomStatusBarPanel(ScoreView scoreView) {
        super(new FlowLayout(FlowLayout.LEADING, CONTROL_GAP_VIEW_PX, 0));
        setOpaque(false);

        add(new ZoomButton(Actions.ZOOM_OUT_ACTION));

        zoomSlider.setFocusable(false);
        zoomSlider.setOpaque(false);
        zoomSlider.addChangeListener(_ ->
            ZoomController.setZoomPercent(scoreView, new ZoomPercent(zoomSlider.getValue()))
        );
        add(zoomSlider);

        add(new ZoomButton(Actions.ZOOM_IN_ACTION));

        buildPercentMenu(scoreView);
        percentButton.setName(ComponentNames.ZOOM_PERCENT_BUTTON);
        percentButton.setFocusable(false);
        percentButton.putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        percentButton.addActionListener(event -> percentMenu.show(percentButton, 0, percentButton.getHeight()));
        add(percentButton);

        bindings.bind(this::updateState, scoreView.zoomPercent());
    }

    private void buildPercentMenu(ScoreView scoreView) {
        for (var stop : ZoomStop.values()) {
            var stopPercent = stop.getPercent();
            var item = new JCheckBoxMenuItem(Strings.get(Strings.STATUS_ZOOM_PERCENT, stopPercent.value()));
            item.addActionListener(event -> ZoomController.setZoomPercent(scoreView, stopPercent));

            // Advertise the stop's shortcut where the stop itself is chosen. The keystroke
            // is bound on the root pane by the action, not by this item.
            Actions.ZOOM_STOP_ACTIONS.stream()
                .filter(action -> action.getZoomStop() == stop)
                .findFirst()
                .ifPresent(action -> item.setAccelerator(action.getAccelerator()));

            stopItems.put(stopPercent, item);
            stopGroup.add(item);
            percentMenu.add(item);
        }
    }

    private void updateState(ZoomPercent currentPercent) {
        percentButton.setText(Strings.get(Strings.STATUS_ZOOM_PERCENT, currentPercent.value()) + DROP_DOWN_ARROW);
        zoomSlider.setValue(currentPercent.value());
        var currentItem = stopItems.get(currentPercent);

        if (currentItem == null) {
            // A group ignores setSelected(false) on its selected item.
            stopGroup.clearSelection();
        } else {
            currentItem.setSelected(true);
        }
    }

    private static final class ZoomButton extends JButton {

        ZoomButton(UIAction action) {
            super(action);
            UIUtils.initToolbarButton(this, BUTTON_DIMENSION);
            putClientProperty(FlatClientProperties.BUTTON_TYPE, FlatClientProperties.BUTTON_TYPE_TOOLBAR_BUTTON);
        }

        @Override
        protected void configurePropertiesFromAction(Action action) {
            if (action instanceof UIAction uiAction) {
                UIUtils.configureButtonFromAction(this, uiAction);
            } else {
                super.configurePropertiesFromAction(action);
            }
        }

        @Override
        protected void actionPropertyChanged(Action action, String propertyName) {
            super.actionPropertyChanged(action, propertyName);

            if (action instanceof UIAction uiAction) {
                UIUtils.handleActionPropertyChange(this, uiAction, propertyName);
            }
        }
    }
}
