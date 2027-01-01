/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.ui;

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Attachment;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.Direction;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.ElementWrite;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.LineStartNotation;
import songscribe.dom.LyricPosition;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
import songscribe.dom.Slide;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.layout.LineLayouts;
import songscribe.ui.component.ScoreView;
import songscribe.ui.selection.SelectionCoordinator;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.tripletOver;

/**
 * When the user flips the stems of the selection or returns them to automatic, a beam turns as a
 * whole, and a tied note turns the note at the other end of its tie when neither is in a beam. A
 * beam and a note outside it do not turn each other, also when a tie joins them.
 * <p>
 * What an added hairpin takes away is not reported to the user, and nor are the fermatas that a new
 * tuplet takes away, or the tuplet whose grade the user changes. Each tuplet that a new one over
 * other elements replaces is reported. A choice of the grade that the selected tuplet already has
 * changes nothing.
 * <p>
 * A fall toggled over notes of which some have one gives a fall to each that has none. It removes
 * the falls only when every selected note has one.
 * <p>
 * A toggle of a line start is refused where no line can start, and otherwise only when the barline
 * that it adds has no room. The user is told about that one.
 */
class MusicEditOperationsTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    private static final ElementRange THREE_NOTES = new ElementRange(0, 2);

    private SelectionCoordinator coordinator;
    private MusicEditOperations operations;

    /** The class's one instance serves every test, so each needs a selection of its own. */
    @BeforeEach
    void createOperations() {
        coordinator = new SelectionCoordinator(mock(ScoreView.class));
        operations = new MusicEditOperations(coordinator);
    }

    private record Place(int line, ElementRange range) {

        List<StaffElement> elements(Song song) {
            return song.getLine(line).getElements(range);
        }
    }

    /**
     * A song of notes, and a selection in it.
     *
     * @param description the selection, as the test's display name
     * @param notations   the compact notation of each line
     * @param beams       the notes that each beam is to join
     * @param selected    the selected notes
     * @param turned      the notes that must turn; every other note must keep its stem
     */
    private record StemCase(
        String description, List<String> notations, List<Place> beams, Place selected, Place turned) {

        @Override
        public String toString() {
            return description;
        }

        Song song() {
            var song = compactSong(Key.NO_ACCIDENTALS, notations.toArray(String[]::new));

            for (var beam : beams) {
                addInEdit(song, () -> beamOver(song.getLine(beam.line()), beam.range()));
            }

            return song;
        }
    }

    static Stream<StemCase> stemCases() {
        var firstNote = new Place(FIRST_LINE, ElementRange.single(0));
        var firstPair = new Place(FIRST_LINE, new ElementRange(0, 1));
        var tiedAfterBeam = new Place(FIRST_LINE, ElementRange.single(2));
        var secondPair = new Place(FIRST_LINE, new ElementRange(2, 3));
        var tiedOnNextLine = new Place(SECOND_LINE, ElementRange.single(0));

        var tiedWithinLine = List.of("Q Q ~ Q");
        var tiedAcrossLines = List.of("Q Q ~", "Q");
        var firstBeam = List.of(firstPair);

        return Stream.of(
            new StemCase("a beam tied to an unbeamed note", tiedWithinLine, firstBeam, firstPair, firstPair),
            new StemCase("a beam tied to an unbeamed note on the next line",
                tiedAcrossLines, firstBeam, firstPair, firstPair),
            new StemCase("one note of a beam", tiedWithinLine, firstBeam, firstNote, firstPair),
            new StemCase("an unbeamed note tied to a beam", tiedWithinLine, firstBeam, tiedAfterBeam, tiedAfterBeam),
            new StemCase("an unbeamed note tied to a beam on the line before",
                tiedAcrossLines, firstBeam, tiedOnNextLine, tiedOnNextLine),
            new StemCase("a beam tied to another beam",
                List.of("Q Q ~ Q Q"), List.of(firstPair, secondPair), firstPair, firstPair),
            new StemCase("a beam that another beam is tied to",
                List.of("Q Q ~ Q Q"), List.of(firstPair, secondPair), secondPair, secondPair),
            new StemCase("one of two unbeamed tied notes", List.of("Q ~ Q"), List.of(), firstNote, firstPair),
            new StemCase("one of three unbeamed notes tied in a row", List.of("Q ~ Q ~ Q"), List.of(),
                firstNote, new Place(FIRST_LINE, THREE_NOTES)),
            new StemCase("one of two unbeamed tied notes, the second also tied to a beam",
                List.of("Q ~ Q ~ Q Q"), List.of(secondPair), firstNote, firstPair)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stemCases")
    void testAFlipTurnsOnlyTheNotesThatTurnTogether(StemCase testCase) {
        var song = testCase.song();
        var original = directions(song);
        select(song, testCase.selected());

        operations.flipStemDirection();

        assertOpposedTo(original, song, testCase.turned().elements(song));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("stemCases")
    void testAReturnToAutomaticTurnsOnlyTheNotesThatTurnTogether(StemCase testCase) {
        var song = testCase.song();
        flipEveryNote(song);
        var flipped = directions(song);
        select(song, testCase.selected());

        operations.autoStemDirection();

        assertOpposedTo(flipped, song, testCase.turned().elements(song));
    }

    @Test
    void testAHairpinAddedOverDynamicsRemovesTheInteriorOnesWithoutAReport() {
        var song = compactSong(Key.NO_ACCIDENTALS, "Q Q Q");
        var line = song.getLine(FIRST_LINE);
        putOnEveryElement(line, () -> new DynamicAttachment(DynamicType.FORTE));
        coordinator.selectRange(line, THREE_NOTES);

        ReportRecorder.whileRecording(song, recorder -> {
            operations.addHairpinToSelection(Hairpin.Kind.CRESCENDO);

            assertThat(recorder.reports()).isEmpty();
        });

        assertThat(line.getElements(THREE_NOTES))
            .extracting(element -> element.findAttachment(AttachmentKind.DYNAMIC) != null)
            .containsExactly(true, false, true);
    }

    @Test
    void testATupletMadeOverFermatasRemovesThemInOneEditWithoutAReport() {
        var song = compactSong(Key.NO_ACCIDENTALS, "Q Q Q");
        var line = song.getLine(FIRST_LINE);
        putOnEveryElement(line, FermataAttachment::new);
        coordinator.selectRange(line, THREE_NOTES);

        assertThat(operations.tupletMenuState().validGrades()).contains(TupletGrade.TRIPLET);

        BatchRecorder.whileRecording(song, batches -> ReportRecorder.whileRecording(song, reports -> {
            operations.makeTuplet(TupletGrade.TRIPLET);

            assertThat(batches.edits()).hasSize(1);
            assertThat(reports.reports()).isEmpty();
        }));

        assertThat(line.spanRegistry().findSpans(Tuplet.class))
            .extracting(Tuplet::getGrade)
            .containsExactly(TupletGrade.TRIPLET);
        assertThat(line.getElements(THREE_NOTES))
            .allSatisfy(element -> assertThat(element.findAttachment(AttachmentKind.FERMATA)).isNull());
    }

    @Test
    void testAChangeOfTheGradeOfTheSelectedTupletReplacesItWithoutAReport() {
        var song = compactSong(Key.NO_ACCIDENTALS, "Q Q Q");
        var line = song.getLine(FIRST_LINE);
        addInEdit(song, () -> tripletOver(line, THREE_NOTES, NoteValue.EIGHTH));
        coordinator.selectRange(line, THREE_NOTES);

        ReportRecorder.whileRecording(song, recorder -> {
            operations.makeTuplet(TupletGrade.SEXTUPLET);

            assertThat(recorder.reports()).isEmpty();
        });

        assertThat(line.spanRegistry().findSpans(Tuplet.class))
            .extracting(Tuplet::getGrade)
            .containsExactly(TupletGrade.SEXTUPLET);
    }

    @Test
    void testAChoiceOfTheGradeThatTheSelectedTupletAlreadyHasChangesNothing() {
        var song = compactSong(Key.NO_ACCIDENTALS, "Q Q Q");
        var line = song.getLine(FIRST_LINE);
        var triplet = addInEdit(song, () -> tripletOver(line, THREE_NOTES, NoteValue.EIGHTH));
        coordinator.selectRange(line, THREE_NOTES);

        BatchRecorder.whileRecording(song, recorder -> {
            operations.makeTuplet(TupletGrade.TRIPLET);

            assertThat(recorder.edits()).isEmpty();
        });

        assertThat(line.spanRegistry().findSpans(Tuplet.class)).singleElement().isSameAs(triplet);
    }

    /**
     * A selection of six quavers or some of them, and the triplets it makes a new one replace.
     *
     * @param description the selection, as the test's display name
     * @param triplets    the triplets already on the line
     * @param selection   the selected elements
     */
    private record ReplacedTripletsCase(String description, List<ElementRange> triplets, ElementRange selection) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<ReplacedTripletsCase> replacedTripletsCases() {
        var lastThree = new ElementRange(3, 5);
        var allSix = new ElementRange(0, 5);

        return Stream.of(
            new ReplacedTripletsCase("across the end of a triplet", List.of(THREE_NOTES), new ElementRange(1, 3)),
            new ReplacedTripletsCase("a triplet and more", List.of(THREE_NOTES), allSix),
            new ReplacedTripletsCase("two triplets", List.of(THREE_NOTES, lastThree), allSix)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("replacedTripletsCases")
    void testATripletOverOtherNotesReplacesEachOldOneWithAnEntryInOneReport(ReplacedTripletsCase testCase) {
        var song = compactSong(Key.NO_ACCIDENTALS, "Q Q Q Q Q Q");
        var line = song.getLine(FIRST_LINE);
        var triplets = testCase.triplets();
        var selection = testCase.selection();

        for (var triplet : triplets) {
            addInEdit(song, () -> tripletOver(line, triplet, NoteValue.EIGHTH));
        }

        coordinator.selectRange(line, selection);

        ReportRecorder.whileRecording(song, recorder -> {
            operations.makeTuplet(TupletGrade.TRIPLET);

            assertThat(recorder.reports()).singleElement().satisfies(entries ->
                assertThat(entries).hasSameSizeAs(triplets).allSatisfy(entry -> {
                    assertThat(entry.heading()).isEqualTo(ChangeHeading.TUPLETS_REMOVED);
                    assertThat(entry.reason()).isEqualTo(ChangeReason.General.REPLACED);
                }));
        });

        assertThat(line.spanRegistry().findSpans(Tuplet.class))
            .extracting(Tuplet::range)
            .containsExactly(selection);
    }

    /**
     * A selection of three notes, some of which have a fall before the toggle.
     *
     * @param description  the selection, as the test's display name
     * @param fallsBefore  the indices of the notes that have a fall before the toggle
     * @param fallsOnEvery whether every note has a fall afterward; when false, none has one
     */
    private record FallToggleCase(String description, List<Integer> fallsBefore, boolean fallsOnEvery) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<FallToggleCase> fallToggleCases() {
        var everyNote = IntStream.rangeClosed(THREE_NOTES.begin(), THREE_NOTES.end()).boxed().toList();

        return Stream.of(
            new FallToggleCase("no note has a fall", List.of(), true),
            new FallToggleCase("only the middle note has a fall", List.of(1), true),
            new FallToggleCase("every note has a fall", everyNote, false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fallToggleCases")
    void testAFallToggleAddsToAMixedSelectionAndClearsOnlyAFullOne(FallToggleCase testCase) {
        var song = compactSong(Key.NO_ACCIDENTALS, "Q Q Q");
        var line = song.getLine(FIRST_LINE);
        var write = new ElementWrite.SetSlide(Slide.FALL);

        song.withModification(() -> {
            for (var index : testCase.fallsBefore()) {
                line.write(line.noteAt(index), write);
            }
        });
        coordinator.selectRange(line, THREE_NOTES);

        operations.toggleFall(LineLayouts.LYRIC_MEASUREMENT);

        assertThat(IntStream.rangeClosed(THREE_NOTES.begin(), THREE_NOTES.end()))
            .allSatisfy(index -> assertThat(line.noteAt(index).hasFall()).isEqualTo(testCase.fallsOnEvery()));
    }

    private enum LineRoom {
        WIDE,
        FULL
    }

    /**
     * A toggle of the line start at one element of a song of one line, in the notation of
     * {@link LineStartNotation}.
     *
     * @param room   whether the line has room for another element
     * @param before the line before the toggle, without the fillers that stand behind it on a full line
     * @param after  the line after the toggle, without those fillers
     */
    private record LineStartToggleCase(
        String description, LineRoom room, String before, int index, EditResult expected, String after) {

        static LineStartToggleCase onAWideLine(
            String description, String before, int index, EditResult expected, String after) {

            return new LineStartToggleCase(description, LineRoom.WIDE, before, index, expected, after);
        }

        static LineStartToggleCase onAFullLine(
            String description, String before, int index, EditResult expected, String after) {

            return new LineStartToggleCase(description, LineRoom.FULL, before, index, expected, after);
        }

        Song newSong() {
            return switch (room) {
                case WIDE -> LineStartNotation.song(before);
                case FULL -> LineLayouts.narrowestSongToFit(
                    fillerCount -> LineStartNotation.song(before + LineLayouts.fillerNotation(fillerCount)),
                    FIRST_LINE);
            };
        }

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LineStartToggleCase> lineStartToggleCases() {
        var fourSyllables = "*N=a N=b N=c N=d";

        return Stream.of(
            LineStartToggleCase.onAWideLine("a line start that needs a barline",
                fourSyllables, 2, EditResult.MODIFIED, "*N=a N=b | *N=c N=d"),
            LineStartToggleCase.onAWideLine("a line start that is cleared",
                "*N=a N=b | *N=c N=d", 3, EditResult.MODIFIED, fourSyllables),
            LineStartToggleCase.onAFullLine("a line start that needs a barline, on a full line",
                fourSyllables, 2, EditResult.REPORTED, fourSyllables),
            LineStartToggleCase.onAFullLine("a line start on a rest that needs a barline, on a full line",
                "*N=a N=b R N=c N=d", 2, EditResult.REPORTED, "*N=a N=b R N=c N=d"),
            LineStartToggleCase.onAFullLine("a line start that stands behind a bar, on a full line",
                "*N=a N=b | N=c N=d", 3, EditResult.MODIFIED, "*N=a N=b | *N=c N=d"),
            LineStartToggleCase.onAWideLine("a line start that moves from a rest to its syllable",
                "*N=a N=b | *R N=c N=d", 4, EditResult.MODIFIED, "*N=a N=b | R | *N=c N=d"),
            LineStartToggleCase.onAFullLine("a line start that moves and needs a barline, on a full line",
                "*N=a N=b | *R N=c N=d", 4, EditResult.REPORTED, "*N=a N=b | *R N=c N=d"),
            LineStartToggleCase.onAFullLine(
                "a note that cannot start a line, on a full line, is refused before its barline is measured",
                fourSyllables, 1, EditResult.REFUSED, fourSyllables));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineStartToggleCases")
    void testALineStartIsToggledOnlyWhereItsBarlineFits(LineStartToggleCase testCase) {
        var song = testCase.newSong();
        var line = song.getLine(FIRST_LINE);
        var position = LyricPosition.at(line, testCase.index());
        var notationBefore = LineStartNotation.notation(line);

        assertThat(notationBefore).startsWith(testCase.before());

        var fillers = notationBefore.substring(testCase.before().length());

        var result = MusicEditOperations.toggleLineStart(position, LineLayouts.LYRIC_MEASUREMENT);

        assertThat(result).isEqualTo(testCase.expected());
        assertThat(LineStartNotation.notation(song)).containsExactly(testCase.after() + fillers);
    }

    private static void putOnEveryElement(Line line, Supplier<? extends Attachment> mark) {
        line.getSong().withModification(() -> {
            for (var element : line.getElements()) {
                line.write(element, new ElementWrite.PutAttachment(mark.get()));
            }
        });
    }

    private void flipEveryNote(Song song) {
        for (var line : song.getLines()) {
            coordinator.selectRange(line, new ElementRange(0, line.elementCount() - 1));
            operations.flipStemDirection();
        }
    }

    private void select(Song song, Place place) {
        coordinator.selectRange(song.getLine(place.line()), place.range());
    }

    private static Map<NoteElement, Direction> directions(Song song) {
        var directions = new LinkedHashMap<NoteElement, Direction>();

        for (var line : song.getLines()) {
            for (var element : line.getElements()) {
                if (element instanceof NoteElement note) {
                    directions.put(note, note.direction());
                }
            }
        }

        return directions;
    }

    private static void assertOpposedTo(
        Map<NoteElement, Direction> before, Song song, List<StaffElement> turned) {

        var expected = new LinkedHashMap<>(before);
        expected.replaceAll((note, direction) -> turned.contains(note) ? direction.opposite() : direction);

        assertThat(directions(song)).isEqualTo(expected);
    }
}
