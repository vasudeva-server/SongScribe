/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.component;

import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;
import javax.swing.JCheckBoxMenuItem;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class StatusBarMenuButtonTest extends UnitTest {

    private static final List<String> CHOICE_TEXTS = List.of("1", "2");

    /** What the owner of the menu does on a click. */
    private enum OwnerAnswer {
        IGNORES,
        CHECKS_THE_CLICKED_CHOICE
    }

    /** The choices are given by their index, and {@code null} is no choice. */
    private record ClickCase(
        String description,
        @Nullable Integer checkedBefore,
        int clicked,
        OwnerAnswer answer,
        @Nullable Integer checkedAfter
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ClickCase> clickCases() {
        return Stream.of(
            new ClickCase("an ignored click on another choice leaves the mark", 0, 1, OwnerAnswer.IGNORES, 0),
            new ClickCase("an accepted click on another choice moves the mark", 0, 1,
                OwnerAnswer.CHECKS_THE_CLICKED_CHOICE, 1),
            new ClickCase("a click on the checked choice leaves it checked", 0, 0, OwnerAnswer.IGNORES, 0),
            new ClickCase("an ignored click after the mark was removed leaves no choice checked", null, 1, OwnerAnswer.IGNORES,
                null)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("clickCases")
    void testTheMarkStaysOnTheChoiceThatTheOwnerChecked(ClickCase testCase) {
        var button = new StatusBarMenuButton();
        var choices = CHOICE_TEXTS.stream().map(button::addChoice).toList();

        if (testCase.answer() == OwnerAnswer.CHECKS_THE_CLICKED_CHOICE) {
            for (var choice : choices) {
                choice.addActionListener(_ -> button.checkOnly(choice));
            }
        }

        button.checkOnly(choiceAt(choices, 0));
        button.checkOnly(choiceAt(choices, testCase.checkedBefore()));

        choices.get(testCase.clicked()).doClick();

        var checkedIndices = IntStream.range(0, choices.size())
            .filter(index -> choices.get(index).isSelected())
            .boxed()
            .toList();
        var expectedIndices = Stream.ofNullable(testCase.checkedAfter()).toList();

        assertThat(checkedIndices).isEqualTo(expectedIndices);
    }

    private static @Nullable JCheckBoxMenuItem choiceAt(List<JCheckBoxMenuItem> choices, @Nullable Integer index) {
        return index == null ? null : choices.get(index);
    }
}
