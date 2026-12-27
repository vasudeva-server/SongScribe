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
import songscribe.ui.component.toolbar.Toolbar;

public class ToolbarButton extends JButton {

    public ToolbarButton(UIAction action) {
        this(action, Toolbar.BUTTON_DIMENSION);
    }

    protected ToolbarButton(UIAction action, Dimension size) {
        super(action);
        Toolbar.initButton(this, size);
    }

    @Override
    protected void configurePropertiesFromAction(Action a) {
        if (a instanceof UIAction uiAction) {
            uiAction.configureButton(this);
        } else {
            super.configurePropertiesFromAction(a);
        }
    }

    @Override
    protected void actionPropertyChanged(Action action, String propertyName) {
        super.actionPropertyChanged(action, propertyName);

        if (action instanceof UIAction uiAction) {
            uiAction.buttonDidFollow(this, propertyName);
        }
    }
}
