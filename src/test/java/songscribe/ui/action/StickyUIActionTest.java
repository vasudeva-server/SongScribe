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
import java.util.function.BiConsumer;
import java.util.stream.Stream;
import javax.swing.JCheckBoxMenuItem;
import javax.swing.JRootPane;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What a click on a menu item and a keyboard shortcut do to an action that the user can check but
 * not uncheck.
 */
class StickyUIActionTest extends UnitTest {

    private static final class CountingAction extends StickyUIAction {

        private int applyCount = 0;

        private CountingAction(MainFrame mainFrame, MessageCenter messageCenter) {
            super(mainFrame, messageCenter, ActionPresentation.named("counting"), AvailabilityRules.DEFAULT);
        }

        @Override
        protected void applySelectedState(ActionEvent e) {
            applyCount++;
        }
    }

    /**
     * @param checked     whether the action is checked when the user chooses it
     * @param choose      how the user chooses it
     * @param applyCount  how many times the choice applies the action
     */
    private record ChoiceCase(
        String description,
        boolean checked,
        BiConsumer<CountingAction, JCheckBoxMenuItem> choose,
        int applyCount) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ChoiceCase> choiceCases() {
        BiConsumer<CountingAction, JCheckBoxMenuItem> click = (_, menuItem) -> menuItem.doClick(0);
        BiConsumer<CountingAction, JCheckBoxMenuItem> shortcut = (action, _) -> action.perform(new JRootPane());

        return Stream.of(
            new ChoiceCase("a click on a checked action", true, click, 0),
            new ChoiceCase("a click on an unchecked action", false, click, 1),
            new ChoiceCase("a shortcut of a checked action", true, shortcut, 0),
            new ChoiceCase("a shortcut of an unchecked action", false, shortcut, 1));
    }

    private CountingAction action;
    private JCheckBoxMenuItem menuItem;

    @BeforeEach
    void setUp() {
        action = new CountingAction(MockEnvHelper.setupMockEnv(messageCenter).frame(), messageCenter);
        action.updateEnabledState();
        menuItem = new JCheckBoxMenuItem(action);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("choiceCases")
    void testAChoiceLeavesTheActionCheckedAndAppliesItOnlyWhenItWasNot(ChoiceCase testCase) {
        action.setSelected(testCase.checked());

        testCase.choose().accept(action, menuItem);

        assertThat(action.isSelected()).as("the action is checked").isTrue();
        assertThat(menuItem.isSelected()).as("the menu item is checked").isTrue();
        assertThat(action.applyCount).isEqualTo(testCase.applyCount());
    }
}
