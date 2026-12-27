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

package songscribe.ui;

import java.awt.event.ActionEvent;
import javax.swing.AbstractAction;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

/**
 * A keystroke and the action that it runs on a component.
 *
 * @param actionKey names the action in the component's action map, where a later binding
 *                  under the same key replaces the action for every keystroke bound to it
 */
public record ComponentKeyBinding(Scope scope, KeyStroke keyStroke, Object actionKey, Action action) {

    /** Where the focus must be for the keystroke to reach the component. */
    public enum Scope {
        FOCUSED(JComponent.WHEN_FOCUSED),
        IN_FOCUSED_WINDOW(JComponent.WHEN_IN_FOCUSED_WINDOW);

        private final int condition;

        Scope(int condition) {
            this.condition = condition;
        }
    }

    public static ComponentKeyBinding running(Scope scope, KeyStroke keyStroke, Object actionKey, Runnable handler) {
        return new ComponentKeyBinding(scope, keyStroke, actionKey, new AbstractAction() {
            @Override
            public void actionPerformed(ActionEvent e) {
                handler.run();
            }
        });
    }

    public void bindTo(JComponent component) {
        component.getInputMap(scope.condition).put(keyStroke, actionKey);
        component.getActionMap().put(actionKey, action);
    }

    public void unbindFrom(JComponent component) {
        component.getInputMap(scope.condition).remove(keyStroke);
        component.getActionMap().remove(actionKey);
    }
}
