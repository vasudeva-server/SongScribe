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

import java.util.stream.Stream;
import javax.swing.JTextArea;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.LineBudget;

import static org.assertj.core.api.Assertions.assertThat;

class MaxLinesDocumentFilterTest extends UnitTest {

    private static final LineBudget TWO_LINES = new LineBudget(2);

    private record EditCase(String description, String before, int offset, String inserted, String after) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<EditCase> editCases() {
        return Stream.of(
            new EditCase("Enter with room is kept", "One", 3, "\n", "One\n"),
            new EditCase("a space on the new line keeps the line", "One\n", 4, " ", "One\n "),
            new EditCase("Enter past the budget is refused", "One\nTwo", 7, "\n", "One\nTwo"),
            new EditCase("Enter that would push a line past the budget is refused", "One\nTwo", 1, "\n", "One\nTwo"),
            new EditCase("a foreign line break goes in as a line feed", "", 0, "One\u2028Two", "One\nTwo"),
            new EditCase("pasted surplus lines are joined", "", 0, "One\nTwo\nThree", "One\nTwo Three"),
            new EditCase(
                "text with a break ahead of an existing one keeps the text and folds the later break",
                "One\nTwo", 1, "x\n", "Ox\nne Two"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("editCases")
    void testAnEditKeepsItsTextAndTheFieldItsLineBudget(EditCase testCase) {
        var field = new JTextArea(testCase.before());
        InputUtils.addMaxLinesFilter(field, TWO_LINES);

        field.replaceRange(testCase.inserted(), testCase.offset(), testCase.offset());

        assertThat(field.getText()).isEqualTo(testCase.after());
    }
}
