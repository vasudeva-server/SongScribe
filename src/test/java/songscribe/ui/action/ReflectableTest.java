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

package songscribe.ui.action;

import java.util.List;
import java.util.Objects;
import java.util.function.Predicate;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.ElementType;
import songscribe.dom.Line;
import songscribe.dom.StaffElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * Which runs of elements a {@link UIAction.Reflectable} applies to, and which it describes.
 */
class ReflectableTest extends UnitTest {

    private static final int LINE_INDEX = 0;

    /**
     * @param admits  the elements that the action acts on
     * @param refuses the elements that it cannot toggle
     * @param matches the elements that have what the action gives
     */
    private record PredicateAction(
        Predicate<StaffElement> admits,
        Predicate<StaffElement> refuses,
        Predicate<StaffElement> matches)
        implements UIAction.Reflectable<StaffElement> {

        @Override
        public @Nullable StaffElement admit(StaffElement element) {
            return admits.test(element) ? element : null;
        }

        @Override
        public boolean matchesElement(StaffElement element) {
            return matches.test(element);
        }

        @Override
        public boolean canToggle(Line line, int index) {
            return !refuses.test(line.getElement(index));
        }

        @Override
        public boolean isSelected() {
            return false;
        }

        @Override
        public void setSelected(boolean selected) {
        }
    }

    /**
     * @param applicable whether the action applies to a quaver, a rest and a crotchet
     */
    private record ApplicabilityCase(String description, PredicateAction action, boolean applicable) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ApplicabilityCase> applicabilityCases() {
        Predicate<StaffElement> notes = element -> !element.getType().isRest();
        Predicate<StaffElement> none = _ -> false;

        return Stream.of(
            new ApplicabilityCase("every admitted element toggles", new PredicateAction(notes, none, none), true),
            new ApplicabilityCase("a refusal on an element not admitted",
                new PredicateAction(notes, element -> !notes.test(element), none), true),
            new ApplicabilityCase("one admitted element refuses",
                new PredicateAction(notes, element -> element.getType() == ElementType.CROTCHET, none), false),
            new ApplicabilityCase("nothing admitted", new PredicateAction(none, none, none), false));
    }

    /**
     * @param described whether the action describes a quaver, a rest and a crotchet
     */
    private record DescriptionCase(String description, PredicateAction action, boolean described) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DescriptionCase> descriptionCases() {
        Predicate<StaffElement> notes = element -> !element.getType().isRest();
        Predicate<StaffElement> none = _ -> false;

        return Stream.of(
            new DescriptionCase("every admitted element matches", new PredicateAction(notes, none, notes), true),
            new DescriptionCase("one admitted element differs",
                new PredicateAction(notes, none, element -> element.getType() == ElementType.QUAVER), false),
            new DescriptionCase("nothing admitted", new PredicateAction(none, none, notes), false));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("applicabilityCases")
    void testAnActionAppliesWhenItAdmitsAnElementAndTogglesEveryOneItAdmits(ApplicabilityCase testCase) {
        var line = songOfLines(List.of(List.of(quaver(), crotchetRest(), crotchet()))).getLine(LINE_INDEX);
        var elementRange = Objects.requireNonNull(ElementRangeInLine.allEffectiveElements(line));

        assertThat(testCase.action().appliesTo(elementRange)).isEqualTo(testCase.applicable());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("descriptionCases")
    void testAnActionDescribesElementsWhenItAdmitsOneAndEveryAdmittedOneMatches(DescriptionCase testCase) {
        assertThat(testCase.action().describes(List.of(quaver(), crotchetRest(), crotchet())))
            .isEqualTo(testCase.described());
    }
}
