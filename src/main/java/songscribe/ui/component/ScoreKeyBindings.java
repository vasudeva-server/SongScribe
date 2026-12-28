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

import java.util.LinkedHashMap;
import java.util.Map;
import javax.swing.Action;
import javax.swing.JComponent;
import javax.swing.KeyStroke;

import songscribe.message.notification.TextEditingDidChangeNotification.TextEditing;
import songscribe.ui.ComponentKeyBinding;

/** The keystrokes that the focused score binds. They are off while text is edited. */
final class ScoreKeyBindings {

    private static final String DISABLED_KEY_BINDING = "none";

    private final JComponent component;

    private final Map<KeyStroke, Object> actionKeys = new LinkedHashMap<>();

    ScoreKeyBindings(JComponent component) {
        this.component = component;
    }

    void register(KeyStroke keyStroke, Action action) {
        var actionKey = new Object();
        actionKeys.put(keyStroke, actionKey);
        new ComponentKeyBinding(ComponentKeyBinding.Scope.FOCUSED, keyStroke, actionKey, action).bindTo(component);
    }

    void textEditingDidChange(TextEditing textEditing) {
        var inputMap = component.getInputMap(JComponent.WHEN_FOCUSED);

        if (textEditing == TextEditing.ENDED) {
            actionKeys.forEach(inputMap::put);
        } else {
            actionKeys.keySet().forEach(keyStroke -> inputMap.put(keyStroke, DISABLED_KEY_BINDING));
        }
    }
}
