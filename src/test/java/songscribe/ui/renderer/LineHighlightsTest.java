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

import java.awt.Color;
import java.util.List;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Named;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementWrite;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Lyric;
import songscribe.dom.LyricNotes;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.SyllableEnd;
import songscribe.hit.HitTarget;
import songscribe.layout.LyricConnectorLayout.AnchorSyllable;
import songscribe.layout.LyricConnectorLayout.OnEarlierLine;
import songscribe.layout.LyricConnectorLayout.OnThisLine;
import songscribe.lint.LintReport;
import songscribe.ui.renderer.LineHighlights.PendingGrace;
import songscribe.ui.renderer.LineHighlights.PendingReplacement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.crotchetWithGlissando;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;

class LineHighlightsTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int THIRD_LINE = 2;

    private static final AnchorSyllable ON_EARLIER_LINE = new OnEarlierLine();

    /** Not the staff position of a crotchet of {@link songscribe.dom.StaffElementFactory}. */
    private static final int GLISSANDO_TARGET_POSITION = 2;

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

    /**
     * A melisma or a word whose syllable is the first element of the song.
     *
     * @param sungPlaces    the syllable and every carrier that is sung on it
     * @param enteringLines the lines that the melisma or the word enters
     */
    private record LyricSpanCase(
        String description,
        Supplier<Song> song,
        List<Place> sungPlaces,
        List<Integer> enteringLines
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

    /** A mark that can be selected on its own, and the color that it is drawn in. */
    private record Mark(HitTarget target, Function<LineHighlights, Color> color) {
    }

    /**
     * @param mark          finds the mark on the line at {@code lineIndex}
     * @param lightingNotes the notes that the mark lights up with
     */
    private record MarkCase(
        String description,
        Supplier<Song> song,
        int lineIndex,
        Function<Line, Mark> mark,
        List<Place> lightingNotes
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<MarkCase> markCases() {
        return Stream.concat(
            marksOfTheFirstNote(),
            Stream.of(
                new MarkCase("the half of a tie that leaves a line", notated("0 0 ~", "0 0"),
                    FIRST_LINE, LineHighlightsTest::firstTieOf, List.of(first(1))),
                new MarkCase("the half of a tie that enters a line", notated("0 0 ~", "0 0"),
                    SECOND_LINE, LineHighlightsTest::firstTieOf, List.of(second(0))),
                new MarkCase("a syllable",
                    () -> songOfLines(List.of(List.of(syllable("a", SyllableEnd.WORD_END), crotchet()))),
                    FIRST_LINE, LineHighlightsTest::firstSyllableOf, List.of(first(0))),
                new MarkCase("a hairpin", LineHighlightsTest::hairpinSong,
                    FIRST_LINE, LineHighlightsTest::firstHairpinOf, List.of())));
    }

    /** Marks of the first note of a song, each of which takes every highlight of that note. */
    private static Stream<MarkCase> marksOfTheFirstNote() {
        return Stream.of(
            new MarkCase("an accent", () -> songOfLines(List.of(List.of(accentedCrotchet(), crotchet()))),
                FIRST_LINE,
                line -> markOfTheFirstNote(new HitTarget.Articulation(line.noteAt(0), ArticulationType.ACCENT)),
                List.of(first(0))),
            new MarkCase("a glissando",
                () -> songOfLines(List.of(List.of(crotchetWithGlissando(), note(GLISSANDO_TARGET_POSITION)))),
                FIRST_LINE, line -> markOfTheFirstNote(HitTarget.ofSlide(line.noteAt(0))),
                List.of(first(0))),
            new MarkCase("a tie in one line", notated("0 ~ 0 0"),
                FIRST_LINE, LineHighlightsTest::firstTieOf, List.of(first(0), first(1))));
    }

    private static Mark markOfTheFirstNote(HitTarget target) {
        return new Mark(target, highlights -> highlights.decorationColor(target, 0));
    }

    private static Mark firstTieOf(Line line) {
        var placement = line.ownedTies().getFirst();

        return new Mark(new HitTarget.Tie(placement.tie()), highlights -> highlights.tieColor(placement));
    }

    private static Mark firstSyllableOf(Line line) {
        return new Mark(
            new HitTarget.Lyric(line.getElement(0), Script.LATIN),
            highlights -> highlights.getLyricColor(0, Script.LATIN));
    }

    private static Mark firstHairpinOf(Line line) {
        var target = new HitTarget.Hairpin(line.spanRegistry().findSpans(Hairpin.class).getFirst());

        return new Mark(target, highlights -> highlights.decorationColor(target));
    }

    private static Stream<ReachedCase> reachedCases() {
        return Stream.of(
            new ReachedCase("a note tied from across the line break", notated("0 ~", "0"),
                second(0), lines(FIRST_LINE, SECOND_LINE)),
            new ReachedCase("the last note of a chain of three, over three lines", notated("0 ~", "0 ~", "0"),
                third(0), lines(FIRST_LINE, THIRD_LINE)),
            new ReachedCase("the opener of a lyric span over further lines", LineHighlightsTest::melismaSong,
                first(0), lines(FIRST_LINE, THIRD_LINE)),
            new ReachedCase("a note inside a lyric span that covers other lines", LineHighlightsTest::melismaSong,
                second(0), lines(FIRST_LINE, THIRD_LINE)),
            new ReachedCase("a note tied from the syllable of a melisma",
                () -> songTiedAcrossTheFirstBreak(List.of(
                    List.of(syllable("a", SyllableEnd.MELISMA)),
                    List.of(carrier(Lyric.Carrier.Kind.MELISMA)),
                    List.of(carrier(Lyric.Carrier.Kind.MELISMA_END)))),
                second(0), lines(FIRST_LINE, THIRD_LINE)),
            new ReachedCase("a note tied from the syllable of a word",
                () -> songTiedAcrossTheFirstBreak(List.of(
                    List.of(syllable("a", SyllableEnd.CONTINUES)),
                    List.of(carrier(Lyric.Carrier.Kind.HYPHEN)),
                    List.of(syllable("b", SyllableEnd.WORD_END)))),
                second(0), lines(FIRST_LINE, THIRD_LINE)),
            new ReachedCase("a note tied from the host of a grace note that opens a melisma",
                () -> songTiedAcrossTheFirstBreak(List.of(
                    List.of(graceSyllable(SyllableEnd.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA)),
                    List.of(carrier(Lyric.Carrier.Kind.MELISMA)),
                    List.of(carrier(Lyric.Carrier.Kind.MELISMA_END)))),
                second(0), lines(FIRST_LINE, THIRD_LINE)),
            new ReachedCase("a note tied from the host of a grace note that opens a word",
                () -> songTiedAcrossTheFirstBreak(List.of(
                    List.of(graceSyllable(SyllableEnd.CONTINUES), crotchet()),
                    List.of(carrier(Lyric.Carrier.Kind.HYPHEN)),
                    List.of(syllable("b", SyllableEnd.WORD_END)))),
                second(0), lines(FIRST_LINE, THIRD_LINE)),
            new ReachedCase("the opener of a word whose later line starts with a carrier",
                () -> songWithCarrierOnLaterLine(SyllableEnd.CONTINUES, Lyric.Carrier.Kind.HYPHEN),
                first(0), lines(FIRST_LINE, SECOND_LINE)),
            new ReachedCase("the opener of a word whose later line starts with the next syllable",
                () -> songWithNextSyllableOnLaterLine(SyllableEnd.CONTINUES, Lyric.Carrier.Kind.HYPHEN),
                first(0), lines(FIRST_LINE, SECOND_LINE)),
            new ReachedCase("a carrier of a word whose later line starts with the next syllable",
                () -> songWithNextSyllableOnLaterLine(SyllableEnd.CONTINUES, Lyric.Carrier.Kind.HYPHEN),
                first(1), lines(FIRST_LINE, SECOND_LINE)),
            new ReachedCase("the opener of a word that ends the song on a line of rests",
                () -> songOfLines(List.of(
                    List.of(syllable("a", SyllableEnd.CONTINUES)),
                    List.of(crotchetRest()))),
                first(0), lines(FIRST_LINE, SECOND_LINE)),
            new ReachedCase("the opener of a lyric span in a script other than Latin",
                LineHighlightsTest::bengaliMelismaSong,
                first(0), lines(FIRST_LINE, SECOND_LINE)),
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

    private static Stream<LyricSpanCase> lyricSpanCases() {
        return Stream.of(
            Stream.of(new LyricSpanCase("a melisma", LineHighlightsTest::melismaSong,
                List.of(first(0), second(0), third(0)), List.of(SECOND_LINE, THIRD_LINE))),
            wordCases("a hyphenated word", SyllableEnd.CONTINUES, Lyric.Carrier.Kind.HYPHEN),
            wordCases("a compound word", SyllableEnd.CONTINUES_COMPOUND, Lyric.Carrier.Kind.COMPOUND)
        ).flatMap(cases -> cases);
    }

    private static Stream<LyricSpanCase> wordCases(String word, SyllableEnd end, Lyric.Carrier.Kind carrierKind) {
        return Stream.of(
            new LyricSpanCase(word + " whose later line starts with a carrier",
                () -> songWithCarrierOnLaterLine(end, carrierKind),
                List.of(first(0), second(0)), List.of(SECOND_LINE)),
            new LyricSpanCase(word + " whose later line starts with the next syllable",
                () -> songWithNextSyllableOnLaterLine(end, carrierKind),
                List.of(first(0), first(1)), List.of(SECOND_LINE)),
            new LyricSpanCase(word + " that crosses a line of rests",
                () -> songOfLines(List.of(
                    List.of(syllable("a", end)),
                    List.of(crotchetRest()),
                    List.of(syllable("b", SyllableEnd.WORD_END)))),
                List.of(first(0), second(0)), List.of(SECOND_LINE, THIRD_LINE)));
    }

    /** Every song of the case tables of this class. */
    private static Stream<Named<Supplier<Song>>> songs() {
        return Stream.of(
            reachedCases().map(testCase -> Named.of(testCase.description(), testCase.song())),
            playingCases().map(testCase -> Named.of(testCase.description(), testCase.song())),
            syllableCases().map(testCase -> Named.of(testCase.description(), testCase.song())),
            lyricSpanCases().map(testCase -> Named.of(testCase.description(), testCase.song()))
        ).flatMap(songs -> songs);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("playingCases")
    void testOnlyThePlayingNoteAndTheGraceNoteBeforeItAreHighlighted(PlayingCase testCase) {
        var song = testCase.song().get();
        var playingColor = ScoreColors.getPlayingNoteColor();

        var playing = IntStream
            .range(0, song.lineCount())
            .boxed()
            .flatMap(lineIndex -> {
                var highlights = highlightsOf(song, lineIndex, testCase.playingNote());

                return IntStream.range(0, song.getLine(lineIndex).elementCount())
                                .filter(i -> playingColor.equals(highlights.elementHighlight(i)))
                                .mapToObj(i -> new Place(lineIndex, i));
            })
            .toList();

        assertThat(playing).isEqualTo(testCase.playingElements());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("syllableCases")
    void testTheFirstSyllableOfATieChainStaysHighlightedWhileAnyNoteOfTheChainPlays(SyllableCase testCase) {
        var song = testCase.song().get();
        var playingColor = ScoreColors.getPlayingNoteColor();

        var playing = testCase
            .syllables()
            .stream()
            .filter(place -> {
                var highlights = highlightsOf(song, place.lineIndex(), testCase.playingNote());

                return playingColor.equals(highlights.getLyricColor(place.index(), Script.LATIN));
            })
            .toList();

        assertThat(playing).isEqualTo(testCase.playingSyllables());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricSpanCases")
    void testASyllableAndItsConnectorsAreHighlightedExactlyWhileItsMelismaOrItsWordPlays(LyricSpanCase testCase) {
        var song = testCase.song().get();
        var syllablePlace = testCase.sungPlaces().getFirst();
        var syllableIndex = syllablePlace.index();

        assertThat(placesOf(song))
            .as("the song also holds a note that is not sung on the syllable")
            .anySatisfy(place -> assertThat(testCase.sungPlaces()).doesNotContain(place));

        for (var playingNote : placesOf(song)) {
            var expectedColor = testCase.sungPlaces().contains(playingNote)
                ? ScoreColors.getPlayingNoteColor()
                : ScoreColors.ELEMENT_COLOR;
            var highlights = highlightsOf(song, syllablePlace.lineIndex(), playingNote);

            assertThat(highlights.getLyricColor(syllableIndex, Script.LATIN))
                .as("the syllable while %s plays", playingNote)
                .isEqualTo(expectedColor);
            assertThat(highlights.getLyricConnectorColor(new OnThisLine(syllableIndex), Script.LATIN))
                .as("the connector after the syllable, on its own line, while %s plays", playingNote)
                .isEqualTo(expectedColor);

            for (var enteringLine : testCase.enteringLines()) {
                assertThat(highlightsOf(song, enteringLine, playingNote)
                    .getLyricConnectorColor(ON_EARLIER_LINE, Script.LATIN))
                    .as("the connector that enters line %d while %s plays", enteringLine, playingNote)
                    .isEqualTo(expectedColor);
            }
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricSpanCases")
    void testASelectionOfTheFirstNoteOfALineDoesNotColorTheConnectorThatEntersTheLine(LyricSpanCase testCase) {
        var song = testCase.song().get();

        for (int enteringLine : testCase.enteringLines()) {
            var line = song.getLine(enteringLine);
            var selection = mock(SelectionProvider.class);
            when(selection.isElementSelected(0, line)).thenReturn(true);

            var highlights = builderOf(song, enteringLine, selection).build();

            assertThat(highlights.elementHighlight(0))
                .as("the first note of line %d is selected", enteringLine)
                .isEqualTo(ScoreColors.getSelectionColor());
            assertThat(highlights.getLyricConnectorColor(ON_EARLIER_LINE, Script.LATIN))
                .as("the connector that enters line %d", enteringLine)
                .isEqualTo(ScoreColors.ELEMENT_COLOR);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testASelectedMarkHasThePlayingColorExactlyWhileItsNotePlays(MarkCase testCase) {
        var song = testCase.song().get();
        var line = song.getLine(testCase.lineIndex());
        var mark = testCase.mark().apply(line);
        var selection = selectionOf(mark, line);

        assertThat(placesOf(song))
            .as("the song also holds a note that the mark does not light up with")
            .anySatisfy(place -> assertThat(testCase.lightingNotes()).doesNotContain(place));

        for (var playingNote : placesOf(song)) {
            var expectedColor = testCase.lightingNotes().contains(playingNote)
                ? ScoreColors.getPlayingNoteColor()
                : ScoreColors.getSelectionColor();
            var highlights = highlightsOf(song, testCase.lineIndex(), playingNote, selection);

            assertThat(mark.color().apply(highlights))
                .as("the selected mark while %s plays", playingNote)
                .isEqualTo(expectedColor);
        }
    }

    @ParameterizedTest(name = "note {0} plays")
    @ValueSource(ints = {0, 1})
    void testATieHasThePlayingColorWhileOneNotePlaysAndTheOtherIsSelected(int playingIndex) {
        var song = notated("0 ~ 0").get();
        var line = song.getLine(FIRST_LINE);
        var selectedIndex = 1 - playingIndex;
        var selection = mock(SelectionProvider.class);
        when(selection.isElementSelected(selectedIndex, line)).thenReturn(true);

        var highlights = highlightsOf(song, FIRST_LINE, first(playingIndex), selection);

        assertThat(highlights.elementHighlight(selectedIndex))
            .as("the note that does not play is selected")
            .isEqualTo(ScoreColors.getSelectionColor());
        assertThat(firstTieOf(line).color().apply(highlights)).isEqualTo(ScoreColors.getPlayingNoteColor());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("marksOfTheFirstNote")
    void testASelectedMarkKeepsTheSelectionColorWhereAnInsertionReplacesItsNote(MarkCase testCase) {
        var song = testCase.song().get();
        var line = song.getLine(FIRST_LINE);
        var mark = testCase.mark().apply(line);
        var highlights = builderOf(song, FIRST_LINE, selectionOf(mark, line))
            .setPendingReplacement(new PendingReplacement(new ElementLocation(FIRST_LINE, 0), crotchet()))
            .build();

        assertThat(highlights.elementHighlight(0))
            .as("the note has the color of a note that an insertion replaces")
            .isEqualTo(ScoreColors.REPLACED_ELEMENT_COLOR);
        assertThat(mark.color().apply(highlights)).isEqualTo(ScoreColors.getSelectionColor());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("marksOfTheFirstNote")
    void testAPendingCancelColorsTheNoteAndNoMarkOfItUnlessTheNoteIsSelected(MarkCase testCase) {
        var song = testCase.song().get();
        var line = song.getLine(FIRST_LINE);
        var mark = testCase.mark().apply(line);
        var pendingCancel = new PendingGrace.Cancel(line.noteAt(0));
        var unselected = builderOf(song, FIRST_LINE, SelectionProvider.NONE).setPendingGrace(pendingCancel).build();

        assertThat(unselected.elementHighlight(0)).isEqualTo(ScoreColors.PENDING_CANCEL_COLOR);
        assertThat(unselected.elementHighlight(1)).as("the next note").isNull();
        assertThat(mark.color().apply(unselected)).as("the mark").isEqualTo(ScoreColors.ELEMENT_COLOR);

        var selection = mock(SelectionProvider.class);
        when(selection.isElementSelected(0, line)).thenReturn(true);
        var selected = builderOf(song, FIRST_LINE, selection).setPendingGrace(pendingCancel).build();

        assertThat(selected.elementHighlight(0))
            .as("the note while it is selected")
            .isEqualTo(ScoreColors.getSelectionColor());
    }

    /**
     * A beam of quavers that fills the first of two lines, under a selection or a pointer.
     *
     * @param selected    the selected range of the first line, null for none
     * @param replacement what a click would replace, null for nothing
     * @param expected    the color of the beam
     */
    private record BeamColorCase(
        String description,
        int beamedNotes,
        @Nullable ElementRange selected,
        @Nullable PendingReplacement replacement,
        Color expected
    ) {

        static BeamColorCase selecting(String description, int beamedNotes, ElementRange selected, Color expected) {
            return new BeamColorCase(description, beamedNotes, selected, null, expected);
        }

        static BeamColorCase hovering(
            String description, int beamedNotes, Place target, StaffElement newElement, Color expected
        ) {
            var location = new ElementLocation(target.lineIndex(), target.index());

            return new BeamColorCase(
                description, beamedNotes, null, new PendingReplacement(location, newElement), expected);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<BeamColorCase> beamColorCases() {
        var selection = ScoreColors.getSelectionColor();
        var replaced = ScoreColors.REPLACED_ELEMENT_COLOR;
        var plain = ScoreColors.ELEMENT_COLOR;

        return Stream.of(
            BeamColorCase.selecting("one note of two selected", 2, ElementRange.single(0), selection),
            BeamColorCase.selecting("two notes of three selected", 3, new ElementRange(0, 1), selection),
            BeamColorCase.selecting("an end note of three selected", 3, ElementRange.single(0), plain),
            BeamColorCase.selecting("all but two notes of five selected", 5, new ElementRange(2, 4), plain),
            BeamColorCase.hovering("a crotchet over one of two notes", 2, first(0), crotchet(), replaced),
            BeamColorCase.hovering("a rest over the middle note of three", 3, first(1), crotchetRest(), replaced),
            BeamColorCase.hovering("a crotchet over a middle note of four", 4, first(1), crotchet(), replaced),
            BeamColorCase.hovering("a quaver over one of two notes", 2, first(0), quaver(), plain),
            BeamColorCase.hovering("a crotchet over an end note of three", 3, first(2), crotchet(), plain),
            BeamColorCase.hovering("a crotchet over a note of another line", 2, second(0), crotchet(), plain),
            BeamColorCase.hovering("a target past the end of the line", 2, first(2), crotchet(), plain));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beamColorCases")
    void testABeamIsHighlightedExactlyWhenTheEditWouldRemoveIt(BeamColorCase testCase) {
        var quavers = Stream.generate(StaffElementFactory::quaver).limit(testCase.beamedNotes()).toList();
        var song = songOfLines(List.of(quavers, List.of(crotchet())));
        var line = song.getLine(FIRST_LINE);
        var beam = addInEdit(song, () -> beamOver(line, new ElementRange(0, testCase.beamedNotes() - 1)));
        var selection = mock(SelectionProvider.class);
        when(selection.selectedRange(line)).thenReturn(testCase.selected());

        var highlights = builderOf(song, FIRST_LINE, selection)
            .setPendingReplacement(testCase.replacement())
            .build();

        assertThat(highlights.beamColor(beam)).isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("reachedCases")
    void testTheLinesReachedHoldEveryLineWhoseHighlightDependsOnThePlayingNote(ReachedCase testCase) {
        var song = testCase.song().get();

        var reached = playingAt(song, testCase.playingNote()).linesReached();

        assertThat(reached).isEqualTo(testCase.reached());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songs")
    void testEveryLineThatShowsThePlayingColorIsReached(Supplier<Song> songSupplier) {
        var song = songSupplier.get();

        for (var playingNote : placesOf(song)) {
            var reached = playingAt(song, playingNote).linesReached();
            var linesThatShowIt = IntStream.range(0, song.lineCount())
                                           .filter(lineIndex -> showsPlayingColor(song, lineIndex, playingNote))
                                           .boxed()
                                           .toList();

            assertThat(linesThatShowIt)
                .as("the lines that show the playing color while %s plays", playingNote)
                .isNotEmpty()
                .allMatch(reached::contains);
        }
    }

    /** Whether an element, a syllable or a connector that enters the line has the playing color, in any script. */
    private static boolean showsPlayingColor(Song song, int lineIndex, Place playingNote) {
        var line = song.getLine(lineIndex);
        var highlights = highlightsOf(song, lineIndex, playingNote);
        var playingColor = ScoreColors.getPlayingNoteColor();

        for (var i = 0; i < line.elementCount(); i++) {
            if (playingColor.equals(highlights.elementHighlight(i))) {
                return true;
            }
        }

        for (var script : Script.values()) {
            if (playingColor.equals(highlights.getLyricConnectorColor(ON_EARLIER_LINE, script))) {
                return true;
            }

            for (var i = 0; i < line.elementCount(); i++) {
                var holdsSyllable = line.getElement(i).getLyricForScript(script) instanceof Lyric.Syllable;

                if (holdsSyllable && playingColor.equals(highlights.getLyricColor(i, script))) {
                    return true;
                }
            }
        }

        return false;
    }

    private static List<Place> placesOf(Song song) {
        return IntStream
            .range(0, song.lineCount())
            .boxed()
            .flatMap(lineIndex -> IntStream.range(0, song.getLine(lineIndex).elementCount())
                                           .mapToObj(i -> new Place(lineIndex, i)))
            .toList();
    }

    private static LineHighlights.Playing playingAt(Song song, Place playingNote) {
        return new LineHighlights.Playing(song.getLine(playingNote.lineIndex()), playingNote.index());
    }

    private static LineHighlights highlightsOf(Song song, int lineIndex, Place playingNote) {
        return highlightsOf(song, lineIndex, playingNote, SelectionProvider.NONE);
    }

    private static LineHighlights highlightsOf(
        Song song, int lineIndex, Place playingNote, SelectionProvider selection
    ) {
        return builderOf(song, lineIndex, selection).setPlaying(playingAt(song, playingNote)).build();
    }

    private static LineHighlights.Builder builderOf(Song song, int lineIndex, SelectionProvider selection) {
        return LineHighlights.builder(song.getLine(lineIndex), lineIndex, LintReport.EMPTY, selection);
    }

    private static SelectionProvider selectionOf(Mark mark, Line line) {
        var selection = mock(SelectionProvider.class);
        when(selection.isSelected(mark.target(), line)).thenReturn(true);

        return selection;
    }

    private static Place first(int index) {
        return new Place(FIRST_LINE, index);
    }

    private static Place second(int index) {
        return new Place(SECOND_LINE, index);
    }

    private static Place third(int index) {
        return new Place(THIRD_LINE, index);
    }

    private static LineHighlights.ReachedLines lines(int firstLine, int lastLine) {
        return new LineHighlights.ReachedLines(firstLine, lastLine);
    }

    /**
     * A melisma with its syllable, its continuing carrier and its stop each on a line of its own, then a
     * note outside it.
     */
    private static Song melismaSong() {
        var notes = LyricNotes.melisma("a", 1);

        return songOfLines(List.of(
            List.of(notes.get(FIRST_LINE)),
            List.of(notes.get(SECOND_LINE)),
            List.of(notes.get(THIRD_LINE), crotchet())));
    }

    /** A melisma in Bengali only, which crosses the line break. */
    private static Song bengaliMelismaSong() {
        return songOfLines(List.of(
            List.of(syllable(Script.BENGALI, "a", SyllableEnd.MELISMA)),
            List.of(carrier(Script.BENGALI, Lyric.Carrier.Kind.MELISMA_END))));
    }

    /** A syllable, then on the next line a carrier of its word and the next syllable. */
    private static Song songWithCarrierOnLaterLine(SyllableEnd end, Lyric.Carrier.Kind carrierKind) {
        return songOfLines(List.of(
            List.of(syllable("a", end)),
            List.of(carrier(carrierKind), syllable("b", SyllableEnd.WORD_END))));
    }

    /** A syllable and a carrier of its word, then on the next line the next syllable. */
    private static Song songWithNextSyllableOnLaterLine(SyllableEnd end, Lyric.Carrier.Kind carrierKind) {
        return songOfLines(List.of(
            List.of(syllable("a", end), carrier(carrierKind)),
            List.of(syllable("b", SyllableEnd.WORD_END))));
    }

    /**
     * @param lines each holds an element, and the last one of the first line is a note, which is tied to the
     *              first note of the second line
     */
    private static Song songTiedAcrossTheFirstBreak(List<? extends List<? extends StaffElement>> lines) {
        var firstLine = lines.getFirst();
        var tiedNote = (NoteElement) firstLine.getLast();

        var builders = lines.stream()
                            .map(elements -> (SongFactory.LineBuilder) draft -> {
                                elements.forEach(draft::append);

                                if (elements == firstLine) {
                                    draft.line().addTie(tiedNote);
                                }
                            })
                            .toArray(SongFactory.LineBuilder[]::new);

        return buildSong(builders);
    }

    private static NoteElement graceSyllable(SyllableEnd end) {
        return pairedGrace(new Lyric.Syllable(text("a"), end));
    }

    private static Supplier<Song> notated(String... lines) {
        return () -> compactSong(Key.NO_ACCIDENTALS, lines);
    }

    private static NoteElement accentedCrotchet() {
        var note = crotchet();
        ElementWrite.writeDetached(note, new ElementWrite.PutArticulation(new Articulation(ArticulationType.ACCENT)));

        return note;
    }

    private static Song hairpinSong() {
        var song = notated("0 0 0").get();
        var line = song.getLine(FIRST_LINE);
        addInEdit(song, () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, new ElementRange(0, 1)));

        return song;
    }

    private static Song graceSong() {
        return songOfLines(List.of(pairedGrace(null), crotchet(), crotchet()));
    }

    /** A chain of three notes that crosses the line break, then a note outside it, each with a syllable. */
    private static Song chainSong() {
        var anchor = syllable("a", SyllableEnd.WORD_END);
        var middle = syllable("b", SyllableEnd.WORD_END);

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
        var host = crotchet();

        return buildSong(draft -> {
            draft.line().setKey(Key.NO_ACCIDENTALS);
            draft.append(graceSyllable(SyllableEnd.WORD_END));
            draft.append(host);
            draft.line().addTie(host);
            draft.append(crotchet());
        });
    }
}
