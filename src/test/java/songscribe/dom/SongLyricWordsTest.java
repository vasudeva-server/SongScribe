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
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;

/** What {@link Song#lyricWords} takes as one word. */
class SongLyricWordsTest extends UnitTest {

    private record WordsCase(String description, List<List<StaffElement>> lines, List<String> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<WordsCase> wordsCases() {
        return Stream.of(
            new WordsCase("a word joins its syllables across the carrier between them",
                List.of(List.of(
                    syllable("be", SyllableEnd.CONTINUES),
                    carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("loved", SyllableEnd.WORD_END))),
                List.of("beloved")),
            new WordsCase("a melisma ends its word before the next word",
                List.of(List.of(
                    syllable("me", SyllableEnd.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA_END),
                    syllable("you", SyllableEnd.WORD_END))),
                List.of("me", "you")),
            new WordsCase("a word joins its syllables across a line break",
                List.of(
                    List.of(syllable("my", SyllableEnd.WORD_END), syllable("be", SyllableEnd.CONTINUES)),
                    List.of(syllable("loved", SyllableEnd.WORD_END))),
                List.of("my", "beloved")),
            new WordsCase("a line break between two words does not join them",
                List.of(
                    List.of(syllable("my", SyllableEnd.WORD_END)),
                    List.of(syllable("love", SyllableEnd.WORD_END))),
                List.of("my", "love")),
            new WordsCase("a compound is one word and keeps its hyphen",
                List.of(List.of(
                    syllable("self", SyllableEnd.CONTINUES_COMPOUND),
                    carrier(Lyric.Carrier.Kind.COMPOUND),
                    syllable("giv", SyllableEnd.CONTINUES),
                    syllable("ing", SyllableEnd.WORD_END))),
                List.of("self-giving")),
            new WordsCase("a song with no lyrics has no words",
                List.of(List.of(crotchet(), crotchet())),
                List.of())
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("wordsCases")
    void testEachWordIsItsSyllablesJoined(WordsCase testCase) {
        assertThat(songOfLines(testCase.lines()).lyricWords(Script.LATIN))
            .containsExactlyElementsOf(testCase.expected());
    }
}
