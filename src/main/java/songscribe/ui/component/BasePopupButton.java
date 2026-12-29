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

import java.awt.Point;
import java.util.List;
import java.util.function.BooleanSupplier;
import javax.swing.JPopupMenu;
import javax.swing.JToggleButton;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import songscribe.ui.ToolTip;
import songscribe.ui.action.UIAction;

/**
 * A button that shows a popup when clicked, and hides it when clicked while it is visible. The
 * button is selected while its popup is open, and otherwise only if the {@code selectedAtRest}
 * argument of its constructor answers true.
 */
public abstract class BasePopupButton extends JToggleButton {

    private final AttachedPopup attachedPopup;

    private final List<UIAction> actions;

    private final BooleanSupplier selectedAtRest;

    /**
     * @param actions the actions of the popup. The button is enabled while one of them is enabled
     * @param selectedAtRest whether the button is selected while its popup is closed. It is asked
     *     again only when one of the actions changes or the popup opens or closes, so it must
     *     depend on the actions alone.
     */
    protected BasePopupButton(
        List<? extends UIAction> actions, ToolTip toolTip, BooleanSupplier selectedAtRest
    ) {
        this.actions = List.copyOf(actions);
        this.selectedAtRest = selectedAtRest;
        Toolbar.showAsToolbarButtonOfSize(this, Toolbar.BUTTON_DIMENSION);
        setToolTipText(toolTip.html());
        attachedPopup = new AttachedPopup(this, () -> new Point(popupX(), popupY()));
        addActionListener(_ -> handleClick());
        popup().addPopupMenuListener(new OpeningListener());

        // AbstractAction fires an "enabled" property change on every change, so this catches
        // every reason an action can go dead, not just a selection change. The property name is
        // deliberately not filtered: the derivation is a pure recomputation, so a stray extra
        // call is harmless.
        for (var action : this.actions) {
            action.addPropertyChangeListener(_ -> refreshFromActions());
        }

        refreshFromActions();
    }

    protected final JPopupMenu popup() {
        return attachedPopup.menu();
    }

    /**
     * A new theme resets the look of the popup, so {@code restyling} runs now and after each theme
     * change. A second call replaces the first.
     */
    protected final void restylePopupWith(Runnable restyling) {
        attachedPopup.restyleWith(restyling);
    }

    /**
     * @return the left edge of the popup, in the coordinates of this button. It is asked at each
     *     opening
     */
    protected int popupX() {
        return Toolbar.faceLeftViewPx(this);
    }

    /**
     * @return the top edge of the popup, in the coordinates of this button. It is asked at each
     *     opening
     */
    protected int popupY() {
        return getHeight();
    }

    /** Runs before each opening of the popup. */
    protected void popupWillOpen() {
    }

    private void refreshFromActions() {
        setEnabled(actions.stream().anyMatch(UIAction::isEnabled));
        refreshSelected(popup().isVisible());
    }

    private void refreshSelected(boolean isOpen) {
        setSelected(isOpen || selectedAtRest.getAsBoolean());
    }

    private void handleClick() {
        attachedPopup.click();
        refreshSelected(popup().isVisible());
    }

    private final class OpeningListener implements PopupMenuListener {

        @Override
        public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
            popupWillOpen();
        }

        @Override
        public void popupMenuCanceled(PopupMenuEvent e) {
        }

        @Override
        public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
            // The popup still reports itself visible here.
            refreshSelected(false);
        }
    }
}
