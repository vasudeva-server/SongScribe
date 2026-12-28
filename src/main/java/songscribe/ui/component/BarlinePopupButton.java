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

import java.util.ArrayList;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import songscribe.Strings;
import songscribe.ui.ToolTip;
import songscribe.ui.action.Actions;
import songscribe.ui.action.SelectableUIAction;
import songscribe.util.GraphicUtils;

/**
 * The toolbar button that drops out a panel of the barline actions.
 */
public final class BarlinePopupButton extends BasePopupButton {

    private static final String ICON = "barlines.svg";
    private static final int ICON_SIZE_VIEW_PX = 30;

    private static final int POPUP_GAP_VIEW_PX = 2;
    private static final String POPUP_BORDER_CORNER_RADIUS_KEY = "Popup.borderCornerRadius";
    private static final int POPUP_BORDER_CORNER_RADIUS_VIEW_PX = 8;

    private static final int TOOLBAR_PADDING_X_VIEW_PX = 6;
    private static final int TOOLBAR_PADDING_Y_VIEW_PX = 8;

    private final JComponent anchor;

    private final Toolbar toolbar;

    /**
     * @param anchor the popup opens below this component. Pass one that holds the toolbars beside
     *     the button, or the popup can overlap them
     */
    public BarlinePopupButton(Actions actions, JComponent anchor) {
        var hostedActions = barlinesThenFinal(actions);
        super(
            hostedActions,
            ToolTip.of(new ToolTip.Section(
                Strings.get(Strings.TOOLTIP_BARLINES_TITLE), Strings.get(Strings.TOOLTIP_BARLINES))),
            () -> hostedActions.stream().anyMatch(SelectableUIAction::isSelected)
        );
        this.anchor = anchor;
        setIcon(GraphicUtils.getScaledThemedSVGIcon(ICON, ICON_SIZE_VIEW_PX));

        toolbar = new Toolbar();

        for (var action : hostedActions) {
            var button = new ToolbarToggleButton(action);
            button.addActionListener(_ -> popup().setVisible(false));
            toolbar.add(button);
        }

        var popup = popup();
        popup.putClientProperty(POPUP_BORDER_CORNER_RADIUS_KEY, POPUP_BORDER_CORNER_RADIUS_VIEW_PX);
        popup.add(toolbar);
        restylePopupWith(this::updatePopupUI);
    }

    private static List<SelectableUIAction> barlinesThenFinal(Actions actions) {
        var barlines = new ArrayList<SelectableUIAction>(actions.barlineActions);
        barlines.add(actions.finalDoubleBarlineAction);

        return List.copyOf(barlines);
    }

    private void updatePopupUI() {
        var popup = popup();
        popup.setBackground(toolbar.getBackground());

        // A popup border inset is painted by the popup, not the toolbar, so it shows up as a band
        // in the menu background around the toolbar. Zeroing it lets the opaque toolbar paint the
        // whole panel; the rounded corners are native window chrome, so they survive.
        popup.setBorder(BorderFactory.createEmptyBorder());
        toolbar.setBorder(
            BorderFactory.createEmptyBorder(
                TOOLBAR_PADDING_Y_VIEW_PX,
                TOOLBAR_PADDING_X_VIEW_PX,
                TOOLBAR_PADDING_Y_VIEW_PX,
                TOOLBAR_PADDING_X_VIEW_PX
            )
        );
    }

    @Override
    protected int popupX() {
        return (getWidth() - popup().getPreferredSize().width) / 2;
    }

    @Override
    protected int popupY() {
        return SwingUtilities.convertPoint(anchor, 0, anchor.getHeight(), this).y + POPUP_GAP_VIEW_PX;
    }
}
