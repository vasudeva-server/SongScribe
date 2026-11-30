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
import java.util.function.Function;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Line;
import songscribe.dom.LyricPosition;
import songscribe.dom.SongPlace;
import songscribe.dom.StaffElement;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;

/**
 * Where Tab and Shift-Tab take the lyric editor: {@link LyricTargetResolver#findNextEligible} and
 * {@link LyricTargetResolver#findPreviousEligible} cross a line break and a repeat.
 */
class LyricTargetResolverTest extends UnitTest {

    /**
     * A search from one element of a song, and where it must land.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, in order
     * @param from        where the search starts
     * @param expected    where it lands, or {@code null} when it lands nowhere
     */
    private record SearchCase(
        String description, List<List<StaffElement>> lines, SongPlace from, @Nullable SongPlace expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static final int SECOND_LINE = 1;

    private static final SongPlace FIRST_NOTE = new SongPlace(0, 0);

    /** A first line closing on a right repeat, and a second line opening on a left one. */
    private static List<List<StaffElement>> linesAroundARepeat() {
        return List.of(List.of(crotchet(), repeatRight()), List.of(repeatLeft(), crotchet()));
    }

    static Stream<SearchCase> nextCases() {
        return Stream.of(
            new SearchCase("it crosses the line break, past a rest that can bear no syllable",
                List.of(List.of(crotchet()), List.of(crotchetRest(), crotchet())),
                FIRST_NOTE, new SongPlace(SECOND_LINE, 1)),
            new SearchCase("it crosses a repeat on either side of the line break",
                linesAroundARepeat(), FIRST_NOTE, new SongPlace(SECOND_LINE, 1)),
            new SearchCase("the end of the song ends it",
                List.of(List.of(crotchet())), FIRST_NOTE, null)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nextCases")
    void testTheNextElementThatCanBearASyllableIsFoundOnWhateverLineItIs(SearchCase testCase) {
        assertLandsWhereExpected(testCase, LyricTargetResolver::findNextEligible);
    }

    static Stream<SearchCase> previousCases() {
        return Stream.of(
            new SearchCase("it crosses the line break, past a rest that can bear no syllable",
                List.of(List.of(crotchet(), crotchetRest()), List.of(crotchet())),
                new SongPlace(SECOND_LINE, 0), FIRST_NOTE),
            new SearchCase("it crosses a repeat on either side of the line break",
                linesAroundARepeat(), new SongPlace(SECOND_LINE, 1), FIRST_NOTE),
            new SearchCase("the start of the song ends it",
                List.of(List.of(crotchet())), FIRST_NOTE, null)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("previousCases")
    void testThePreviousElementThatCanBearASyllableIsFoundOnWhateverLineItIs(SearchCase testCase) {
        assertLandsWhereExpected(testCase, LyricTargetResolver::findPreviousEligible);
    }

    private static void assertLandsWhereExpected(
        SearchCase testCase, Function<LyricPosition<Line>, @Nullable LyricPosition<Line>> search
    ) {
        var song = songOfLines(testCase.lines());
        var expected = testCase.expected();

        assertThat(search.apply(testCase.from().in(song))).isEqualTo(expected == null ? null : expected.in(song));
    }
}
