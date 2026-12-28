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

import java.awt.Container;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.ui.ToolTip;
import songscribe.ui.action.SelectableUIAction;
import songscribe.ui.component.toolbar.MainToolbarPanel;
import songscribe.ui.component.toolbar.Toolbar;

/**
 * A popup button whose panel is a toolbar of {@link StickyToggleButton}s, one per action.
 */
public class PopupToolbarButton extends BasePopupButton {

    static final int POPUP_GAP_VIEW_PX = 2;
    private static final String POPUP_BORDER_CORNER_RADIUS_KEY = "Popup.borderCornerRadius";
    private static final int POPUP_BORDER_CORNER_RADIUS_VIEW_PX = 8;

    /**
     * The toolbar carries all the padding: the popup's own border is zeroed.
     */
    static final int TOOLBAR_PADDING_X_VIEW_PX = 6;
    static final int TOOLBAR_PADDING_Y_VIEW_PX = 8;

    private final List<SelectableUIAction> actions;

    private final Toolbar toolbar;

    public PopupToolbarButton(ToolTip toolTip, List<? extends SelectableUIAction> actions) {
        // One list, shared with the superclass. The superclass registers listeners that call
        // refreshFromActions(), which this class overrides to read this field — so the field has
        // to be assigned before any other statement can run, not merely before the first listener
        // happens to fire.
        var hostedActions = List.<SelectableUIAction>copyOf(actions);
        super(hostedActions, toolTip);
        this.actions = hostedActions;

        toolbar = new Toolbar();

        for (var action : this.actions) {
            var button = new StickyToggleButton(action);

            // StickyToggleButton registers its own ActionListener in its constructor, so the
            // action performs first and the popup hides second.
            button.addActionListener(event -> popup().setVisible(false));
            toolbar.add(button);
        }

        var popup = popup();
        popup.putClientProperty(POPUP_BORDER_CORNER_RADIUS_KEY, POPUP_BORDER_CORNER_RADIUS_VIEW_PX);
        popup.add(toolbar);
        restylePopupWith(this::updatePopupUI);
        refreshFromActions();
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
    protected void refreshFromActions() {
        super.refreshFromActions();
        setSelected(actions.stream().anyMatch(SelectableUIAction::isSelected));
    }

    @Override
    protected void popupDidClose() {
        refreshFromActions();
    }

    @Override
    protected int popupX() {
        return (getWidth() - popup().getPreferredSize().width) / 2;
    }

    /**
     * The popup clears the entire toolbar panel, so it never overlaps the toolbars beside it.
     * Null when the button has no toolbar panel above it.
     */
    @Nullable Container popupAnchor() {
        return SwingUtilities.getAncestorOfClass(MainToolbarPanel.class, this);
    }

    @Override
    protected int popupY() {
        var panel = popupAnchor();

        if (panel == null) {
            return getHeight() + POPUP_GAP_VIEW_PX;
        }

        return SwingUtilities.convertPoint(panel, 0, panel.getHeight(), this).y + POPUP_GAP_VIEW_PX;
    }
}
