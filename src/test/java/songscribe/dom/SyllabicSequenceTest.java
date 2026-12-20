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

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.text;

/**
 * {@link SyllabicSequence#advance} derives each syllable's MusicXML {@code <syllabic>} value from
 * the {@link SyllableEnd} of the syllables given before it in the same script. These cases cover
 * the memory that spans calls; the value for one syllable after another is {@code SyllableEndTest}'s.
 */
class SyllabicSequenceTest extends UnitTest {

    /**
     * One call of {@code advance}, and the syllabic it returns.
     *
     * @param script   the script the syllable stands in
     * @param end      the syllable's stored end
     * @param expected the syllabic {@code advance} returns
     */
    private record Step(Script script, SyllableEnd end, Syllabic expected) {
    }

    /**
     * @param description the case, as the test's display name
     * @param steps       the calls, in order
     */
    private record SyllabicCase(String description, List<Step> steps) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Step latin(SyllableEnd end, Syllabic expected) {
        return new Step(Script.LATIN, end, expected);
    }

    private static Step bengali(SyllableEnd end, Syllabic expected) {
        return new Step(Script.BENGALI, end, expected);
    }

    static Stream<SyllabicCase> syllabicCases() {
        return Stream.of(
            new SyllabicCase("three syllables of one word begin it, continue it and end it",
                List.of(latin(SyllableEnd.CONTINUES, Syllabic.BEGIN), latin(SyllableEnd.CONTINUES, Syllabic.MIDDLE),
                    latin(SyllableEnd.WORD_END, Syllabic.END))),
            new SyllabicCase("a word after a finished word begins afresh",
                List.of(latin(SyllableEnd.WORD_END, Syllabic.SINGLE), latin(SyllableEnd.CONTINUES, Syllabic.BEGIN),
                    latin(SyllableEnd.WORD_END, Syllabic.END))),
            new SyllabicCase("two scripts interleaved are derived each on its own",
                List.of(latin(SyllableEnd.CONTINUES, Syllabic.BEGIN), bengali(SyllableEnd.MELISMA, Syllabic.SINGLE),
                    latin(SyllableEnd.WORD_END, Syllabic.END), bengali(SyllableEnd.WORD_END, Syllabic.SINGLE)))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("syllabicCases")
    void testTheStoredEndsInOrderGiveEachSyllableItsSyllabic(SyllabicCase testCase) {
        var sequence = new SyllabicSequence();

        for (var step : testCase.steps()) {
            var syllable = new Lyric.Syllable(text("x"), step.end());

            assertThat(sequence.advance(step.script(), syllable)).isEqualTo(step.expected());
        }
    }
}
