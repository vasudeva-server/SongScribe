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

import java.awt.event.KeyEvent;
import javax.swing.Action;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class ComponentKeyBindingTest extends UnitTest {

    // A text area's look and feel binds Enter, so the test can see that binding give way and return.
    private static final KeyStroke ENTER = KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0);

    private static final KeyStroke OTHER = KeyStroke.getKeyStroke(KeyEvent.VK_F5, 0);

    private static final String ACTION_KEY = "binding-test";

    @Test
    void testBindingTakesOverTheKeystrokeAndSharesItsActionWithTheOtherKeystrokesOfTheKey() {
        var textArea = new JTextArea();
        var first = binding(OTHER);
        var second = binding(ENTER);

        first.bindTo(textArea);
        second.bindTo(textArea);

        assertThat(actionRunBy(textArea, ENTER)).isSameAs(second.action());
        assertThat(actionRunBy(textArea, OTHER)).isSameAs(second.action());
    }

    @Test
    void testUnbindingRestoresTheLookAndFeelBindingAndStopsTheOtherKeystrokesOfTheKey() {
        var textArea = new JTextArea();
        var lookAndFeelKey = textArea.getInputMap().get(ENTER);
        var enter = binding(ENTER);
        binding(OTHER).bindTo(textArea);
        enter.bindTo(textArea);

        enter.unbindFrom(textArea);

        assertThat(textArea.getInputMap().get(ENTER)).isEqualTo(lookAndFeelKey);
        assertThat(actionRunBy(textArea, OTHER)).isNull();
    }

    @Test
    void testUnbindingAKeystrokeThatWasNeverBoundChangesNothing() {
        var textArea = new JTextArea();
        var lookAndFeelAction = actionRunBy(textArea, ENTER);

        binding(ENTER).unbindFrom(textArea);

        assertThat(actionRunBy(textArea, ENTER)).isSameAs(lookAndFeelAction);
    }

    private static ComponentKeyBinding binding(KeyStroke keyStroke) {
        return ComponentKeyBinding.running(ComponentKeyBinding.Scope.FOCUSED, keyStroke, ACTION_KEY, () -> {});
    }

    private static Action actionRunBy(JTextArea textArea, KeyStroke keyStroke) {
        return textArea.getActionMap().get(textArea.getInputMap().get(keyStroke));
    }
}
