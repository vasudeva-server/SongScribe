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

package songscribe.ui.action;

import java.awt.event.ActionEvent;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.Action;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;

class ActionGroupTest extends UnitTest {

    private static final class CountingAction extends ToggleUIAction {

        private int performCount = 0;

        private CountingAction(MainFrame mainFrame) {
            super(mainFrame, ActionPresentation.named("counting"), AvailabilityRules.DEFAULT);
        }

        @Override
        protected void applySelectedState(ActionEvent e) {
            performCount++;
        }
    }

    private CountingAction first;
    private CountingAction second;
    private ActionGroup<CountingAction> group;

    @BeforeEach
    void setUp() {
        var frame = MockEnvHelper.setupMockEnv().frame();
        first = new CountingAction(frame);
        second = new CountingAction(frame);
        group = new ActionGroup<>(first, second);
    }

    private record CheckCase(String description, Consumer<CountingAction> check) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<CheckCase> checkCases() {
        return Stream.of(
            new CheckCase("checked by setSelected", action -> action.setSelected(true)),
            new CheckCase("checked through the property", action -> action.putValue(Action.SELECTED_KEY, true)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("checkCases")
    void testCheckingAMemberUnchecksTheOthers(CheckCase testCase) {
        testCase.check().accept(first);

        testCase.check().accept(second);

        assertThat(first.isSelected()).as("the member checked before").isFalse();
        assertThat(second.isSelected()).as("the member checked last").isTrue();
    }

    @ParameterizedTest(name = "already checked: {0}")
    @ValueSource(booleans = {false, true})
    void testCheckAndPerformIfUncheckedPerformsAMemberOnlyWhenItWasNotChecked(boolean checked) {
        first.setSelected(checked);

        group.checkAndPerformIfUnchecked(first, this);

        assertThat(first.isSelected()).isTrue();
        assertThat(first.performCount).isEqualTo(checked ? 0 : 1);
    }
}
