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

import java.util.ArrayList;
import java.util.HashSet;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Song;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.melismaStoppingOnAPairedGraceNote;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.ReportedChanges.linesReportedUnder;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.roundTrip;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * A word and a melisma, in each form a syllable and a carrier can store, read back as written, and
 * a song repaired on load that loads clean after a save. The lyrics are compared in the notation of
 * {@code LyricNotes.notation}.
 */
class MusicXmlLyricChainTest extends UnitTest {

    /**
     * A song whose lyrics a write and a read must leave as they were.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, each holding the notes that open and close the chain
     */
    private record ChainCase(String description, List<List<NoteElement>> lines) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ChainCase> chainCases() {
        return Stream.of(
            new ChainCase("a hyphenated word across a line break",
                List.of(List.of(syllable("hel", SyllableEnd.CONTINUES)), List.of(syllable("lo", SyllableEnd.WORD_END)))),
            new ChainCase("a melisma across a line break",
                List.of(List.of(syllable("la", SyllableEnd.MELISMA)), List.of(carrier(Lyric.Carrier.Kind.MELISMA_END)))),
            new ChainCase("a syllable that starts a melisma, stopped by a carrier",
                List.of(List.of(syllable("la", SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA_END)))),
            new ChainCase("a syllable that continues its word",
                List.of(List.of(syllable("hel", SyllableEnd.CONTINUES), syllable("lo", SyllableEnd.WORD_END)))),
            new ChainCase("a syllable that continues a compound word",
                List.of(List.of(syllable("sun", SyllableEnd.CONTINUES_COMPOUND), syllable("rise", SyllableEnd.WORD_END)))),
            new ChainCase("a carrier that continues a melisma",
                List.of(List.of(syllable("la", SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA),
                    carrier(Lyric.Carrier.Kind.MELISMA_END)))),
            new ChainCase("a carrier inside a hyphenated word",
                List.of(List.of(syllable("hel", SyllableEnd.CONTINUES), carrier(Lyric.Carrier.Kind.HYPHEN),
                    syllable("lo", SyllableEnd.WORD_END)))),
            new ChainCase("a carrier inside a compound word, on the line after its syllable",
                List.of(
                    List.of(syllable("sun", SyllableEnd.CONTINUES_COMPOUND)),
                    List.of(carrier(Lyric.Carrier.Kind.COMPOUND), syllable("rise", SyllableEnd.WORD_END))))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("chainCases")
    void testALyricChainIsReadBackAsWritten(ChainCase testCase) throws Exception {
        var song = songOfLines(testCase.lines());

        var read = roundTrip(song);

        assertThat(notation(read)).isEqualTo(withTerminalBarline(notation(song)));
    }

    /** A load ends the last line with a barline, which carries no lyric. */
    private static List<List<String>> withTerminalBarline(List<List<String>> lines) {
        var expected = new ArrayList<List<String>>(lines);
        var last = new ArrayList<>(expected.removeLast());

        last.add("");
        expected.add(last);

        return expected;
    }

    @Test
    void testCasesCoverEveryStoredEnd() {
        var syllableEnds = new HashSet<SyllableEnd>();
        var carrierEnds = new HashSet<Lyric.Carrier.Kind>();

        chainCases().flatMap(chain -> chain.lines().stream())
                    .flatMap(List::stream)
                    .map(element -> element.getLyricForScript(Song.Script.LATIN))
                    .forEach(lyric -> {
                        switch (lyric) {
                            case Lyric.Syllable syllable -> syllableEnds.add(syllable.end());
                            case Lyric.Carrier carrier -> carrierEnds.add(carrier.kind());
                            case null -> { }
                        }
                    });

        assertThat(syllableEnds).containsExactlyInAnyOrder(SyllableEnd.values());
        assertThat(carrierEnds).containsExactlyInAnyOrder(Lyric.Carrier.Kind.values());
    }

    @Test
    void testASongRepairedOnLoadLoadsCleanAfterASave() throws Exception {
        var loaded = loadSong(line -> melismaStoppingOnAPairedGraceNote().forEach(line::append));
        assertThat(linesReportedUnder(loaded.report(), ChangeHeading.MELISMAS_SHORTENED))
            .as("the fixture is repaired on its first load")
            .isNotEmpty();

        var reloaded = parseResult(writeToString(loaded.song()));

        assertThat(linesReportedUnder(reloaded.report(), ChangeHeading.MELISMAS_SHORTENED)).isEmpty();
    }
}
