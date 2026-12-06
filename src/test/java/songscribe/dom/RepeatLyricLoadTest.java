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
import java.util.function.Supplier;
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
import static songscribe.dom.ReportedChanges.linesReportedUnder;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.repeatRight;

/**
 * A load ends a stored word and a stored melisma that cross a repeat, and reports each line it
 * changed. This is a corpus test of the rule "Continue a word and a melisma across a line break and
 * never across a repeat" in {@code guides/subsystems/lyrics.md}. Each expected lyric is written in
 * the notation of {@link LyricNotes#notation(Line)}; every loaded line ends in the song's terminal
 * barline.
 */
class RepeatLyricLoadTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    private record LoadCase(String description, List<StaffElement> elements, List<String> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static final List<Supplier<BarElement>> REPEATS = List.of(
        StaffElementFactory::repeatLeft, StaffElementFactory::repeatRight, StaffElementFactory::repeatLeftRight);

    private static Stream<LoadCase> loadCases() {
        return REPEATS.stream().flatMap(RepeatLyricLoadTest::loadCasesAt);
    }

    private static Stream<LoadCase> loadCasesAt(Supplier<BarElement> repeat) {
        var type = repeat.get().getType();
        return Stream.of(
            new LoadCase("a word that continues across a " + type + " ends before it",
                List.of(syllable("a", SyllableEnd.CONTINUES), repeat.get(), syllable("b", SyllableEnd.WORD_END)),
                List.of("a", "", "b", "")),
            new LoadCase("a melisma that runs across a " + type + " ends before it",
                List.of(syllable("a", SyllableEnd.MELISMA), repeat.get(), carrier(Lyric.Carrier.Kind.MELISMA_END)),
                List.of("a", "", "", "")),
            new LoadCase("a word ended on a paired grace note before a " + type
                + " sustains a melisma that stops on the host",
                List.of(
                    pairedGrace(new Lyric.Syllable(text("a"), SyllableEnd.CONTINUES)),
                    crotchet(), repeat.get(), syllable("b", SyllableEnd.WORD_END)),
                List.of("a_", "|", "", "b", "")));
    }

    /** Fails when a repeat {@link ElementType} has no entry in {@link #REPEATS}. */
    @Test
    void testTheLoadCasesCoverEveryRepeatType() {
        var expected = Stream.of(ElementType.values()).filter(ElementType::isRepeat).toList();

        assertThat(REPEATS.stream().map(repeat -> repeat.get().getType()))
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("loadCases")
    void testAChainThatCrossesARepeatEndsBeforeIt(LoadCase testCase) throws StrandedKeyChangeException {
        var loaded = loadSong(line -> testCase.elements().forEach(line::append));

        assertThat(notation(loaded.song())).containsExactly(testCase.expected());
    }

    @Test
    void testEachChangedLineIsReportedOnce() throws StrandedKeyChangeException {
        var loaded = loadSong(
            line -> {
                line.append(syllable("a", SyllableEnd.CONTINUES));
                line.append(repeatRight());
                line.append(syllable("b", SyllableEnd.WORD_END));
            },
            line -> {
                line.append(syllable("a", SyllableEnd.MELISMA));
                line.append(repeatRight());
                line.append(carrier(Lyric.Carrier.Kind.MELISMA_END));
            },
            line -> line.append(crotchet()));

        assertThat(linesReportedUnder(loaded.report(), ChangeHeading.LYRIC_CHAINS_ENDED))
            .containsExactly(new LineRange(FIRST_LINE, FIRST_LINE), new LineRange(SECOND_LINE, SECOND_LINE));
    }
}
