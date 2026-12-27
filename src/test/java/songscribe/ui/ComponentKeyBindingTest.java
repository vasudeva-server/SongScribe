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
import javax.swing.JComponent;
import javax.swing.JTextArea;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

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
        assertThat(lookAndFeelKey).isNotNull();
        var enter = binding(ENTER);
        binding(OTHER).bindTo(textArea);
        enter.bindTo(textArea);

        enter.unbindFrom(textArea);

        assertThat(textArea.getInputMap().get(ENTER)).isEqualTo(lookAndFeelKey);
        assertThat(actionRunBy(textArea, OTHER)).isNull();
    }

    @Test
    void testUnbindingAKeystrokeThatWasNeverBoundLeavesItsLookAndFeelBinding() {
        var textArea = new JTextArea();
        var lookAndFeelAction = actionRunBy(textArea, ENTER);
        assertThat(lookAndFeelAction).isNotNull();

        binding(ENTER).unbindFrom(textArea);

        assertThat(actionRunBy(textArea, ENTER)).isSameAs(lookAndFeelAction);
    }

    @ParameterizedTest
    @EnumSource(ComponentKeyBinding.Scope.class)
    void testBindingAndUnbindingActOnlyOnTheInputMapOfTheScope(ComponentKeyBinding.Scope scope) {
        var textArea = new JTextArea();
        var binding = binding(scope, OTHER);

        binding.bindTo(textArea);

        var inputMap = textArea.getInputMap(conditionOf(scope));
        assertThat(textArea.getActionMap().get(inputMap.get(OTHER))).isSameAs(binding.action());

        for (var otherScope : ComponentKeyBinding.Scope.values()) {

            if (otherScope != scope) {
                assertThat(textArea.getInputMap(conditionOf(otherScope)).get(OTHER)).isNull();
            }
        }

        binding.unbindFrom(textArea);

        assertThat(inputMap.get(OTHER)).isNull();
    }

    private static int conditionOf(ComponentKeyBinding.Scope scope) {
        return switch (scope) {
            case FOCUSED -> JComponent.WHEN_FOCUSED;
            case IN_FOCUSED_WINDOW -> JComponent.WHEN_IN_FOCUSED_WINDOW;
        };
    }

    private static ComponentKeyBinding binding(KeyStroke keyStroke) {
        return binding(ComponentKeyBinding.Scope.FOCUSED, keyStroke);
    }

    private static ComponentKeyBinding binding(ComponentKeyBinding.Scope scope, KeyStroke keyStroke) {
        return ComponentKeyBinding.running(scope, keyStroke, ACTION_KEY, () -> {});
    }

    private static Action actionRunBy(JTextArea textArea, KeyStroke keyStroke) {
        return textArea.getActionMap().get(textArea.getInputMap().get(keyStroke));
    }
}
