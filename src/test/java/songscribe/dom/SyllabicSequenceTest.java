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

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;

/**
 * {@link SyllabicSequence#advance} derives each syllable's MusicXML {@code <syllabic>} value
 * ({@code begin}, {@code middle}, {@code end}, {@code single}) from the stored {@link SyllableEnd}
 * values in song order. This is a corpus test of those values and of the rule "Continue a word and
 * a melisma across a line break and never across a repeat" in {@code guides/subsystems/lyrics.md}.
 */
class SyllabicSequenceTest extends UnitTest {

    /** The syllabics of an element that holds no syllable. */
    private static final Map<Song.Script, Syllabic> NO_SYLLABIC = Map.of();

    /**
     * Lines of elements, and the syllabic each element is given.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, in order
     * @param expected    the syllabics {@code advance} returns for each element of every line, in order
     */
    private record SyllabicCase(
        String description, List<List<StaffElement>> lines, List<Map<Song.Script, Syllabic>> expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Map<Song.Script, Syllabic> latin(Syllabic syllabic) {
        return Map.of(Song.Script.LATIN, syllabic);
    }

    static Stream<SyllabicCase> syllabicCases() {
        return Stream.of(
            new SyllabicCase("a word-final syllable alone is single",
                List.of(List.of(syllable("la", SyllableEnd.WORD_END))),
                List.of(latin(Syllabic.SINGLE))),
            new SyllabicCase("two syllables of one word begin and end it",
                List.of(List.of(syllable("hel", SyllableEnd.CONTINUES), syllable("lo", SyllableEnd.WORD_END))),
                List.of(latin(Syllabic.BEGIN), latin(Syllabic.END))),
            new SyllabicCase("three syllables of one word begin it, continue it and end it",
                List.of(List.of(syllable("a", SyllableEnd.CONTINUES), syllable("b", SyllableEnd.CONTINUES),
                    syllable("c", SyllableEnd.WORD_END))),
                List.of(latin(Syllabic.BEGIN), latin(Syllabic.MIDDLE), latin(Syllabic.END))),
            new SyllabicCase("a word after a word-final syllable begins a new word",
                List.of(List.of(syllable("la", SyllableEnd.WORD_END), syllable("hel", SyllableEnd.CONTINUES),
                    syllable("lo", SyllableEnd.WORD_END))),
                List.of(latin(Syllabic.SINGLE), latin(Syllabic.BEGIN), latin(Syllabic.END))),
            new SyllabicCase("a compound word reads as one word",
                List.of(List.of(syllable("sun", SyllableEnd.CONTINUES_COMPOUND),
                    syllable("rise", SyllableEnd.WORD_END))),
                List.of(latin(Syllabic.BEGIN), latin(Syllabic.END))),
            new SyllabicCase("a melisma's syllable is single and its carriers have no syllabic",
                List.of(List.of(syllable("la", SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA_END))),
                List.of(latin(Syllabic.SINGLE), NO_SYLLABIC, NO_SYLLABIC)),
            new SyllabicCase("a word across a line break begins on the first line and ends on the next",
                List.of(List.of(syllable("hel", SyllableEnd.CONTINUES)), List.of(syllable("lo", SyllableEnd.WORD_END))),
                List.of(latin(Syllabic.BEGIN), latin(Syllabic.END))),
            new SyllabicCase("a syllable after a repeat is single when it ends its word",
                List.of(List.of(syllable("a", SyllableEnd.CONTINUES), repeatRight(),
                    syllable("b", SyllableEnd.WORD_END))),
                List.of(latin(Syllabic.BEGIN), NO_SYLLABIC, latin(Syllabic.SINGLE))),
            new SyllabicCase("a rest, a barline or a breath mark inside a word leaves it one word",
                List.of(List.of(syllable("hel", SyllableEnd.CONTINUES), crotchetRest(), singleBarline(), breathMark(),
                    syllable("lo", SyllableEnd.WORD_END))),
                List.of(latin(Syllabic.BEGIN), NO_SYLLABIC, NO_SYLLABIC, NO_SYLLABIC, latin(Syllabic.END))),
            new SyllabicCase("two scripts on the same notes are derived each on its own",
                List.of(List.of(
                    withLyric(syllable("a", SyllableEnd.CONTINUES),
                        new Lyric.Syllable(Song.Script.BENGALI, text("x"), SyllableEnd.MELISMA)),
                    withLyric(syllable("b", SyllableEnd.WORD_END),
                        new Lyric.Carrier(Song.Script.BENGALI, Lyric.Carrier.Kind.MELISMA_END)))),
                List.of(
                    Map.of(Song.Script.LATIN, Syllabic.BEGIN, Song.Script.BENGALI, Syllabic.SINGLE),
                    latin(Syllabic.END)))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("syllabicCases")
    void testEachSyllableIsGivenItsPlaceInItsWord(SyllabicCase testCase) {
        var sequence = new SyllabicSequence();
        var derived = new ArrayList<Map<Song.Script, Syllabic>>();

        for (var line : testCase.lines()) {
            for (var element : line) {
                derived.add(sequence.advance(element));
            }
        }

        assertThat(derived).isEqualTo(testCase.expected());
    }
}
