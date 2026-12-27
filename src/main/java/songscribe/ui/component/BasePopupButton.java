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
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.util.List;
import javax.swing.JPopupMenu;
import javax.swing.event.PopupMenuEvent;
import javax.swing.event.PopupMenuListener;

import songscribe.message.MessageCenter;
import songscribe.message.notification.MenuWillOpenNotification;
import songscribe.ui.ToolTip;
import songscribe.ui.action.UIAction;

/**
 * A button that when clicked is selected and displays a popup. If the button is clicked while the
 * popup is visible, the popup is hidden. The button is deselected whenever the popup is hidden.
 */
public class BasePopupButton
    extends ToolbarToggleButton
    implements ActionListener, PopupMenuListener {

    private final AttachedPopup attachedPopup;

    private final List<UIAction> actions;

    protected BasePopupButton(List<? extends UIAction> actions, ToolTip toolTip) {
        this.actions = List.copyOf(actions);
        setToolTipText(toolTip.html());
        attachedPopup = new AttachedPopup(this, () -> new Point(popupX(), popupY()));
        addActionListener(this);
        popup().addPopupMenuListener(this);

        // AbstractAction fires an "enabled" property change on every change, so this catches
        // every reason an action can go dead, not just a selection change. The property name is
        // deliberately not filtered: the derivation is a pure recomputation, so a stray extra
        // call is harmless.
        for (var action : this.actions) {
            action.addPropertyChangeListener(event -> refreshFromActions());
        }

        setEnabledFromActions();
    }

    protected final JPopupMenu popup() {
        return attachedPopup.menu();
    }

    /** See {@link AttachedPopup#restyleWith}. */
    protected final void restylePopupWith(Runnable restyling) {
        attachedPopup.restyleWith(restyling);
    }

    protected int popupX() {
        return getParent().getInsets().left;
    }

    protected int popupY() {
        return getHeight();
    }

    /** Can run more than once for one closing, so an override must be a pure recomputation. */
    protected void popupDidClose() {
        setSelected(false);
    }

    /**
     * Private so the constructor can call it: an overridable method would run against a subclass
     * whose fields are not yet assigned.
     */
    private void setEnabledFromActions() {
        setEnabled(actions.stream().anyMatch(UIAction::isEnabled));
    }

    /**
     * Subclasses override this to derive further state, calling {@code super} first. It must stay
     * a pure recomputation: a single selection change fires a burst of property events.
     */
    protected void refreshFromActions() {
        setEnabledFromActions();
    }

    @Override
    public void actionPerformed(ActionEvent e) {
        attachedPopup.click();

        if (!popup().isVisible()) {
            // The click has just toggled the selected state of this button.
            popupDidClose();
        }
    }

    @Override
    public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
        MessageCenter.post(new MenuWillOpenNotification(popup()));
    }

    @Override
    public void popupMenuCanceled(PopupMenuEvent e) {
    }

    @Override
    public void popupMenuWillBecomeInvisible(PopupMenuEvent e) {
        popupDidClose();
    }
}
