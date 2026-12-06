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

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.SongFactory.LineBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * A load ends the word that the song's last syllable continues and stops the melisma that the
 * song's last lyric sustains, and reports the line of the lyric it changed. Each expected lyric is written in the notation of {@link LyricNotes#notation(Line)};
 * the last line ends in the song's terminal barline.
 */
class SongEndChainLoadTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    private record LoadCase(String description, List<LineBuilder> lines, List<List<String>> expected,
        List<ReportedChange> report) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<LoadCase> loadCases() {
        return Stream.of(
            new LoadCase("a word whose next syllable follows stays open and gives no entry",
                List.of(line -> {
                    line.append(syllable("a", SyllableEnd.CONTINUES));
                    line.append(syllable("b", SyllableEnd.WORD_END));
                }),
                List.of(List.of("a-", "b", "")), List.of()),
            new LoadCase("a word that the last syllable continues with a hyphen ends on it",
                List.of(line -> line.append(syllable("a", SyllableEnd.CONTINUES))),
                List.of(List.of("a", "")), List.of(songEndEntry(FIRST_LINE))),
            new LoadCase("a word that the last syllable continues with a compound join ends on it",
                List.of(line -> line.append(syllable("a", SyllableEnd.CONTINUES_COMPOUND))),
                List.of(List.of("a", "")), List.of(songEndEntry(FIRST_LINE))),
            new LoadCase("a word whose last syllable is on an earlier line ends on the line of that syllable",
                List.of(line -> line.append(syllable("a", SyllableEnd.CONTINUES)), line -> line.append(crotchet())),
                List.of(List.of("a"), List.of("", "")), List.of(songEndEntry(FIRST_LINE))),
            new LoadCase("a word ended on a paired grace note sustains a melisma that stops on the host",
                List.of(line -> {
                    line.append(pairedGrace(new Lyric.Syllable(Song.Script.LATIN, text("a"), SyllableEnd.CONTINUES)));
                    line.append(crotchet());
                }),
                List.of(List.of("a_", "|", "")), List.of(songEndEntry(FIRST_LINE))),
            new LoadCase("a melisma that stops on its last carrier stays as it is and gives no entry",
                List.of(line -> {
                    line.append(syllable("a", SyllableEnd.MELISMA));
                    line.append(carrier(Lyric.Carrier.Kind.MELISMA_END));
                }),
                List.of(List.of("a_", "|", "")), List.of()),
            new LoadCase("a melisma whose last carrier continues stops on that carrier",
                List.of(line -> {
                    line.append(syllable("a", SyllableEnd.MELISMA));
                    line.append(carrier(Lyric.Carrier.Kind.MELISMA));
                }),
                List.of(List.of("a_", "|", "")), List.of(melismaEntry(FIRST_LINE))),
            new LoadCase("a melisma with no carrier ends its syllable's word",
                List.of(line -> line.append(syllable("a", SyllableEnd.MELISMA))),
                List.of(List.of("a", "")), List.of(melismaEntry(FIRST_LINE))),
            new LoadCase("a melisma whose last carrier is on an earlier line stops on the line of that carrier",
                List.of(
                    line -> {
                        line.append(syllable("a", SyllableEnd.MELISMA));
                        line.append(carrier(Lyric.Carrier.Kind.MELISMA));
                    },
                    line -> line.append(crotchet())),
                List.of(List.of("a_", "|"), List.of("", "")), List.of(melismaEntry(FIRST_LINE))),
            new LoadCase("a melisma whose last carrier is on a paired grace note ends on the lyric before it",
                List.of(line -> {
                    line.append(syllable("a", SyllableEnd.MELISMA));
                    line.append(pairedGrace(new Lyric.Carrier(Song.Script.LATIN, Lyric.Carrier.Kind.MELISMA)));
                    line.append(crotchet());
                }),
                List.of(List.of("a", "", "", "")), List.of(melismaEntry(FIRST_LINE), shortenedEntry(FIRST_LINE))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("loadCases")
    void testTheChainThatTheLastLyricLeavesOpenIsClosed(LoadCase testCase) throws StrandedKeyChangeException {
        var loaded = loadSong(testCase.lines().toArray(LineBuilder[]::new));

        assertThat(notation(loaded.song())).containsExactlyElementsOf(testCase.expected());
        assertThat(loaded.report().changes()).containsExactlyElementsOf(testCase.report());
    }

    @Test
    void testTheWordOfEachScriptEnds() throws StrandedKeyChangeException {
        var note = withLyric(syllable("a", SyllableEnd.CONTINUES),
            new Lyric.Syllable(Song.Script.BENGALI, text("b"), SyllableEnd.CONTINUES));

        var loaded = loadSong(line -> line.append(note));
        var lyrics = loaded.song().getLine(FIRST_LINE).getElement(0).getLyrics();

        assertThat(lyrics).allSatisfy(lyric ->
            assertThat(lyric).isInstanceOfSatisfying(Lyric.Syllable.class, syllable ->
                assertThat(syllable.end()).isEqualTo(SyllableEnd.WORD_END)));
        assertThat(lyrics).hasSize(Song.Script.values().length);
        assertThat(loaded.report().changes()).containsExactly(songEndEntry(FIRST_LINE));
    }

    private static ReportedChange melismaEntry(int lineIndex) {
        return new ReportedChange(
            ChangeHeading.MELISMAS_ENDED, Strings.get(Strings.REPORT_MELISMAS_SONG_END_DETAIL),
            new LineRange(lineIndex, lineIndex));
    }

    private static ReportedChange shortenedEntry(int lineIndex) {
        return new ReportedChange(
            ChangeHeading.MELISMAS_SHORTENED, Strings.get(Strings.REPORT_MELISMAS_DETAIL),
            new LineRange(lineIndex, lineIndex));
    }

    private static ReportedChange songEndEntry(int lineIndex) {
        return new ReportedChange(
            ChangeHeading.WORDS_ENDED, Strings.get(Strings.REPORT_WORDS_SONG_END_DETAIL),
            new LineRange(lineIndex, lineIndex));
    }
}
