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
import javax.swing.Action;
import javax.swing.JButton;

import songscribe.ui.action.UIAction;

/** A push button that shows a {@link UIAction} as a toolbar button. */
public final class ToolbarButton extends JButton {

    public ToolbarButton(UIAction action) {
        this(action, Toolbar.BUTTON_DIMENSION);
    }

    ToolbarButton(UIAction action, Dimension size) {
        super(action);
        Toolbar.showAsToolbarButtonOfSize(this, size);
    }

    @Override
    protected void configurePropertiesFromAction(Action a) {
        ((UIAction) a).configureButton(this);
    }

    @Override
    protected void actionPropertyChanged(Action action, String propertyName) {
        super.actionPropertyChanged(action, propertyName);
        ((UIAction) action).showPropertyChange(this, propertyName);
    }
}
