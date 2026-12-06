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
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * A load moves a host's syllable onto its paired grace note when the grace note holds no lyric or
 * only a word carrier, and a word-final syllable on a paired grace note then holds a melisma over
 * its host, as {@link LyricRun#repairGraceHostMelismas()} promises. Each expected lyric is written
 * in the notation of {@link LyricNotes#notation(Line)}; every loaded line ends in the song's
 * terminal barline.
 */
class GraceHostMelismaLoadTest extends UnitTest {

    private record LoadCase(String description, List<StaffElement> elements, List<String> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<LoadCase> loadCases() {
        return Stream.of(
            new LoadCase("a word-final syllable on a paired grace note holds a melisma over its empty host",
                List.of(pairedGrace(new Lyric.Syllable(text("a"), SyllableEnd.WORD_END)), crotchet(), crotchet()),
                List.of("a_", "|", "", "")),
            new LoadCase("a host's word-final syllable moves onto its empty grace note and holds a melisma over it",
                List.of(pairedGrace(null), syllable("a", SyllableEnd.WORD_END), crotchet()),
                List.of("a_", "|", "", "")),
            new LoadCase("a host's continuing syllable moves onto its empty grace note and leaves the host empty",
                List.of(pairedGrace(null), syllable("hal", SyllableEnd.CONTINUES), syllable("lu", SyllableEnd.WORD_END)),
                List.of("hal-", "", "lu", "")),
            new LoadCase("a host's syllable moves onto a grace note that holds only a word carrier",
                List.of(
                    syllable("hal", SyllableEnd.CONTINUES),
                    pairedGrace(new Lyric.Carrier(Lyric.Carrier.Kind.HYPHEN)),
                    syllable("lu", SyllableEnd.WORD_END),
                    crotchet()),
                List.of("hal-", "lu_", "|", "", "")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("loadCases")
    void testAGracePairIsLoadedWithItsSyllableOnTheGraceNote(LoadCase testCase)
        throws StrandedKeyChangeException {
        var loaded = loadSong(line -> testCase.elements().forEach(line::append));

        assertThat(notation(loaded.song())).containsExactly(testCase.expected());
    }
}
