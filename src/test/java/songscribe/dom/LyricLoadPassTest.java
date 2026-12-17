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

import org.junit.jupiter.api.Named;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.SongFactory.LineBuilder;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.inEachScript;
import static songscribe.dom.LyricNotes.melismaStoppingOnAPairedGraceNote;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.loadSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;

/**
 * {@link LyricLoadPass#repair}, as {@link SongLoad#run} runs it: a load ends a stored word and a
 * stored melisma that cross a repeat or run past the song's end, moves a melisma that stops on a
 * paired grace note back before it, and gives a paired grace note and its host the lyric that
 * {@link LyricRun#normalizeGracePair} promises, and reports each line it changed. The class
 * derives from the contract of {@link LyricLoadPass#repair}, run through {@link SongLoad#run}.
 * Each case runs in each {@link Script}, and each expected lyric is written in the notation of
 * {@link LyricNotes#notation(Script, Song)}; the last line ends in the song's terminal barline.
 */
class LyricLoadPassTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int THIRD_LINE = 2;
    private static final int LAST_LINE = 3;

    private static final List<Supplier<BarElement>> REPEATS = List.of(
        StaffElementFactory::repeatLeft, StaffElementFactory::repeatRight, StaffElementFactory::repeatLeftRight);

    /**
     * @param script      the script of every lyric in the case
     * @param description the case, as the test's display name
     * @param lines       builds the song's lines, in song order
     * @param expected    the notation of each loaded line
     * @param report      the report of the load, in order
     */
    private record LoadCase(
        Script script, String description, List<LineBuilder> lines, List<List<String>> expected,
        List<ReportedChange> report
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource({"repeatCases", "songEndCases", "pairedGraceCases", "graceHostCases"})
    void testALoadGivesLyricsTheFormTheirChainsAndGracePairsStateAndReportsTheLinesItChanged(LoadCase testCase)
        throws RefusedSongException {
        var loaded = loadSong(testCase.lines().toArray(LineBuilder[]::new));

        assertThat(notation(testCase.script(), loaded.song())).containsExactlyElementsOf(testCase.expected());
        assertThat(loaded.report().changes()).containsExactlyElementsOf(testCase.report());
    }

    /** Fails when a repeat {@link ElementType} has no entry in {@link #REPEATS}. */
    @Test
    void testTheRepeatCasesCoverEveryRepeatType() {
        var expected = Stream.of(ElementType.values()).filter(ElementType::isRepeat).toList();

        assertThat(REPEATS.stream().map(repeat -> repeat.get().getType()))
            .containsExactlyInAnyOrderElementsOf(expected);
    }

    @Test
    void testTheWordOfEachScriptEnds() throws RefusedSongException {
        var note = withLyric(syllable("a", SyllableEnd.CONTINUES), Script.BENGALI,
            new Lyric.Syllable(text("b"), SyllableEnd.CONTINUES));

        var loaded = loadSong(line -> line.append(note));
        var lyrics = loaded.song().getLine(FIRST_LINE).getElement(0).getLyrics();

        assertThat(lyrics.values()).allSatisfy(lyric ->
            assertThat(lyric).isInstanceOfSatisfying(Lyric.Syllable.class, syllable ->
                assertThat(syllable.end()).isEqualTo(SyllableEnd.WORD_END)));
        assertThat(lyrics).hasSize(Script.values().length);
        assertThat(loaded.report().changes()).containsExactly(songEndEntry(FIRST_LINE));
    }

    @Test
    void testALoadReportsEachKindOfEntryInTheOrderOfTheRepairs() throws RefusedSongException {
        var lastNote = withLyric(
            syllable("z", SyllableEnd.CONTINUES), Script.BENGALI,
            new Lyric.Syllable(text("z"), SyllableEnd.MELISMA));
        var repeatLine = oneLine(
            syllable("a", SyllableEnd.CONTINUES), repeatRight(), syllable("b", SyllableEnd.WORD_END)).getFirst();
        var shortenedLine = oneLine(
            syllable("a", SyllableEnd.MELISMA), pairedGrace(stopCarrier()), crotchet()).getFirst();
        var droppedLine = oneLine(
            pairedGrace(new Lyric.Syllable(text("la"), SyllableEnd.CONTINUES)),
            syllable("ta", SyllableEnd.WORD_END), syllable("ma", SyllableEnd.WORD_END)).getFirst();
        var lastLine = oneLine(crotchet(), lastNote).getFirst();

        var loaded = loadSong(repeatLine, shortenedLine, droppedLine, lastLine);

        assertThat(loaded.report().changes()).containsExactly(
            chainsEndedEntry(FIRST_LINE),
            songEndEntry(LAST_LINE),
            melismaEndedEntry(LAST_LINE),
            shortenedEntry(SECOND_LINE),
            syllableDroppedEntry(THIRD_LINE),
            wordCutEntry(THIRD_LINE));
    }

    static Stream<Named<LoadCase>> repeatCases() {
        return inEachScript(script -> Stream.concat(
            REPEATS.stream().flatMap(repeat -> repeatCasesAt(script, repeat)),
            Stream.of(new LoadCase(script, "each line a repeat changed is reported once, in line order",
                List.of(
                    line -> {
                        line.append(syllable(script, "a", SyllableEnd.CONTINUES));
                        line.append(repeatRight());
                        line.append(syllable(script, "b", SyllableEnd.WORD_END));
                    },
                    line -> {
                        line.append(syllable(script, "a", SyllableEnd.MELISMA));
                        line.append(repeatRight());
                        line.append(carrier(script, Lyric.Carrier.Kind.MELISMA_END));
                    },
                    line -> line.append(crotchet())),
                List.of(List.of("a", "", "b"), List.of("a", "", ""), List.of("", "")),
                List.of(chainsEndedEntry(FIRST_LINE), chainsEndedEntry(SECOND_LINE))),
            new LoadCase(script, "a word that continues to a repeat that starts the next line is reported on the first line only",
                List.of(
                    line -> line.append(syllable(script, "a", SyllableEnd.CONTINUES)),
                    line -> {
                        line.append(repeatLeft());
                        line.append(syllable(script, "b", SyllableEnd.WORD_END));
                    }),
                List.of(List.of("a"), List.of("", "b", "")),
                List.of(chainsEndedEntry(FIRST_LINE))),
            new LoadCase(script, "a melisma that runs from a line ending in a repeat into the next line is reported on both lines",
                List.of(
                    line -> {
                        line.append(syllable(script, "a", SyllableEnd.MELISMA));
                        line.append(repeatRight());
                    },
                    line -> line.append(carrier(script, Lyric.Carrier.Kind.MELISMA_END))),
                List.of(List.of("a", ""), List.of("", "")),
                List.of(chainsEndedEntry(FIRST_LINE), chainsEndedEntry(SECOND_LINE))))));
    }

    private static Stream<LoadCase> repeatCasesAt(Script script, Supplier<BarElement> repeat) {
        var type = repeat.get().getType();

        return Stream.of(
            new LoadCase(script, "a word that continues across a " + type + " ends before it",
                oneLine(
                    syllable(script, "a", SyllableEnd.CONTINUES), repeat.get(),
                    syllable(script, "b", SyllableEnd.WORD_END)),
                List.of(List.of("a", "", "b", "")),
                List.of(chainsEndedEntry(FIRST_LINE))),
            new LoadCase(script, "a compound word that continues across a " + type + " ends before it",
                oneLine(
                    syllable(script, "a", SyllableEnd.CONTINUES_COMPOUND), repeat.get(),
                    syllable(script, "b", SyllableEnd.WORD_END)),
                List.of(List.of("a", "", "b", "")),
                List.of(chainsEndedEntry(FIRST_LINE))),
            new LoadCase(script, "a melisma that runs across a " + type + " ends before it",
                oneLine(
                    syllable(script, "a", SyllableEnd.MELISMA), repeat.get(),
                    carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                List.of(List.of("a", "", "", "")),
                List.of(chainsEndedEntry(FIRST_LINE))),
            new LoadCase(script, "a word ended on a paired grace note before a " + type
                + " sustains a melisma that stops on the host",
                oneLine(
                    pairedGrace(script, new Lyric.Syllable(text("a"), SyllableEnd.CONTINUES)),
                    crotchet(), repeat.get(), syllable(script, "b", SyllableEnd.WORD_END)),
                List.of(List.of("a_", "|", "", "b", "")),
                List.of(chainsEndedEntry(FIRST_LINE))),
            new LoadCase(script, "a compound word ended on a paired grace note before a " + type
                + " sustains a melisma that stops on the host",
                oneLine(
                    pairedGrace(script, new Lyric.Syllable(text("a"), SyllableEnd.CONTINUES_COMPOUND)),
                    crotchet(), repeat.get(), syllable(script, "b", SyllableEnd.WORD_END)),
                List.of(List.of("a_", "|", "", "b", "")),
                List.of(chainsEndedEntry(FIRST_LINE))));
    }

    static Stream<Named<LoadCase>> songEndCases() {
        return inEachScript(LyricLoadPassTest::songEndCasesIn);
    }

    private static Stream<LoadCase> songEndCasesIn(Script script) {
        return Stream.of(
            new LoadCase(script, "a word whose next syllable follows stays open and gives no entry",
                oneLine(syllable(script, "a", SyllableEnd.CONTINUES), syllable(script, "b", SyllableEnd.WORD_END)),
                List.of(List.of("a-", "b", "")), List.of()),
            new LoadCase(script, "a word whose gap of empty notes a later syllable fills stays open and gives no entry",
                oneLine(
                    syllable(script, "a", SyllableEnd.CONTINUES), crotchet(), crotchet(),
                    syllable(script, "b", SyllableEnd.WORD_END)),
                List.of(List.of("a-", "-", "-", "b", "")), List.of()),
            new LoadCase(script, "a word that the last syllable continues with a hyphen ends on it",
                oneLine(syllable(script, "a", SyllableEnd.CONTINUES)),
                List.of(List.of("a", "")), List.of(songEndEntry(FIRST_LINE))),
            new LoadCase(script, "a word that the last syllable continues with a compound join ends on it",
                oneLine(syllable(script, "a", SyllableEnd.CONTINUES_COMPOUND)),
                List.of(List.of("a", "")), List.of(songEndEntry(FIRST_LINE))),
            new LoadCase(script, "a word whose last syllable is on an earlier line ends on the line of that syllable",
                List.of(
                    line -> line.append(syllable(script, "a", SyllableEnd.CONTINUES)),
                    line -> line.append(crotchet())),
                List.of(List.of("a"), List.of("", "")), List.of(songEndEntry(FIRST_LINE))),
            new LoadCase(script, "a word ended on a paired grace note sustains a melisma that stops on the host",
                oneLine(
                    pairedGrace(script, new Lyric.Syllable(text("a"), SyllableEnd.CONTINUES)), crotchet()),
                List.of(List.of("a_", "|", "")), List.of(songEndEntry(FIRST_LINE))),
            new LoadCase(script, "a melisma that stops on its last carrier stays as it is and gives no entry",
                oneLine(
                    syllable(script, "a", SyllableEnd.MELISMA), carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                List.of(List.of("a_", "|", "")), List.of()),
            new LoadCase(script, "a melisma whose last carrier continues stops on that carrier",
                oneLine(syllable(script, "a", SyllableEnd.MELISMA), carrier(script, Lyric.Carrier.Kind.MELISMA)),
                List.of(List.of("a_", "|", "")), List.of(melismaEndedEntry(FIRST_LINE))),
            new LoadCase(script, "a melisma with no carrier ends its syllable's word",
                oneLine(syllable(script, "a", SyllableEnd.MELISMA)),
                List.of(List.of("a", "")), List.of(melismaEndedEntry(FIRST_LINE))),
            new LoadCase(script, "a melisma whose last carrier is on an earlier line stops on the line of that carrier",
                List.of(
                    line -> {
                        line.append(syllable(script, "a", SyllableEnd.MELISMA));
                        line.append(carrier(script, Lyric.Carrier.Kind.MELISMA));
                    },
                    line -> line.append(crotchet())),
                List.of(List.of("a_", "|"), List.of("", "")), List.of(melismaEndedEntry(FIRST_LINE))),
            new LoadCase(script, "a melisma whose last carrier is on a paired grace note ends on the lyric before it",
                oneLine(
                    syllable(script, "a", SyllableEnd.MELISMA),
                    pairedGrace(script, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA)),
                    crotchet()),
                List.of(List.of("a", "", "", "")),
                List.of(melismaEndedEntry(FIRST_LINE), shortenedEntry(FIRST_LINE))));
    }

    static Stream<Named<LoadCase>> pairedGraceCases() {
        return inEachScript(LyricLoadPassTest::pairedGraceCasesIn);
    }

    private static Stream<LoadCase> pairedGraceCasesIn(Script script) {
        return Stream.of(
            new LoadCase(script, "a melisma from a grace syllable over its host ends on the host",
                oneLine(melismaStoppingOnAPairedGraceNote(script).toArray(StaffElement[]::new)),
                List.of(List.of("strei_", "|", "", "", "")),
                List.of(shortenedEntry(FIRST_LINE))),
            new LoadCase(script, "a melisma over several notes ends on the last carrier before the grace note",
                oneLine(
                    syllable(script, "Sat", SyllableEnd.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA),
                    pairedGrace(script, stopCarrier()),
                    crotchet()),
                List.of(List.of("Sat_", "~", "|", "", "", "")),
                List.of(shortenedEntry(FIRST_LINE))),
            new LoadCase(script, "a melisma from the note just before the grace note becomes a plain word end",
                oneLine(syllable(script, "a", SyllableEnd.MELISMA), pairedGrace(script, stopCarrier()), crotchet()),
                List.of(List.of("a", "", "", "")),
                List.of(shortenedEntry(FIRST_LINE))),
            new LoadCase(script,
                "a melisma that stops on a grace note is shortened before the host's syllable moves onto it",
                oneLine(
                    syllable(script, "a", SyllableEnd.MELISMA),
                    pairedGrace(script, stopCarrier()),
                    syllable(script, "b", SyllableEnd.WORD_END),
                    crotchet()),
                List.of(List.of("a", "b_", "|", "", "")),
                List.of(shortenedEntry(FIRST_LINE))),
            new LoadCase(script,
                "a melisma that a host's syllable cuts off on a grace note is shortened, and the syllable moves",
                oneLine(
                    syllable(script, "a", SyllableEnd.MELISMA),
                    pairedGrace(script, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA)),
                    syllable(script, "b", SyllableEnd.WORD_END)),
                List.of(List.of("a", "b_", "|", "")),
                List.of(shortenedEntry(FIRST_LINE))),
            new LoadCase(script, "a stop that moves onto an earlier paired grace note moves on again",
                oneLine(
                    syllable(script, "a", SyllableEnd.MELISMA),
                    pairedGrace(script, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA)),
                    crotchet(),
                    pairedGrace(script, stopCarrier()),
                    crotchet()),
                List.of(List.of("a", "", "", "", "", "")),
                List.of(shortenedEntry(FIRST_LINE))),
            new LoadCase(script, "each line a shortening changed is reported once, in line order",
                List.of(
                    line -> {
                        line.append(syllable(script, "a", SyllableEnd.MELISMA));
                        line.append(carrier(script, Lyric.Carrier.Kind.MELISMA));
                    },
                    line -> {
                        line.append(pairedGrace(script, stopCarrier()));
                        line.append(crotchet());
                    },
                    line -> line.append(crotchet())),
                List.of(List.of("a_", "|"), List.of("", ""), List.of("", "")),
                List.of(shortenedEntry(FIRST_LINE), shortenedEntry(SECOND_LINE))));
    }

    static Stream<Named<LoadCase>> graceHostCases() {
        return inEachScript(LyricLoadPassTest::graceHostCasesIn);
    }

    private static Stream<LoadCase> graceHostCasesIn(Script script) {
        return Stream.of(
            new LoadCase(script, "a word-final syllable on a paired grace note holds a melisma over its empty host",
                oneLine(
                    pairedGrace(script, new Lyric.Syllable(text("a"), SyllableEnd.WORD_END)),
                    crotchet(), crotchet()),
                List.of(List.of("a_", "|", "", "")), List.of()),
            new LoadCase(script,
                "a host's word-final syllable moves onto its empty grace note and holds a melisma over it",
                oneLine(pairedGrace(script, null), syllable(script, "a", SyllableEnd.WORD_END), crotchet()),
                List.of(List.of("a_", "|", "", "")), List.of()),
            new LoadCase(script,
                "a host's melisma moves onto its empty grace note and ends on the note it ended on before",
                oneLine(
                    pairedGrace(script, null),
                    syllable(script, "la", SyllableEnd.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                List.of(List.of("la_", "~", "~", "|", "")), List.of()),
            new LoadCase(script,
                "a host's continuing syllable moves onto its empty grace note and leaves the host empty",
                oneLine(
                    pairedGrace(script, null),
                    syllable(script, "hal", SyllableEnd.CONTINUES),
                    syllable(script, "lu", SyllableEnd.WORD_END)),
                List.of(List.of("hal-", "", "lu", "")), List.of()),
            new LoadCase(script, "a host's syllable moves onto a grace note that holds only a word carrier",
                oneLine(
                    syllable(script, "hal", SyllableEnd.CONTINUES),
                    pairedGrace(script, new Lyric.Carrier(Lyric.Carrier.Kind.HYPHEN)),
                    syllable(script, "lu", SyllableEnd.WORD_END),
                    crotchet()),
                List.of(List.of("hal-", "lu_", "|", "", "")), List.of()),
            new LoadCase(script, "a host's syllable moves onto a grace note that holds only a compound word carrier",
                oneLine(
                    syllable(script, "hal", SyllableEnd.CONTINUES_COMPOUND),
                    pairedGrace(script, new Lyric.Carrier(Lyric.Carrier.Kind.COMPOUND)),
                    syllable(script, "lu", SyllableEnd.WORD_END),
                    crotchet()),
                List.of(List.of("hal--", "lu_", "|", "", "")), List.of()),
            new LoadCase(script, "a host's syllable is deleted when its grace note holds a word-final one",
                oneLine(
                    pairedGrace(script, new Lyric.Syllable(text("la"), SyllableEnd.WORD_END)),
                    syllable(script, "ta", SyllableEnd.WORD_END)),
                List.of(List.of("la_", "|", "")), List.of(syllableDroppedEntry(FIRST_LINE))),
            new LoadCase(script,
                "a word that continues from a grace note onto its host's deleted syllable ends on the grace note",
                oneLine(
                    pairedGrace(script, new Lyric.Syllable(text("la"), SyllableEnd.CONTINUES)),
                    syllable(script, "ta", SyllableEnd.WORD_END),
                    syllable(script, "ma", SyllableEnd.WORD_END)),
                List.of(List.of("la_", "|", "ma", "")),
                List.of(syllableDroppedEntry(FIRST_LINE), wordCutEntry(FIRST_LINE))),
            new LoadCase(script,
                "a word that continues onto the deleted syllable of the song's last note ends on the grace note",
                oneLine(
                    pairedGrace(script, new Lyric.Syllable(text("la"), SyllableEnd.CONTINUES)),
                    syllable(script, "ta", SyllableEnd.WORD_END)),
                List.of(List.of("la_", "|", "")),
                List.of(syllableDroppedEntry(FIRST_LINE), wordCutEntry(FIRST_LINE))),
            new LoadCase(script, "a host's deleted syllable takes the carriers of its melisma with it",
                oneLine(
                    pairedGrace(script, new Lyric.Syllable(text("la"), SyllableEnd.WORD_END)),
                    syllable(script, "ta", SyllableEnd.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA),
                    carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                List.of(List.of("la_", "|", "", "", "")), List.of(syllableDroppedEntry(FIRST_LINE))),
            new LoadCase(script, "a host's deleted syllable takes the carriers of its word with it",
                oneLine(
                    pairedGrace(script, new Lyric.Syllable(text("la"), SyllableEnd.WORD_END)),
                    syllable(script, "ta", SyllableEnd.CONTINUES),
                    crotchet(),
                    syllable(script, "ma", SyllableEnd.WORD_END)),
                List.of(List.of("la_", "|", "", "ma", "")), List.of(syllableDroppedEntry(FIRST_LINE))),
            new LoadCase(script,
                "a host's deleted melisma whose carriers run onto the next line is reported on the first line only",
                List.of(
                    line -> {
                        line.append(pairedGrace(script, new Lyric.Syllable(text("la"), SyllableEnd.WORD_END)));
                        line.append(syllable(script, "ta", SyllableEnd.MELISMA));
                    },
                    line -> {
                        line.append(carrier(script, Lyric.Carrier.Kind.MELISMA));
                        line.append(carrier(script, Lyric.Carrier.Kind.MELISMA_END));
                    }),
                List.of(List.of("la_", "|"), List.of("", "", "")),
                List.of(syllableDroppedEntry(FIRST_LINE))),
            new LoadCase(script, "a melisma that began before an empty paired grace note keeps its stop on the host",
                oneLine(
                    syllable(script, "ma", SyllableEnd.MELISMA),
                    pairedGrace(script, null),
                    carrier(script, Lyric.Carrier.Kind.MELISMA_END)),
                List.of(List.of("ma_", "", "|", "")), List.of()),
            new LoadCase(script, "a host's syllable moves onto its empty grace note inside a word",
                oneLine(
                    syllable(script, "ma", SyllableEnd.CONTINUES),
                    pairedGrace(script, null),
                    syllable(script, "ta", SyllableEnd.WORD_END)),
                List.of(List.of("ma-", "ta_", "|", "")), List.of()));
    }

    private static List<LineBuilder> oneLine(StaffElement... elements) {
        return List.of(line -> List.of(elements).forEach(line::append));
    }

    private static Lyric stopCarrier() {
        return new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END);
    }

    private static ReportedChange chainsEndedEntry(int lineIndex) {
        return entry(ChangeHeading.LYRIC_CHAINS_ENDED, ChangeReason.General.LYRIC_CHAIN_ACROSS_REPEAT, lineIndex);
    }

    private static ReportedChange songEndEntry(int lineIndex) {
        return entry(ChangeHeading.WORDS_ENDED, ChangeReason.General.WORD_AT_SONG_END, lineIndex);
    }

    private static ReportedChange melismaEndedEntry(int lineIndex) {
        return entry(ChangeHeading.MELISMAS_ENDED, ChangeReason.General.MELISMA_AT_SONG_END, lineIndex);
    }

    private static ReportedChange shortenedEntry(int lineIndex) {
        return entry(ChangeHeading.MELISMAS_SHORTENED, ChangeReason.General.MELISMA_ON_GRACE_NOTE, lineIndex);
    }

    private static ReportedChange syllableDroppedEntry(int lineIndex) {
        return entry(ChangeHeading.LYRICS_REMOVED, ChangeReason.General.SYLLABLES_NOT_PLACED, lineIndex);
    }

    private static ReportedChange wordCutEntry(int lineIndex) {
        return entry(ChangeHeading.WORDS_ENDED, ChangeReason.General.WORD_CUT, lineIndex);
    }

    private static ReportedChange entry(ChangeHeading heading, ChangeReason reason, int lineIndex) {
        return new ReportedChange(heading, reason, new LineRange(lineIndex, lineIndex));
    }
}
