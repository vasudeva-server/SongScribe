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

import songscribe.UnitTest;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;

class ActionGroupTest extends UnitTest {

    private static final class PlainToggleAction extends ToggleUIAction {

        private PlainToggleAction(MainFrame mainFrame, MessageCenter messageCenter) {
            super(mainFrame, messageCenter, ActionPresentation.named("plain toggle"), AvailabilityRules.DEFAULT);
        }

        @Override
        protected void applySelectedState(ActionEvent e) {
        }
    }

    private PlainToggleAction first;
    private PlainToggleAction second;
    private ActionGroup<PlainToggleAction> group;

    @BeforeEach
    void setUp() {
        var frame = MockEnvHelper.setupMockEnv(messageCenter).frame();
        first = new PlainToggleAction(frame, messageCenter);
        second = new PlainToggleAction(frame, messageCenter);
        group = new ActionGroup<>(first, second);
    }

    private record CheckCase(String description, Consumer<PlainToggleAction> check) {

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
}
