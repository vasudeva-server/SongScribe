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

package songscribe.io;

import java.net.URISyntaxException;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Fixtures;
import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.LineRange;
import songscribe.dom.LyricNotes;
import songscribe.dom.ReportedChange;
import songscribe.dom.SongFactory.LineBuilder;
import songscribe.dom.SongFactory.LoadBuild;
import songscribe.dom.SongLoad;
import songscribe.dom.StrandedKeyChangeException;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.notation;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.SongFactory.addLines;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.noMarks;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * {@link LegacyLyricsImporter}: where the syllables of a legacy {@code <lyrics>} blob land. Each
 * expected lyric is written in the notation of {@link LyricNotes#notation(Line)}.
 */
class LegacyLyricsImporterTest extends UnitTest {

    private static final String JATRA_PATHE = "jatra-pathe";

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    /**
     * The corpus is {@code examples/Jatra Pathe.mssw} as the pre-2.0 program spelled it: every
     * token of the blob, empty or not, takes the next note or grace note, and an underscore that
     * closes a syllable and leads to a word takes one more note. Each grace note here has a
     * glissando, so the note after it holds no syllable of its own.
     */
    @Test
    void testJatraPatheSyllablesLandWhereThePreTwoProgramPutThem() throws URISyntaxException {
        var result = SongLoader.load(Fixtures.legacyFile(JATRA_PATHE));

        assertThat(result).isInstanceOf(SongLoadResult.Success.class);
        var success = (SongLoadResult.Success) result;
        var song = success.song();

        var expected = List.of(
            List.of("Ja-", "tra", "pa-", "the", "na-", "", "i-", "ba", "pe-", "lam", "to-", "mar", "pra-",
                "bhu", "de-", "-", "-", "-", "kha"),
            List.of("Bhak-", "ti", "ba-", "re", "kar-", "", "bo", "sma-", "ran", "to-", "mar", "pra-", "bhu",
                "re-", "-", "-", "-", "kha"),
            List.of("My", "Lord_", "|", "on", "my", "way_", "|", "to", "the", "goa-", "", "l", "if", "I",
                "see_", "|", "You", "not_", "|"),
            List.of("No", "harm", "no", "harm", "no_", "~", "|", "harm", "with", "a", "de-", "vo-", "-",
                "tion--", "heart_", "|"),
            List.of("I", "shall", "re-", "mem-", "-", "ber", "You_", "~", "|", "and", "Your", "foo-", "-", "t-",
                "steps", ""));

        assertThat(notation(song)).containsExactlyElementsOf(expected);
        assertThat(success.report().changes())
            .as("no syllable is dropped")
            .extracting(ReportedChange::heading)
            .doesNotContain(ChangeHeading.LYRICS_REMOVED);
    }

    private record SlotCase(String description, List<String> notations, String blob, List<List<String>> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<SlotCase> slotCases() {
        return Stream.of(
            new SlotCase("a space ends a word", List.of("N N"), "a b", List.of(List.of("a", "b"))),
            new SlotCase("a hyphen continues a word", List.of("N N"), "a-b", List.of(List.of("a-", "b"))),
            new SlotCase("a double hyphen continues a compound word", List.of("N N"), "a--b",
                List.of(List.of("a--", "b"))),
            new SlotCase("an underscore before a space holds a melisma over one note", List.of("N N N"), "a_ b",
                List.of(List.of("a_", "|", "b"))),
            new SlotCase("each further underscore holds the melisma over one more note", List.of("N N N N"),
                "a__ b", List.of(List.of("a_", "~", "|", "b"))),
            new SlotCase("an underscore before a word continues the word over one empty note",
                List.of("N N N"), "a_b", List.of(List.of("a-", "", "b"))),
            new SlotCase("underscores after a hyphen pass the word under one empty note each",
                List.of("N N N N"), "a-__b", List.of(List.of("a-", "", "", "b"))),
            new SlotCase("a second space leaves one note empty", List.of("N N N"), "a  b",
                List.of(List.of("a", "", "b"))),
            new SlotCase("rests and barlines take no token", List.of("N R | N"), "a b",
                List.of(List.of("a", "", "", "b"))),
            new SlotCase("a hyphen at a line end continues the word on the next line", List.of("N N", "N"),
                "a b-\nc", List.of(List.of("a", "b-"), List.of("c"))),
            new SlotCase("a line that starts with an underscore continues the melisma of the line before",
                List.of("N N", "N N"), "a b_\n_ c", List.of(List.of("a", "b_"), List.of("|", "c"))),
            new SlotCase("a melisma that reaches no note before its line ends is a plain word end",
                List.of("N", "N"), "a_\nb", List.of(List.of("a"), List.of("b"))),
            new SlotCase("an empty blob line leaves its score line without lyrics", List.of("N", "N", "N"),
                "a\n\nb", List.of(List.of("a"), List.of(""), List.of("b"))),
            new SlotCase("a blob line past the last score line is ignored", List.of("N"), "a\nb",
                List.of(List.of("a"))));
    }

    /**
     * The corpus is the pre-2.0 program's spelling of a {@code <lyrics>} blob, the same corpus
     * {@link #testJatraPatheSyllablesLandWhereThePreTwoProgramPutThem} reads from a file.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("slotCases")
    void testEachTokenTakesTheNextNote(SlotCase testCase) {
        var song = compactSong(Key.NO_ACCIDENTALS,testCase.notations().toArray(String[]::new));

        song.withoutMutationTracking(() ->
            LegacyLyricsImporter.importLegacyLyrics(song.getLines(), testCase.blob(), new ReaderChanges()));

        assertThat(notation(song)).containsExactlyElementsOf(testCase.expected());
    }

    @Test
    void testASyllableOnTheNoteAfterAPairedGraceNoteIsDroppedAndReported() throws StrandedKeyChangeException {
        var loaded = SongLoad.<LoadBuild, RuntimeException, RuntimeException>run(song -> {
            addLines(song, line -> {
                line.append(pairedGrace(null));
                line.append(crotchet());
                line.append(crotchet());
            });

            var changes = new ReaderChanges();
            LegacyLyricsImporter.importLegacyLyrics(song.getLines(), "a b c", changes);
            changes.reportTo(song);

            return new LoadBuild(noMarks());
        });

        // The load, not the importer, carries a word-final grace syllable over its host and adds
        // the song's terminal barline.
        assertThat(notation(loaded.song())).containsExactly(List.of("a_", "|", "c", ""));
        assertThat(loaded.report().changes())
            .extracting(ReportedChange::heading)
            .containsExactly(ChangeHeading.LYRICS_REMOVED);
    }

    private record DanglingWordCase(
        String description, List<LineBuilder> lines, String blob, List<List<String>> expected,
        List<ReportedChange> report) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<DanglingWordCase> danglingWordCases() {
        LineBuilder twoNotes = line -> {
            line.append(crotchet());
            line.append(crotchet());
        };
        LineBuilder oneNote = line -> line.append(crotchet());
        LineBuilder threeNotes = line -> {
            line.append(crotchet());
            line.append(crotchet());
            line.append(crotchet());
        };
        LineBuilder noteThenPairedGraceAndHost = line -> {
            line.append(crotchet());
            line.append(pairedGrace(null));
            line.append(crotchet());
            line.append(crotchet());
        };
        LineBuilder pairedGraceAndHostThenNote = line -> {
            line.append(pairedGrace(null));
            line.append(crotchet());
            line.append(crotchet());
        };

        // The load adds the terminal barline, which each last line shows as its final "".
        return Stream.of(
            new DanglingWordCase("a word whose next syllable is kept stays open and gives no entry",
                List.of(twoNotes), "a-b", List.of(List.of("a-", "b", "")), List.of()),
            new DanglingWordCase("a syllable with no note left in its line is dropped, and the word before it ends",
                List.of(twoNotes, oneNote), "a b-c\nd", List.of(List.of("a", "b"), List.of("d", "")),
                List.of(syllableEntry(FIRST_LINE), wordEntry(FIRST_LINE))),
            new DanglingWordCase(
                "a syllable on the host of a paired grace note is dropped, and the word before it ends",
                List.of(noteThenPairedGraceAndHost), "a- c d", List.of(List.of("a", "", "", "d", "")),
                List.of(syllableEntry(FIRST_LINE), wordEntry(FIRST_LINE))),
            new DanglingWordCase(
                "a syllable dropped on a later line ends the word on the line of the syllable before it",
                List.of(twoNotes, pairedGraceAndHostThenNote), "a b-\n c d",
                List.of(List.of("a", "b"), List.of("", "", "d", "")),
                List.of(syllableEntry(SECOND_LINE), wordEntry(FIRST_LINE))),
            new DanglingWordCase("a syllable with no text is dropped, and the word before it ends",
                List.of(threeNotes), "a-\t b", List.of(List.of("a", "", "b", "")),
                List.of(syllableEntry(FIRST_LINE), wordEntry(FIRST_LINE))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("danglingWordCases")
    void testAWordWithNoKeptNextSyllableEndsOnItsLastKeptSyllable(DanglingWordCase testCase)
        throws StrandedKeyChangeException {
        var loaded = SongLoad.<LoadBuild, RuntimeException, RuntimeException>run(song -> {
            addLines(song, testCase.lines().toArray(LineBuilder[]::new));

            var changes = new ReaderChanges();
            LegacyLyricsImporter.importLegacyLyrics(song.getLines(), testCase.blob(), changes);
            changes.reportTo(song);

            return new LoadBuild(noMarks());
        });

        assertThat(notation(loaded.song())).containsExactlyElementsOf(testCase.expected());
        assertThat(loaded.report().changes()).containsExactlyElementsOf(testCase.report());
    }

    private static ReportedChange syllableEntry(int lineIndex) {
        return new ReportedChange(
            ChangeHeading.LYRICS_REMOVED, Strings.get(Strings.REPORT_SYLLABLES_DETAIL),
            new LineRange(lineIndex, lineIndex));
    }

    private static ReportedChange wordEntry(int lineIndex) {
        return new ReportedChange(
            ChangeHeading.WORDS_ENDED, Strings.get(Strings.REPORT_WORDS_DETAIL), new LineRange(lineIndex, lineIndex));
    }
}
