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

package songscribe.dom;

import java.util.Arrays;
import java.util.Set;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link SyllableEnd#syllabicAfter} for every pair of a syllable's end and the end of the syllable
 * before it, including no syllable before it.
 */
class SyllableEndTest extends UnitTest {

    /** The syllabics of a syllable that begins its word. */
    private static final Set<Syllabic> BEGINS_WORD = Set.of(Syllabic.SINGLE, Syllabic.BEGIN);

    /**
     * @param end      the end of the syllable
     * @param previous the end of the syllable before it, or {@code null} when there is none
     */
    private record SyllabicAfterCase(SyllableEnd end, @Nullable SyllableEnd previous) {

        @Override
        public String toString() {
            return end + " after " + (previous == null ? "no syllable" : previous);
        }
    }

    static Stream<SyllabicAfterCase> syllabicAfterCases() {
        return Arrays.stream(SyllableEnd.values()).flatMap(end -> Stream.concat(
            Stream.of(new SyllabicAfterCase(end, null)),
            Arrays.stream(SyllableEnd.values()).map(previous -> new SyllabicAfterCase(end, previous))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("syllabicAfterCases")
    void testASyllableBeginsItsWordUnlessThePreviousOneContinuedAndContinuesItByItsEnd(
        SyllabicAfterCase testCase
    ) {
        var previous = testCase.previous();
        var syllabic = testCase.end().syllabicAfter(previous);

        assertThat(BEGINS_WORD.contains(syllabic)).isEqualTo(previous == null || !previous.continuesWord());
        assertThat(syllabic.continuesWord()).isEqualTo(testCase.end().continuesWord());
    }
}
