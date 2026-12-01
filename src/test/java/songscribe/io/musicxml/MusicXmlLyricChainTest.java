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

package songscribe.io.musicxml;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;

/**
 * A word and a melisma that cross a line break still cross it after a write and a read.
 */
class MusicXmlLyricChainTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    private static final int SECOND_LINE = 1;

    /**
     * A chain from the first line's only note onto the second line's only note.
     *
     * @param description the case, as the test's display name
     * @param opening     the first line's note, which opens the chain
     * @param closing     the second line's note, which closes it
     */
    private record CrossingChain(String description, NoteElement opening, NoteElement closing) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<CrossingChain> crossingChains() {
        return Stream.of(
            new CrossingChain("a hyphenated word",
                syllable("hel", SyllableEnd.CONTINUES), syllable("lo", SyllableEnd.WORD_END)),
            new CrossingChain("a melisma",
                syllable("la", SyllableEnd.MELISMA), carrier(Lyric.Carrier.End.STOPS))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("crossingChains")
    void testAChainAcrossALineBreakIsReadBackAcrossIt(CrossingChain testCase) throws Exception {
        var opening = lyricOf(testCase.opening());
        var closing = lyricOf(testCase.closing());
        var song = songOfLines(List.of(List.of(testCase.opening()), List.of(testCase.closing())));

        var read = roundTrip(song);

        assertThat(lyricOf(read.getLine(FIRST_LINE).getElement(0))).isEqualTo(opening);
        assertThat(lyricOf(read.getLine(SECOND_LINE).getElement(0))).isEqualTo(closing);
    }

    private static Lyric lyricOf(StaffElement element) {
        var lyric = element.getLyricForScript(Song.Script.LATIN);
        assertThat(lyric).isNotNull();

        return lyric;
    }
}
