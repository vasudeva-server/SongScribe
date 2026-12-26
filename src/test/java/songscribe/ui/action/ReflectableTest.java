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
import java.util.function.BiPredicate;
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
import songscribe.dom.StaffElementRun.ElementRange;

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

    private static final Predicate<StaffElement> NOTES = element -> !element.getType().isRest();
    private static final Predicate<StaffElement> NONE = _ -> false;

    /** The indices of a line that holds a quaver, a rest and a crotchet. */
    private static final ElementRange WHOLE_LINE = new ElementRange(0, 2);

    private static final ElementRange AFTER_THE_FIRST = new ElementRange(1, 2);

    /**
     * @param admits  the elements that the action acts on
     * @param refuses the elements, with their indices in the line, that it cannot toggle
     * @param matches the elements that have what the action gives
     */
    private record PredicateAction(
        Predicate<StaffElement> admits,
        BiPredicate<StaffElement, Integer> refuses,
        Predicate<StaffElement> matches)
        implements UIAction.Reflectable<StaffElement> {

        private static PredicateAction refusing(
            Predicate<StaffElement> admits, BiPredicate<StaffElement, Integer> refuses) {

            return new PredicateAction(admits, refuses, NONE);
        }

        private static PredicateAction matching(
            Predicate<StaffElement> admits, Predicate<StaffElement> matches) {

            return new PredicateAction(admits, (_, _) -> false, matches);
        }

        @Override
        public @Nullable StaffElement admit(StaffElement element) {
            return admits.test(element) ? element : null;
        }

        @Override
        public boolean matchesElement(StaffElement element) {
            return matches.test(element);
        }

        @Override
        public boolean canToggle(Line line, int index, StaffElement element) {
            return !refuses.test(element, index);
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
     * @param run        the run to ask about, of a line that holds a quaver, a rest and a crotchet
     * @param applicable whether the action applies to {@code run}
     */
    private record ApplicabilityCase(
        String description, PredicateAction action, ElementRange run, boolean applicable) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ApplicabilityCase> applicabilityCases() {
        return Stream.of(
            new ApplicabilityCase("every admitted element toggles",
                PredicateAction.refusing(NOTES, (_, _) -> false), WHOLE_LINE, true),
            new ApplicabilityCase("a refusal on an element not admitted",
                PredicateAction.refusing(NOTES, (element, _) -> !NOTES.test(element)), WHOLE_LINE, true),
            new ApplicabilityCase("one admitted element refuses",
                PredicateAction.refusing(NOTES, (element, _) -> element.getType() == ElementType.CROTCHET),
                WHOLE_LINE, false),
            new ApplicabilityCase("a refusal at an index before the run",
                PredicateAction.refusing(NOTES, (_, index) -> index == 0), AFTER_THE_FIRST, true),
            new ApplicabilityCase("nothing admitted",
                PredicateAction.refusing(NONE, (_, _) -> false), WHOLE_LINE, false));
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
        return Stream.of(
            new DescriptionCase("every admitted element matches", PredicateAction.matching(NOTES, NOTES), true),
            new DescriptionCase("one admitted element differs",
                PredicateAction.matching(NOTES, element -> element.getType() == ElementType.QUAVER), false),
            new DescriptionCase("nothing admitted", PredicateAction.matching(NONE, NOTES), false));
    }

    private static ElementRangeInLine quaverRestAndCrotchet(ElementRange run) {
        var line = songOfLines(List.of(List.of(quaver(), crotchetRest(), crotchet()))).getLine(LINE_INDEX);

        return new ElementRangeInLine(line, run);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("applicabilityCases")
    void testAnActionAppliesWhenItAdmitsAnElementAndTogglesEveryOneItAdmits(ApplicabilityCase testCase) {
        assertThat(testCase.action().appliesTo(quaverRestAndCrotchet(testCase.run())))
            .isEqualTo(testCase.applicable());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("descriptionCases")
    void testAnActionDescribesElementsWhenItAdmitsOneAndEveryAdmittedOneMatches(DescriptionCase testCase) {
        assertThat(testCase.action().describes(quaverRestAndCrotchet(WHOLE_LINE)))
            .isEqualTo(testCase.described());
    }
}
