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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * A load ends a stored melisma that stops on a paired grace note on the lyric before the grace
 * note, and reports each line it changed. Each expected lyric is written in the notation of
 * {@link LyricNotes#notation(Line)}; every loaded line ends in the song's terminal barline.
 */
class PairedGraceMelismaLoadTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    private record LoadCase(String description, List<StaffElement> elements, List<String> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<LoadCase> loadCases() {
        return Stream.of(
            new LoadCase("a melisma from a grace syllable over its host ends on the host",
                List.of(
                    pairedGrace(melismaSyllable("strei")),
                    carrier(Lyric.Carrier.End.CONTINUES),
                    pairedGrace(stopCarrier()),
                    crotchet()),
                List.of("strei_", "|", "", "", "")),
            new LoadCase("a melisma over several notes ends on the last carrier before the grace note",
                List.of(
                    syllable("Sat", SyllableEnd.MELISMA),
                    carrier(Lyric.Carrier.End.CONTINUES),
                    carrier(Lyric.Carrier.End.CONTINUES),
                    pairedGrace(stopCarrier()),
                    crotchet()),
                List.of("Sat_", "~", "|", "", "", "")),
            new LoadCase("a melisma from the note just before the grace note becomes a plain word end",
                List.of(syllable("a", SyllableEnd.MELISMA), pairedGrace(stopCarrier()), crotchet()),
                List.of("a", "", "", "")),
            new LoadCase("a stop that moves onto an earlier paired grace note moves on again",
                List.of(
                    syllable("a", SyllableEnd.MELISMA),
                    pairedGrace(new Lyric.Carrier(Song.Script.LATIN, Lyric.Carrier.End.CONTINUES)),
                    crotchet(),
                    pairedGrace(stopCarrier()),
                    crotchet()),
                List.of("a", "", "", "", "", "")));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("loadCases")
    void testAMelismaThatStopsOnAPairedGraceNoteEndsBeforeIt(LoadCase testCase)
        throws StrandedKeyChangeException {
        var loaded = loadSong(line -> testCase.elements().forEach(line::addElement));

        assertThat(notation(loaded.song())).containsExactly(testCase.expected());
    }

    @Test
    void testEachChangedLineIsReportedOnceAndASecondRepairChangesNothing() throws StrandedKeyChangeException {
        var loaded = loadSong(
            line -> {
                line.addElement(syllable("a", SyllableEnd.MELISMA));
                line.addElement(carrier(Lyric.Carrier.End.CONTINUES));
            },
            line -> {
                line.addElement(pairedGrace(stopCarrier()));
                line.addElement(crotchet());
            },
            line -> line.addElement(crotchet()));
        var song = loaded.song();

        assertThat(loaded.report().changes())
            .filteredOn(change -> change.heading() == ChangeHeading.MELISMAS_SHORTENED)
            .extracting(ReportedChange::where)
            .containsExactly(new LineRange(FIRST_LINE, FIRST_LINE), new LineRange(SECOND_LINE, SECOND_LINE));

        var repaired = notation(song);
        song.withoutMutationTracking(() -> song.getLines().forEach(Line::endMelismasBeforePairedGraceNotes));

        assertThat(notation(song)).isEqualTo(repaired);
    }

    private static Lyric melismaSyllable(String raw) {
        return new Lyric.Syllable(Song.Script.LATIN, text(raw), SyllableEnd.MELISMA);
    }

    private static Lyric stopCarrier() {
        return new Lyric.Carrier(Song.Script.LATIN, Lyric.Carrier.End.STOPS);
    }
}
