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
import java.util.function.Consumer;
import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.LineStarts.Toggle;
import songscribe.dom.PendingMarks.LineStartMarks;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.FragmentPasteFactory.captured;
import static songscribe.dom.FragmentPasteFactory.land;
import static songscribe.dom.FragmentPasteFactory.readyPaste;
import static songscribe.dom.LineStartNotation.elements;
import static songscribe.dom.LineStartNotation.marked;
import static songscribe.dom.LineStartNotation.notation;
import static songscribe.dom.LineStartNotation.song;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.barTypesBeforeTheSongsEnd;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.graceQuaver;

/**
 * The rules of {@link LineStarts}: what {@link LineStarts#toggleAt} answers, what an edit and a load
 * leave of the line starts and of the barlines in front of them, which edits lose a line start, and that
 * one undo restores the song. Every song is in the notation of {@link LineStartNotation}.
 */
class LineStartsTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    private static final LyricEdit ERASE = new LyricEdit.Write(new LyricWrite.Erase());

    /** Two lines of the lyrics; the second starts at the fourth element. */
    private static final String TWO_LINE_STARTS = "*N=a N=b | *N=c N=d";

    /** Two lines of the lyrics; the second starts at the rest, which is the fourth element. */
    private static final String LINE_START_AT_REST = "*N=a N=b | *R N=c N=d";

    private static final int LINE_START_INDEX = 3;

    /** In {@link #LINE_START_AT_REST}, the syllable behind the rest. */
    private static final int LYRIC_START_INDEX = 4;

    /**
     * @param lines   the song; the element with {@code ^} is the one that is asked about
     * @param arrange puts spans on the song
     */
    private record ToggleCase(
        String description, List<String> lines, Consumer<Song> arrange, Toggle expected
    ) {

        static ToggleCase of(String description, Toggle expected, String... lines) {
            return new ToggleCase(description, List.of(lines), song -> {}, expected);
        }

        ToggleCase with(Consumer<Song> arrange) {
            return new ToggleCase(description, lines, arrange, expected);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("toggleCases")
    void testAToggleStartsOnlyWhereAWordStartHasRoomForItsTextAndItsBarline(ToggleCase testCase) {
        var lines = testCase.lines().toArray(String[]::new);
        var song = song(lines);
        testCase.arrange().accept(song);
        var position = marked(lines).in(song);

        assertThat(LineStarts.toggleAt(position.run(), position.index())).isEqualTo(testCase.expected());
    }

    static Stream<ToggleCase> toggleCases() {
        return Stream.of(wordStartCases(), openingCases(), restCases(), moveCases(), spanCases(), neighborCases())
            .flatMap(cases -> cases);
    }

    private static Stream<ToggleCase> wordStartCases() {
        return Stream.of(
            ToggleCase.of("a word start with two syllables before it", Toggle.STARTS, "*N=a N=b ^N=c N=d"),
            ToggleCase.of("the first syllable of a longer word", Toggle.STARTS, "*N=a N=b ^N=c- N=d"),
            ToggleCase.of("a grace note", Toggle.STARTS, "*N=a N=b ^g/=c_ N=| N=d"),
            ToggleCase.of("a line start behind a barline", Toggle.STOPS, "*N=a N=b | ^*N=c N=d"),
            ToggleCase.of("a line start with no syllable", Toggle.STOPS, "*N=a N=b | ^*N N=c"),
            ToggleCase.of("a carrier of a word", Toggle.REFUSED, "*N=a N=b- ^N=- N=c"),
            ToggleCase.of("a carrier of a melisma", Toggle.REFUSED, "*N=a N=b_ ^N=~ N=|"),
            ToggleCase.of("the end of a melisma", Toggle.REFUSED, "*N=a N=b_ ^N=| N=c"),
            ToggleCase.of("a later syllable of a word", Toggle.REFUSED, "*N=a N=b- ^N=c N=d"),
            ToggleCase.of("a later syllable of a word that began on the line before",
                Toggle.REFUSED, "*N=a N=b-", "^N=c N=d"),
            ToggleCase.of("a word start in one script inside a word in the other",
                Toggle.REFUSED, "*N=a;a N=b;b- ^N=c;c N=d;d"),
            ToggleCase.of("a word start in one script inside a melisma in the other",
                Toggle.REFUSED, "*N=a;a N=b;b_ ^N=c;| N=d;d"),
            ToggleCase.of("a note with no lyric", Toggle.REFUSED, "*N=a N=b ^N N=c"),
            ToggleCase.of("a barline", Toggle.REFUSED, "*N=a N=b ^| N=c"));
    }

    private static Stream<ToggleCase> openingCases() {
        return Stream.of(
            ToggleCase.of("the first syllable of the song", Toggle.REFUSED, "^*N=a N=b"),
            ToggleCase.of("an opening note with no syllable", Toggle.REFUSED, "^*N | *N=a N=b"),
            ToggleCase.of("a rest that opens the song", Toggle.REFUSED, "^*R N=a N=b"),
            ToggleCase.of("a second rest in the opening of the song", Toggle.REFUSED, "*R ^R N=a N=b"),
            ToggleCase.of("the first syllable of the song, behind a rest", Toggle.REFUSED, "*R ^N=a N=b"),
            ToggleCase.of("the first syllable of the song, behind a rest and a barline",
                Toggle.REFUSED, "*R | ^N=a N=b"),
            ToggleCase.of("the first syllable of the song, on the line behind a rest",
                Toggle.REFUSED, "*R", "^N=a N=b"),
            ToggleCase.of("the first syllable of the song, behind a note with no syllable",
                Toggle.REFUSED, "*N ^N=a N=b"),
            ToggleCase.of("a line start that is the first syllable of the song, behind a rest",
                Toggle.STOPS, "*R | ^*N=a N=b"));
    }

    private static Stream<ToggleCase> restCases() {
        return Stream.of(
            ToggleCase.of("a rest in front of a word start", Toggle.STARTS, "*N=a N=b ^R N=c N=d"),
            ToggleCase.of("a rest with another rest and one breath mark in front of a word start",
                Toggle.STARTS, "*N=a N=b ^R B R N=c N=d"),
            ToggleCase.of("a rest with two breath marks in front of a word start",
                Toggle.REFUSED, "*N=a N=b ^R B R B N=c N=d"),
            ToggleCase.of("a rest with a barline in front of a word start",
                Toggle.REFUSED, "*N=a N=b ^R | N=c N=d"),
            ToggleCase.of("a rest in front of a later syllable of a word",
                Toggle.REFUSED, "*N=a N=b- ^R N=c N=d"),
            ToggleCase.of("a rest that holds the carrier of a word", Toggle.REFUSED, "*N=a N=b- ^R=- N=c N=d"),
            ToggleCase.of("a rest that a melisma passes through",
                Toggle.REFUSED, "*N=a N=b_ ^R N=| N=c N=d"),
            ToggleCase.of("a rest that holds the carrier of a melisma",
                Toggle.REFUSED, "*N=a N=b_ ^R=~ N=| N=c N=d"),
            ToggleCase.of("a rest that a melisma ends on, in front of a word start",
                Toggle.REFUSED, "*N=a N=b_ ^R=| N=c N=d"),
            ToggleCase.of("a rest with a rest that a melisma ends on between it and a word start",
                Toggle.REFUSED, "*N=a N=b_ ^R R=| N=c N=d"),
            ToggleCase.of("a rest behind one that a melisma ends on, in front of a word start",
                Toggle.STARTS, "*N=a N=b_ R=| ^R N=c N=d"),
            ToggleCase.of("a rest in front of a note with no lyric", Toggle.REFUSED, "*N=a N=b ^R N N=c"),
            ToggleCase.of("a rest at the end of a line, in front of a word start on the next one",
                Toggle.REFUSED, "*N=a N=b ^R", "N=c N=d"));
    }

    private static Stream<ToggleCase> moveCases() {
        return Stream.of(
            ToggleCase.of("a rest that starts a line", Toggle.STOPS, "*N=a N=b | ^*R N=c N=d"),
            ToggleCase.of("the syllable behind a rest that starts a line",
                Toggle.MOVES, "*N=a N=b | *R ^N=c N=d"),
            ToggleCase.of("a second rest behind a rest that starts a line",
                Toggle.MOVES, "*N=a N=b | *R ^R N=c N=d"),
            ToggleCase.of("a note with no lyric behind a rest that starts a line",
                Toggle.MOVES, "*N=a N=b | *R ^N N=c N=d"),
            ToggleCase.of("a breath mark behind a rest that starts a line",
                Toggle.REFUSED, "*N=a N=b | *R ^B N=c N=d"),
            ToggleCase.of("a syllable behind a rest that starts a line, with one syllable from the line start before",
                Toggle.REFUSED, "*N=a | *R ^N=c N=d"));
    }

    private static Stream<ToggleCase> spanCases() {
        Consumer<Song> beam =
            song -> addWithoutTracking(song, () -> beamOver(song.getLine(FIRST_LINE), new ElementRange(2, 3)));
        Consumer<Song> triplet = song -> addWithoutTracking(
            song, () -> tripletOver(song.getLine(FIRST_LINE), new ElementRange(2, 4), NoteValue.EIGHTH));
        Consumer<Song> tripletAtRest = song -> addWithoutTracking(
            song, () -> tripletOver(song.getLine(FIRST_LINE), new ElementRange(3, 5), NoteValue.QUARTER));

        return Stream.of(
            ToggleCase.of("a note inside a beam", Toggle.REFUSED, "*N=a N=b Q=c ^Q=d").with(beam),
            ToggleCase.of("the first note of a beam", Toggle.STARTS, "*N=a N=b ^Q=c Q=d").with(beam),
            ToggleCase.of("a note inside a tuplet", Toggle.REFUSED, "*N=a N=b Q=c ^Q=d Q=e").with(triplet),
            ToggleCase.of("the first note of a tuplet", Toggle.STARTS, "*N=a N=b ^Q=c Q=d Q=e").with(triplet),
            ToggleCase.of("a syllable behind a rest that starts a line, inside one tuplet",
                Toggle.REFUSED, "*N=a N=b | *R ^N=c N=d").with(tripletAtRest),
            ToggleCase.of("the second note of a glissando", Toggle.REFUSED, "*N=a 3/=b ^N=c N=d"),
            ToggleCase.of("the first note of a glissando", Toggle.STARTS, "*N=a N=b ^3/=c N=d"));
    }

    private static Stream<ToggleCase> neighborCases() {
        return Stream.of(
            ToggleCase.of("one syllable from the line start before", Toggle.REFUSED, "*N=a ^N=b N=c"),
            ToggleCase.of("one syllable up to the line start after",
                Toggle.REFUSED, "*N=a N=b ^N=c | *N=d N=e"),
            ToggleCase.of("two syllables up to the line start after",
                Toggle.STARTS, "*N=a N=b ^N=c N=d | *N=e N=f"),
            ToggleCase.of("one syllable up to the end of the song", Toggle.STARTS, "*N=a N=b ^N=c"),
            ToggleCase.of("one syllable from a line start on the line before",
                Toggle.REFUSED, "*N=a", "^N=b N=c"),
            ToggleCase.of("one syllable up to a line start on the line after",
                Toggle.REFUSED, "*N=a N=b ^N=c", "*N=d N=e"),
            ToggleCase.of("two syllables from a line start on the line before",
                Toggle.STARTS, "*N=a N=b", "^N=c N=d"),
            ToggleCase.of("one syllable from the line start before, across a repeat",
                Toggle.REFUSED, "*N=a :| ^N=b N=c"),
            ToggleCase.of("one syllable in one script and two in the other",
                Toggle.REFUSED, "*N=a;a N=b ^N=c;c N=d;d"),
            ToggleCase.of("two syllables in one script and none in the other",
                Toggle.STARTS, "*N=a N=b ^N=c;c N=d;d"),
            ToggleCase.of("no syllable in every script", Toggle.REFUSED, "*N=a N=b | *N N ^N=c N=d"));
    }

    /**
     * One edit, and the song when it closes.
     *
     * @param edit runs inside the modification bracket
     */
    private record EditCase(String description, List<String> before, Consumer<Song> edit, List<String> after) {

        /** An edit of a song of one line. */
        static EditCase of(String description, String before, Consumer<Line> edit, String after) {
            return new EditCase(
                description, List.of(before), song -> edit.accept(song.getLine(FIRST_LINE)), List.of(after));
        }

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("editCases")
    void testAnEditSettlesTheLineStartsAndTheirBarlinesAndOneUndoRestoresTheSong(EditCase testCase) {
        var song = song(testCase.before().toArray(String[]::new));
        var before = SongReading.from(song);

        BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> testCase.edit().accept(song));

            assertThat(notation(song)).isEqualTo(testCase.after());

            assertThat(recorder.edits()).singleElement().satisfies(edit -> {
                edit.undo();
                assertThat(SongReading.from(song)).as("one undo restores the song").isEqualTo(before);

                edit.redo();
                assertThat(notation(song)).as("a redo makes the edit again").isEqualTo(testCase.after());
            });
        });
    }

    static Stream<EditCase> editCases() {
        return Stream.of(
                toggleEdits(), entries(), entriesInsideAnOpening(), changesOfAStartingRest(), lostLineStarts(),
                barsThatStay(), openings())
            .flatMap(cases -> cases);
    }

    private static Stream<EditCase> toggleEdits() {
        return Stream.of(
            EditCase.of("a line start that is set gets a barline",
                "*N=a N=b N=c N=d", placing(2, LinePlace.LINE_START), "*N=a N=b | *N=c N=d"),
            EditCase.of("a line start that is set on a rest gets a barline",
                "*N=a N=b R N=c N=d", placing(2, LinePlace.LINE_START), "*N=a N=b | *R N=c N=d"),
            EditCase.of("a line start that is set behind a repeat gets no barline",
                "*N=a N=b :| N=c N=d", placing(3, LinePlace.LINE_START), "*N=a N=b :| *N=c N=d"),
            EditCase.of("a line start that is set behind the key change of a bar gets no barline",
                "*N=a N=b | K:ONE_SHARP N=c N=d", placing(4, LinePlace.LINE_START),
                "*N=a N=b | K:ONE_SHARP *N=c N=d"),
            new EditCase("a line start that is set on the first element of its line gets no barline",
                List.of("*N=a N=b", "N=c N=d"),
                song -> placing(0, LinePlace.LINE_START).accept(song.getLine(SECOND_LINE)),
                List.of("*N=a N=b", "*N=c N=d")),
            EditCase.of("a line start that is cleared loses its barline",
                TWO_LINE_STARTS, placing(LINE_START_INDEX, LinePlace.IN_LINE), "*N=a N=b N=c N=d"),
            EditCase.of("a line start that is cleared on a rest loses its barline",
                LINE_START_AT_REST, placing(LINE_START_INDEX, LinePlace.IN_LINE), "*N=a N=b R N=c N=d"),
            EditCase.of("a line start that moves from a rest to its syllable gets a barline and leaves the old one",
                LINE_START_AT_REST, toggling(LYRIC_START_INDEX), "*N=a N=b | R | *N=c N=d"));
    }

    private static Stream<EditCase> entries() {
        return Stream.of(
            EditCase.of("a note behind the bar takes the line start",
                TWO_LINE_STARTS, inserting(LINE_START_INDEX, "N"), "*N=a N=b | *N N=c N=d"),
            EditCase.of("a pasted run takes the line start on its first note",
                TWO_LINE_STARTS, inserting(LINE_START_INDEX, "N=x N=y"), "*N=a N=b | *N=x N=y N=c N=d"),
            EditCase.of("a grace note and its host take the line start on the grace note",
                TWO_LINE_STARTS, inserting(LINE_START_INDEX, "g/ N"), "*N=a N=b | *g/ N N=c N=d"),
            EditCase.of("a note behind the key change of a line start takes the line start",
                "*N=a N=b | K:ONE_SHARP *N=c N=d", inserting(4, "N"), "*N=a N=b | K:ONE_SHARP *N N=c N=d"),
            EditCase.of("a rest behind the bar takes the line start, and no barline is added",
                TWO_LINE_STARTS, inserting(LINE_START_INDEX, "R"), "*N=a N=b | *R N=c N=d"),
            new EditCase("a rest before a line start that is first on its line takes the line start",
                List.of("*N=a N=b", "*N=c N=d"),
                song -> inserting(0, "R").accept(song.getLine(SECOND_LINE)),
                List.of("*N=a N=b", "*R N=c N=d")),
            EditCase.of("a pasted rest and note take the line start on the rest",
                TWO_LINE_STARTS, inserting(LINE_START_INDEX, "R N=x"), "*N=a N=b | *R N=x N=c N=d"),
            EditCase.of("a pasted run whose word runs on into another entry takes the line start",
                TWO_LINE_STARTS, inserting(LINE_START_INDEX, "R N=hel- N=lo- N=ing"),
                "*N=a N=b | *R N=hel- N=lo- N=ing N=c N=d"),
            EditCase.of("a note before the bar moves nothing",
                TWO_LINE_STARTS, inserting(2, "N"), "*N=a N=b N | *N=c N=d"));
    }

    private static Stream<EditCase> entriesInsideAnOpening() {
        return Stream.of(
            EditCase.of("a note between a starting rest and its syllable is the new lyric start",
                LINE_START_AT_REST, inserting(LYRIC_START_INDEX, "N"), "*N=a N=b | *R N N=c N=d"),
            EditCase.of("a first breath mark between the two changes nothing",
                LINE_START_AT_REST, inserting(LYRIC_START_INDEX, "B"), "*N=a N=b | *R B N=c N=d"),
            EditCase.of("a barline between the two moves the line start behind it",
                LINE_START_AT_REST, inserting(LYRIC_START_INDEX, "|"), "*N=a N=b | R | *N=c N=d"),
            EditCase.of("a barline between two rests moves the line start onto the second one",
                "*N=a N=b | *R R N=c N=d", inserting(LYRIC_START_INDEX, "|"), "*N=a N=b | R | *R N=c N=d"),
            EditCase.of("a key change between the two moves the line start behind it",
                LINE_START_AT_REST, inserting(LYRIC_START_INDEX, "| K:ONE_SHARP"),
                "*N=a N=b | R | K:ONE_SHARP *N=c N=d"),
            EditCase.of("a second breath mark between the two moves the line start behind it",
                "*N=a N=b | *R B R N=c N=d", inserting(6, "B"), "*N=a N=b | R B R B | *N=c N=d"),
            EditCase.of("a melisma that then ends on the starting rest moves the line start behind it",
                LINE_START_AT_REST, runningMelismaOnto(LINE_START_INDEX), "*N=a N=b_ | R=| | *N=c N=d"),
            EditCase.of("a melisma that then ends on a rest between the two moves the line start behind it",
                "*N=a N=b | *R R N=c N=d", runningMelismaOnto(LYRIC_START_INDEX),
                "*N=a N=b_ | R R=| | *N=c N=d"));
    }

    private static Stream<EditCase> changesOfAStartingRest() {
        return Stream.of(
            EditCase.of("a starting rest that is deleted leaves the line start to its syllable, behind the same bar",
                LINE_START_AT_REST, deleting(ElementRange.single(LINE_START_INDEX)), TWO_LINE_STARTS),
            EditCase.of("the first of two rests that is deleted leaves the line start to the second",
                "*N=a N=b | *R R N=c N=d", deleting(ElementRange.single(LINE_START_INDEX)), LINE_START_AT_REST),
            EditCase.of("a starting rest that becomes a note keeps the line start",
                LINE_START_AT_REST, converting(LINE_START_INDEX, ElementType.QUAVER), "*N=a N=b | *Q N=c N=d"),
            EditCase.of("a starting rest that becomes a bar leaves the line start to its syllable",
                LINE_START_AT_REST, converting(LINE_START_INDEX, ElementType.DOUBLE_BARLINE),
                "*N=a N=b | || *N=c N=d"));
    }

    private static Stream<EditCase> lostLineStarts() {
        return Stream.of(
            EditCase.of("an erased lyric",
                TWO_LINE_STARTS, editingLyric(LINE_START_INDEX, Script.LATIN, ERASE), "*N=a N=b N N=d"),
            EditCase.of("a syllable that becomes a carrier",
                TWO_LINE_STARTS, editingLyric(LINE_START_INDEX, Script.LATIN, new LyricEdit.ExtendMelismaBack()),
                "*N=a N=b_ N=| N=d"),
            EditCase.of("a note that becomes a rest",
                TWO_LINE_STARTS, converting(LINE_START_INDEX, ElementType.CROTCHET_REST), "*N=a N=b R N=d"),
            EditCase.of("a note that is deleted",
                TWO_LINE_STARTS, deleting(ElementRange.single(LINE_START_INDEX)), "*N=a N=b N=d"),
            EditCase.of("a syllable behind a starting rest that is erased",
                LINE_START_AT_REST, editingLyric(LYRIC_START_INDEX, Script.LATIN, ERASE), "*N=a N=b R N N=d"),
            EditCase.of("a syllable behind a starting rest that is deleted, although the next note begins a word",
                LINE_START_AT_REST, deleting(ElementRange.single(LYRIC_START_INDEX)), "*N=a N=b R N=d"),
            EditCase.of("a syllable behind a starting rest that becomes a rest",
                LINE_START_AT_REST, converting(LYRIC_START_INDEX, ElementType.CROTCHET_REST), "*N=a N=b R R N=d"),
            EditCase.of("a starting rest that is deleted with its syllable",
                LINE_START_AT_REST, deleting(new ElementRange(LINE_START_INDEX, LYRIC_START_INDEX)),
                "*N=a N=b N=d"),
            EditCase.of("a syllable that joins the word before it",
                TWO_LINE_STARTS, continuingWord(1, "b"), "*N=a N=b- N=c N=d"),
            EditCase.of("a syllable behind a starting rest that joins the word before it",
                LINE_START_AT_REST, continuingWord(1, "b"), "*N=a N=b- R N=c N=d"),
            new EditCase("a syllable that joins the word on the line before",
                List.of("*N=a N=b", "*N=c N=d"),
                song -> continuingWord(1, "b").accept(song.getLine(FIRST_LINE)),
                List.of("*N=a N=b-", "N=c N=d")),
            new EditCase("a syllable behind the barline that starts its line, that joins the word on the line before",
                List.of("*N=a N=b", "| *N=c N=d"),
                song -> continuingWord(1, "b").accept(song.getLine(FIRST_LINE)),
                List.of("*N=a N=b-", "N=c N=d")),
            EditCase.of("the lyric of one script is erased, and the line start stays for the other",
                "*N=a N=b | *N=c;c N=d", editingLyric(LINE_START_INDEX, Script.LATIN, ERASE),
                "*N=a N=b | *N=;c N=d"),
            EditCase.of("a syllable that joins the word before it in one script, although it begins one in the other",
                "*N=a;a N=b;b | *N=c;c N=d;d", continuingWord(1, "b"), "*N=a;a N=b-;b N=c;c N=d;d"),
            EditCase.of("a syllable that becomes a carrier in one script, although the other keeps its syllable",
                "*N=a;a N=b;b | *N=c;c N=d;d",
                editingLyric(LINE_START_INDEX, Script.LATIN, new LyricEdit.ExtendMelismaBack()),
                "*N=a;a N=b_;b N=|;c N=d;d"),
            EditCase.of("a note that becomes another kind of note keeps its line start",
                TWO_LINE_STARTS, converting(LINE_START_INDEX, ElementType.QUAVER), "*N=a N=b | *Q=c N=d"),
            EditCase.of("a syllable that becomes another kind of note keeps the line start of the rest before it",
                LINE_START_AT_REST, converting(LYRIC_START_INDEX, ElementType.QUAVER), "*N=a N=b | *R Q=c N=d"));
    }

    /** The bars that the song does not remove with a line start, because the song did not add them. */
    private static Stream<EditCase> barsThatStay() {
        var otherBars = barTypesBeforeTheSongsEnd()
            .filter(type -> type != ElementType.SINGLE_BARLINE)
            .map(type -> notation(new DetachedRun(List.of(bar(type)))));

        return Stream.concat(otherBars, Stream.of("|a", "| K:ONE_SHARP")).flatMap(bar -> {
            var lineStartIndex = 2 + SongFactory.compactTokens(bar).size();
            var before = "*N=a N=b " + bar + " *N=c N=d";

            return Stream.of(
                EditCase.of(bar + " stays when the lyric behind it is erased",
                    before, editingLyric(lineStartIndex, Script.LATIN, ERASE), "*N=a N=b " + bar + " N N=d"),
                EditCase.of(bar + " stays when the note behind it is deleted",
                    before, deleting(ElementRange.single(lineStartIndex)), "*N=a N=b " + bar + " N=d"));
        });
    }

    /** The first note or rest of the song starts a line whatever happens to it. */
    private static Stream<EditCase> openings() {
        return Stream.of(
            EditCase.of("the first note of a song", "", inserting(0, "N"), "*N"),
            EditCase.of("the first rest of a song", "", inserting(0, "R"), "*R"),
            EditCase.of("the first lyric of a song, on the first element", "*N N", writing(0, "a"), "*N=a N"),
            EditCase.of("the first lyric of a song, on another element", "*N N", writing(1, "a"), "*N N=a"),
            EditCase.of("a note before the opening of the song takes its line start",
                "*N=a N=b", inserting(0, "N"), "*N N=a N=b"),
            EditCase.of("a rest before the opening of the song takes its line start",
                "*N=a N=b", inserting(0, "R"), "*R N=a N=b"),
            EditCase.of("the opening of the song that then stands behind a bar keeps its line start",
                "*N=a N=b", inserting(0, "N |"), "*N | *N=a N=b"),
            EditCase.of("the opening note that loses its syllable stays the musical start",
                "*N=a N=b N=c", editingLyric(0, Script.LATIN, ERASE), "*N N=b N=c"),
            EditCase.of("the opening note that becomes a rest stays the musical start",
                "*N=a N=b N=c", converting(0, ElementType.CROTCHET_REST), "*R N=b N=c"),
            EditCase.of("the next note opens the song when the opening one is deleted",
                "*N=a N=b N=c", deleting(ElementRange.single(0)), "*N=b N=c"),
            EditCase.of("the next note opens the song when the opening rest is deleted",
                "*R N=a N=b", deleting(ElementRange.single(0)), "*N=a N=b"),
            EditCase.of("a barline behind the opening of the song is not protected",
                "*N | N=a", deleting(ElementRange.single(1)), "*N N=a"));
    }

    private static Consumer<Line> placing(int index, LinePlace place) {
        return line -> line.write((DottableElement) line.getElement(index), new ElementWrite.SetLinePlace(place));
    }

    private static Consumer<Line> toggling(int index) {
        return line -> new LineStartToggle(LyricPosition.at(line, index)).make();
    }

    private static Consumer<Line> inserting(int index, String run) {
        return line -> line.insertRun(index, elements(run));
    }

    private static Consumer<Line> deleting(ElementRange range) {
        return line -> line.deleteRange(line.effectiveRange(range));
    }

    private static Consumer<Line> editingLyric(int index, Script script, LyricEdit edit) {
        return line -> line.lyricChain(script).commit(index, edit);
    }

    private static Consumer<Line> writing(int index, String notation) {
        return editingLyric(index, Script.LATIN,
            new LyricEdit.Write(new LyricWrite.Store(new Lyric.Syllable(LyricNotes.text(notation), SyllableEnd.WORD_END))));
    }

    /** Makes the last syllable of a word one that the next syllable continues. */
    private static Consumer<Line> continuingWord(int index, String text) {
        return editingLyric(index, Script.LATIN,
            new LyricEdit.Write(new LyricWrite.Store(new Lyric.Syllable(LyricNotes.text(text), SyllableEnd.CONTINUES))));
    }

    /** Makes the second element of the line, "b", start a melisma that ends on the rest at {@code restIndex}. */
    private static Consumer<Line> runningMelismaOnto(int restIndex) {
        return line -> {
            line.writeLyric(line.getElement(1), Script.LATIN,
                new LyricWrite.Store(new Lyric.Syllable(LyricNotes.text("b"), SyllableEnd.MELISMA)));
            line.writeLyric(line.getElement(restIndex), Script.LATIN,
                new LyricWrite.Store(new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END)));
        };
    }

    private static Consumer<Line> converting(int index, ElementType type) {
        return line -> new ElementSubstitution(
            line, index, StaffElement.convertedFrom(type, line.getElement(index))).make();
    }

    /**
     * @param before the only line of the song
     * @param isLost whether the user must mark a new line start after the edit
     */
    private record LossCase(String description, String before, Consumer<Line> edit, boolean isLost) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LossCase> lossCases() {
        return Stream.of(
            new LossCase("an edit in another place", TWO_LINE_STARTS, inserting(2, "N"), false),
            new LossCase("the line start moves to a new element",
                TWO_LINE_STARTS, inserting(LINE_START_INDEX, "N"), false),
            new LossCase("the line start moves to the rest of a pasted run whose words run on",
                TWO_LINE_STARTS, inserting(LINE_START_INDEX, "R N=hel- N=lo- N=ing"), false),
            new LossCase("the line start moves because its rest is deleted",
                LINE_START_AT_REST, deleting(ElementRange.single(LINE_START_INDEX)), false),
            new LossCase("the user moves the line start", LINE_START_AT_REST, toggling(LYRIC_START_INDEX), false),
            new LossCase("the user stops the line", TWO_LINE_STARTS, toggling(LINE_START_INDEX), false),
            new LossCase("the opening of the song is deleted",
                TWO_LINE_STARTS, deleting(ElementRange.single(0)), false),
            new LossCase("the lyric of the opening of the song is erased",
                TWO_LINE_STARTS, editingLyric(0, Script.LATIN, ERASE), false),
            new LossCase("the note of the line start is deleted",
                TWO_LINE_STARTS, deleting(ElementRange.single(LINE_START_INDEX)), true),
            new LossCase("the lyric of the line start is erased",
                TWO_LINE_STARTS, editingLyric(LINE_START_INDEX, Script.LATIN, ERASE), true),
            new LossCase("the syllable behind a starting rest is deleted",
                LINE_START_AT_REST, deleting(ElementRange.single(LYRIC_START_INDEX)), true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lossCases")
    void testAnEditSaysWhetherItLostALineStartAndNoUndoOrRedoSaysIt(LossCase testCase) {
        var song = song(testCase.before());

        BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> testCase.edit().accept(song.getLine(FIRST_LINE)));

            var edit = recorder.edits().getFirst();
            assertThat(edit.lostLineStart()).isEqualTo(testCase.isLost());

            edit.undo();
            edit.redo();
            assertThat(recorder.edits()).as("an undo and a redo are no edits of their own").hasSize(1);
        });
    }

    /**
     * An edit that takes the barline of a line start from an ending that stands on it.
     *
     * @param ending      the range of the ending before the edit
     * @param endingAfter the range of the ending after it
     */
    private record EndingCase(
        String description, String before, ElementRange ending, Consumer<Line> edit, String after,
        ElementRange endingAfter
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<EndingCase> endingCases() {
        var startsOnBarline = "*N=a N=b | *N=c N=d :| N=e N=f";
        var fromBarline = new ElementRange(2, 7);
        var endsOnBarline = "*N=a N=b :| N=c N=d | *N=e N=f";
        var toBarline = new ElementRange(0, 5);
        var startBehindEnding = 6;

        return Stream.of(
            new EndingCase("it starts on the barline, and the line start is stopped",
                startsOnBarline, fromBarline, toggling(LINE_START_INDEX),
                "*N=a N=b N=c N=d :| N=e N=f", new ElementRange(2, 6)),
            new EndingCase("it starts on the barline, and the lyric is erased",
                startsOnBarline, fromBarline, editingLyric(LINE_START_INDEX, Script.LATIN, ERASE),
                "*N=a N=b N N=d :| N=e N=f", new ElementRange(2, 6)),
            new EndingCase("it starts on the barline, and the note is deleted",
                startsOnBarline, fromBarline, deleting(ElementRange.single(LINE_START_INDEX)),
                "*N=a N=b N=d :| N=e N=f", new ElementRange(2, 5)),
            new EndingCase("it starts on the barline, and the note becomes a rest",
                startsOnBarline, fromBarline, converting(LINE_START_INDEX, ElementType.CROTCHET_REST),
                "*N=a N=b R N=d :| N=e N=f", new ElementRange(2, 6)),
            new EndingCase("it ends on the barline, and the line start is stopped",
                endsOnBarline, toBarline, toggling(startBehindEnding),
                "*N=a N=b :| N=c N=d N=e N=f", new ElementRange(0, 4)),
            new EndingCase("it ends on the barline, and the lyric is erased",
                endsOnBarline, toBarline, editingLyric(startBehindEnding, Script.LATIN, ERASE),
                "*N=a N=b :| N=c N=d N N=f", new ElementRange(0, 4)),
            new EndingCase("it ends on the barline, and the note is deleted",
                endsOnBarline, toBarline, deleting(ElementRange.single(startBehindEnding)),
                "*N=a N=b :| N=c N=d N=f", new ElementRange(0, 4)),
            new EndingCase("it ends on the barline, and the note becomes a rest",
                endsOnBarline, toBarline, converting(startBehindEnding, ElementType.CROTCHET_REST),
                "*N=a N=b :| N=c N=d R N=f", new ElementRange(0, 4)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("endingCases")
    void testAnEndingMovesOffTheBarlineThatGoesWithALineStartUnreported(EndingCase testCase) {
        var song = song(testCase.before(), "");
        var line = song.getLine(FIRST_LINE);
        addWithoutTracking(song, () -> endingOver(line, testCase.ending()));
        var before = SongReading.from(song);

        ReportRecorder.whileRecording(song, reports -> BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> testCase.edit().accept(line));

            assertThat(notation(line)).isEqualTo(testCase.after());
            assertThat(line.spanRegistry().findEndings()).extracting(Ending::range)
                .containsExactly(testCase.endingAfter());
            assertThat(reports.reports()).as("a moved ending is not reported").isEmpty();

            recorder.edits().getFirst().undo();
            assertThat(SongReading.from(song)).as("one undo restores the song").isEqualTo(before);
        }));
    }

    @Test
    void testAGraceNoteThatIsEnteredWithItsHostBehindTheBarTakesTheLineStart() {
        var song = song(TWO_LINE_STARTS);
        var line = song.getLine(FIRST_LINE);
        var before = SongReading.from(song);

        BatchRecorder.whileRecording(song, recorder -> {
            var insertion = line.insertProvisionally(LINE_START_INDEX, graceQuaver());

            song.withModification(() -> insertion.pairWith(() -> {
                var host = crotchet();
                line.insertRun(LINE_START_INDEX + 1, List.of(host));

                return host;
            }));

            assertThat(notation(song)).containsExactly("*N=a N=b | *g/ N N=c N=d");

            recorder.edits().getFirst().undo();

            assertThat(SongReading.from(song)).isEqualTo(before);
        });
    }

    @Test
    void testAPastedTripletThatBeginsWithARestKeepsItsBracketAndTakesTheLineStart() {
        var song = song(TWO_LINE_STARTS, "R N N");
        var line = song.getLine(FIRST_LINE);
        var sourceLine = song.getLine(SECOND_LINE);
        var triplet = new ElementRange(0, 2);
        addWithoutTracking(song, () -> tripletOver(sourceLine, triplet, NoteValue.QUARTER));

        var reported = land(readyPaste(captured(sourceLine, triplet), line, LINE_START_INDEX), line);

        assertThat(notation(line)).isEqualTo("*N=a N=b | *R N N N=c N=d");
        assertThat(line.spanRegistry().findSpans(Tuplet.class)).extracting(Tuplet::range)
            .containsExactly(new ElementRange(LINE_START_INDEX, LINE_START_INDEX + triplet.end()));
        assertThat(reported).isEmpty();
    }

    /**
     * A song as a file states it, and as the load leaves it.
     *
     * @param beams    the beams that the file states, on the last line
     * @param triplets the triplets of quavers that the file states, on the last line
     */
    private record LoadCase(
        String description, LineStartMarks marks, List<String> stated, List<ElementRange> beams,
        List<ElementRange> triplets, List<String> loaded
    ) {

        static LoadCase of(String description, LineStartMarks marks, List<String> stated, List<String> loaded) {
            return new LoadCase(description, marks, stated, List.of(), List.of(), loaded);
        }

        LoadCase withBeam(ElementRange range) {
            return new LoadCase(description, marks, stated, List.of(range), triplets, loaded);
        }

        LoadCase withTriplet(ElementRange range) {
            return new LoadCase(description, marks, stated, beams, List.of(range), loaded);
        }

        PendingMarks marksOn(Song song) {
            var line = song.getLines().getLast();

            return new PendingMarks(
                pending(triplets, range -> new PendingTuplet(
                    MarkEnds.in(line, range), TupletGrade.TRIPLET,
                    SpanFactory.ratioOf(SpanFactory.TRIPLET_NORMAL_NOTES, NoteValue.EIGHTH), UserOffset.NONE)),
                List.of(), List.of(),
                pending(beams, range -> new PendingBeam(MarkEnds.in(line, range))),
                List.of(), List.of(), marks);
        }

        private static <T> List<T> pending(List<ElementRange> ranges, Function<ElementRange, T> markOver) {
            return ranges.stream().map(markOver).toList();
        }

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("loadCases")
    void testALoadSettlesTheLineStartsUnreportedAndKeepsTheMusic(LoadCase testCase) throws RefusedSongException {
        var loaded = SongFactory.loadSongWithMarks(
            testCase::marksOn, LineStartNotation.builders(testCase.stated().toArray(String[]::new)));
        var song = EditRelay.open(loaded);
        var spans = song.getLines().getLast().spanRegistry();

        assertThat(notation(song)).isEqualTo(testCase.loaded());
        assertThat(spans.findSpans(Beam.class)).hasSameSizeAs(testCase.beams());
        assertThat(spans.findSpans(Tuplet.class)).hasSameSizeAs(testCase.triplets());
        assertThat(loaded.report().isEmpty()).as("the load reports nothing").isTrue();
    }

    static Stream<LoadCase> loadCases() {
        return Stream.concat(defaultCases(), statedCases());
    }

    private static Stream<LoadCase> defaultCases() {
        return Stream.of(
            LoadCase.of("the default is the first note of each line that begins a word",
                LineStartMarks.NOT_STATED,
                List.of("N=a N=b", "N=c N=d"), List.of("*N=a N=b", "*N=c N=d F")),
            LoadCase.of("the default is the rest that a line opens with, in front of a word",
                LineStartMarks.NOT_STATED,
                List.of("N=a N=b", "R R B N=c N=d"), List.of("*N=a N=b", "*R R B N=c N=d F")),
            LoadCase.of("the default is the rest behind the bar that opens a line",
                LineStartMarks.NOT_STATED,
                List.of("N=a N=b", "| R N=c N=d"), List.of("*N=a N=b", "| *R N=c N=d F")),
            LoadCase.of("the default goes past a rest and a note with no lyric, and adds a barline",
                LineStartMarks.NOT_STATED,
                List.of("N=a N=b", "R N N=c N=d"), List.of("*N=a N=b", "R N | *N=c N=d F")),
            LoadCase.of("the default goes past a word that began on the line before",
                LineStartMarks.NOT_STATED,
                List.of("N=a N=b-", "N=c N=d N=e"), List.of("*N=a N=b-", "N=c | *N=d N=e F")),
            LoadCase.of("the default goes past a rest that holds the carrier of a word",
                LineStartMarks.NOT_STATED,
                List.of("N=a N=b-", "R=- N=c N=d N=e"), List.of("*N=a N=b-", "R=- N=c | *N=d N=e F")),
            LoadCase.of("the default goes past a rest that a melisma passes through",
                LineStartMarks.NOT_STATED,
                List.of("N=a N=b_", "R N=| N=c N=d"), List.of("*N=a N=b_", "R N=| | *N=c N=d F")),
            LoadCase.of("the default goes past a rest that a melisma ends on",
                LineStartMarks.NOT_STATED,
                List.of("N=a N=b_", "R=| N=c N=d"), List.of("*N=a N=b_", "R=| | *N=c N=d F")),
            LoadCase.of("the default goes past a note inside a beam",
                LineStartMarks.NOT_STATED,
                List.of("N=a N=b", "Q Q=c N=d"), List.of("*N=a N=b", "Q Q=c | *N=d F"))
                .withBeam(new ElementRange(0, 1)),
            LoadCase.of("the default marks line starts with only one syllable between them",
                LineStartMarks.NOT_STATED,
                List.of("N=a", "N=b", "N=c"), List.of("*N=a", "*N=b", "*N=c F")),
            LoadCase.of("a line with no word start gets no default",
                LineStartMarks.NOT_STATED,
                List.of("N=a N=b_", "N=~ N=|"), List.of("*N=a N=b_", "N=~ N=| F")),
            LoadCase.of("a line that opens the song with a rest begins there, and gets no second line start",
                LineStartMarks.NOT_STATED, List.of("R N=a N=b"), List.of("*R N=a N=b F")),
            LoadCase.of("a line that opens the song with notes with no lyric gets no second line start",
                LineStartMarks.NOT_STATED, List.of("R N N=a"), List.of("*R N N=a F")),
            LoadCase.of("a line that holds the first note behind a line of rests gets no second line start",
                LineStartMarks.NOT_STATED,
                List.of("R", "N=a N=b", "N=c N=d"), List.of("*R", "N=a N=b", "*N=c N=d F")));
    }

    private static Stream<LoadCase> statedCases() {
        return Stream.of(
            LoadCase.of("a file that states its line starts keeps a line with none",
                LineStartMarks.STATED,
                List.of("*N=a N=b", "N=c N=d"), List.of("*N=a N=b", "N=c N=d F")),
            LoadCase.of("the opening of the song starts a line although the file does not state it",
                LineStartMarks.STATED,
                List.of("R N=a N=b"), List.of("*R N=a N=b F")),
            LoadCase.of("the opening of a song with no lyrics starts a line",
                LineStartMarks.STATED,
                List.of("N N"), List.of("*N N F")),
            LoadCase.of("a stated line start on a rest in front of a word is kept",
                LineStartMarks.STATED,
                List.of("*N=a N=b | *R N=c N=d"), List.of("*N=a N=b | *R N=c N=d F")),
            LoadCase.of("a stated line start on a rest with a barline behind it is dropped",
                LineStartMarks.STATED,
                List.of("*N=a N=b | *R | N=c N=d"), List.of("*N=a N=b | R | N=c N=d F")),
            LoadCase.of("a stated line start inside a word is dropped",
                LineStartMarks.STATED,
                List.of("*N=a N=b- *N=c N=d"), List.of("*N=a N=b- N=c N=d F")),
            LoadCase.of("a stated line start on a rest inside a word is dropped",
                LineStartMarks.STATED,
                List.of("*N=a N=b- *R N=c N=d"), List.of("*N=a N=b- R N=c N=d F")),
            LoadCase.of("a stated line start on a rest inside a melisma is dropped",
                LineStartMarks.STATED,
                List.of("*N=a N=b_ *R N=| N=c N=d"), List.of("*N=a N=b_ R N=| N=c N=d F")),
            LoadCase.of("a stated line start on a rest that a melisma ends on is dropped",
                LineStartMarks.STATED,
                List.of("*N=a N=b_ *R=| N=c N=d"), List.of("*N=a N=b_ R=| N=c N=d F")),
            LoadCase.of("a stated line start inside a beam is dropped",
                LineStartMarks.STATED,
                List.of("*N=a N=b Q=c *Q=d"), List.of("*N=a N=b Q=c Q=d F"))
                .withBeam(new ElementRange(2, 3)),
            LoadCase.of("a stated line start inside a tuplet is dropped",
                LineStartMarks.STATED,
                List.of("*N=a N=b Q=c *Q=d Q=e"), List.of("*N=a N=b Q=c Q=d Q=e F"))
                .withTriplet(new ElementRange(2, 4)),
            LoadCase.of("a stated line start on the second note of a glissando is dropped",
                LineStartMarks.STATED,
                List.of("*N=a 3/=b *N=c N=d"), List.of("*N=a 3/=b N=c N=d F")));
    }
}
