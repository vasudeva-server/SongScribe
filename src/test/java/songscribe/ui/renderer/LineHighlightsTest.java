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

package songscribe.ui.renderer;

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.Lyric;
import songscribe.dom.LyricNotes;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SyllableEnd;
import songscribe.lint.LintReport;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;

class LineHighlightsTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int THIRD_LINE = 2;

    private record Place(int lineIndex, int index) {
    }

    private record PlayingCase(
        String description,
        Supplier<Song> song,
        Place playingNote,
        List<Place> playingElements
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private record SyllableCase(
        String description,
        Supplier<Song> song,
        List<Place> syllables,
        Place playingNote,
        List<Place> playingSyllables
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private record ReachedCase(
        String description,
        Supplier<Song> song,
        Place playingNote,
        LineHighlights.ReachedLines reached
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<ReachedCase> reachedCases() {
        return Stream.of(
            new ReachedCase("a note tied from across the line break", notated("0 ~", "0"),
                second(0), lines(FIRST_LINE, SECOND_LINE)),
            new ReachedCase("the last note of a chain of three, over three lines", notated("0 ~", "0 ~", "0"),
                new Place(THIRD_LINE, 0), lines(FIRST_LINE, THIRD_LINE)),
            new ReachedCase("the opener of a lyric span over further lines", LineHighlightsTest::melismaSong,
                first(0), lines(FIRST_LINE, THIRD_LINE)),
            new ReachedCase("a note inside a lyric span that covers other lines", LineHighlightsTest::melismaSong,
                second(0), lines(FIRST_LINE, THIRD_LINE)),
            new ReachedCase("an index past the end of the line", notated("0 ~", "0"),
                second(1), lines(SECOND_LINE, SECOND_LINE)));
    }

    private static Stream<PlayingCase> playingCases() {
        return Stream.of(
            new PlayingCase("the playing note", notated("0 0 0"),
                first(1), List.of(first(1))),
            new PlayingCase("the grace note directly before the playing note", LineHighlightsTest::graceSong,
                first(1), List.of(first(0), first(1))),
            new PlayingCase("the first note of a chain of three", notated("0 ~ 0 ~ 0"),
                first(0), List.of(first(0))),
            new PlayingCase("the middle note of a chain of three", notated("0 ~ 0 ~ 0"),
                first(1), List.of(first(1))),
            new PlayingCase("the last note of a chain of three", notated("0 ~ 0 ~ 0"),
                first(2), List.of(first(2))),
            new PlayingCase("a note tied across the line break", notated("0 ~", "0"),
                first(0), List.of(first(0))),
            new PlayingCase("a note tied from across the line break", notated("0 ~", "0"),
                second(0), List.of(second(0))),
            new PlayingCase("an index past the end of the line", notated("0 0 0"),
                first(3), List.of()));
    }

    /** A chain of three notes that crosses the line break, then a note outside it, each with a syllable. */
    private static Stream<SyllableCase> syllableCases() {
        var all = List.of(first(0), first(1), second(0), second(1));

        return Stream.of(
            new SyllableCase("the first note of the chain plays", LineHighlightsTest::chainSong, all,
                first(0), List.of(first(0))),
            new SyllableCase("the middle note of the chain plays", LineHighlightsTest::chainSong, all,
                first(1), List.of(first(0), first(1))),
            new SyllableCase("the last note of the chain plays, on the next line", LineHighlightsTest::chainSong, all,
                second(0), List.of(first(0), second(0))),
            new SyllableCase("a note after the chain plays", LineHighlightsTest::chainSong, all,
                second(1), List.of(second(1))),
            new SyllableCase("a note tied from the host of a paired grace note plays",
                LineHighlightsTest::graceChainSong, List.of(first(0)),
                first(2), List.of(first(0))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("playingCases")
    void testElementsThatPlay(PlayingCase testCase) {
        var song = testCase.song().get();
        var playingColor = ScoreColors.getPlayingNoteColor();

        var playing = IntStream
            .range(0, song.lineCount())
            .boxed()
            .flatMap(lineIndex -> {
                var highlights = highlightsOf(song, lineIndex, testCase.playingNote());

                return IntStream.range(0, song.getLine(lineIndex).elementCount())
                                .filter(i -> playingColor.equals(highlights.getElementColor(i)))
                                .mapToObj(i -> new Place(lineIndex, i));
            })
            .toList();

        assertThat(playing).isEqualTo(testCase.playingElements());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("syllableCases")
    void testSyllablesThatPlay(SyllableCase testCase) {
        var song = testCase.song().get();
        var playingColor = ScoreColors.getPlayingNoteColor();

        var playing = testCase
            .syllables()
            .stream()
            .filter(place -> {
                var highlights = highlightsOf(song, place.lineIndex(), testCase.playingNote());
                var element = song.getLine(place.lineIndex()).getElement(place.index());
                var syllableColor = highlights.getLyricColor(place.index(), element, Script.LATIN);
                var connectorColor = highlights.getLyricConnectorColor(place.index(), Script.LATIN);
                assertThat(connectorColor).isEqualTo(syllableColor);

                return playingColor.equals(syllableColor);
            })
            .toList();

        assertThat(playing).isEqualTo(testCase.playingSyllables());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("reachedCases")
    void testLinesReached(ReachedCase testCase) {
        var song = testCase.song().get();

        var reached = playingAt(song, testCase.playingNote()).linesReached();

        assertThat(reached).isEqualTo(testCase.reached());
    }

    private static LineHighlights.Playing playingAt(Song song, Place playingNote) {
        return new LineHighlights.Playing(song.getLine(playingNote.lineIndex()), playingNote.index());
    }

    private static LineHighlights highlightsOf(Song song, int lineIndex, Place playingNote) {
        return LineHighlights
            .builder(song.getLine(lineIndex), lineIndex, mock(LintReport.class), mock(SelectionProvider.class))
            .setPlaying(playingAt(song, playingNote))
            .build();
    }

    private static Place first(int index) {
        return new Place(FIRST_LINE, index);
    }

    private static Place second(int index) {
        return new Place(SECOND_LINE, index);
    }

    private static LineHighlights.ReachedLines lines(int firstLine, int lastLine) {
        return new LineHighlights.ReachedLines(firstLine, lastLine);
    }

    /** A melisma with its syllable, its continuing carrier and its stop each on a line of its own. */
    private static Song melismaSong() {
        var notes = LyricNotes.melisma("a", 1);

        return buildSong(
            draft -> {
                draft.line().setKey(Key.NO_ACCIDENTALS);
                draft.append(notes.get(FIRST_LINE));
            },
            draft -> draft.append(notes.get(SECOND_LINE)),
            draft -> draft.append(notes.get(THIRD_LINE)));
    }

    private static Supplier<Song> notated(String... lines) {
        return () -> compactSong(Key.NO_ACCIDENTALS, lines);
    }

    private static Song graceSong() {
        return songOfLines(List.of(LyricNotes.pairedGrace(null), crotchet(), crotchet()));
    }

    private static Song chainSong() {
        NoteElement anchor = syllable("a", SyllableEnd.WORD_END);
        NoteElement middle = syllable("b", SyllableEnd.WORD_END);

        return buildSong(
            draft -> {
                draft.line().setKey(Key.NO_ACCIDENTALS);
                draft.append(anchor);
                draft.line().addTie(anchor);
                draft.append(middle);
                draft.line().addTie(middle);
            },
            draft -> {
                draft.append(syllable("c", SyllableEnd.WORD_END));
                draft.append(syllable("d", SyllableEnd.WORD_END));
            });
    }

    private static Song graceChainSong() {
        NoteElement host = crotchet();
        var grace = LyricNotes.pairedGrace(new Lyric.Syllable(LyricNotes.text("a"), SyllableEnd.WORD_END));

        return buildSong(draft -> {
            draft.line().setKey(Key.NO_ACCIDENTALS);
            draft.append(grace);
            draft.append(host);
            draft.line().addTie(host);
            draft.append(crotchet());
        });
    }
}
