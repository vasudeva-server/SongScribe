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
import java.util.Map;
import java.util.TreeMap;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.beamOverAll;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.demiSemiquaver;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.semiquaver;

/**
 * The beam rules that hold across calls: the sweep every edit runs through {@link Beam#outcomeFor}
 * (an edit that deletes an end note, or replaces it by an element that is not beamable, shortens
 * the beam to the members that are left and reports nothing; an edit that leaves fewer than two
 * members, or puts an element that is not beamable between two of them, removes the beam and
 * reports the reason; every other edit keeps it), the tie rule {@link Beam#spanning} judges a range
 * by, what {@link Beam#breakBetween} leaves of a beam, and how far French beaming shortens a stem.
 */
class BeamTest extends UnitTest {

    private static final int FIRST_LINE = 0;

    /** The beam every sweep case edits around: an anchor, two interior members and an end. */
    private static final ElementRange BEAMED = new ElementRange(1, 4);

    private static final int ANCHOR_INDEX = BEAMED.begin();
    private static final int INTERIOR_INDEX = ANCHOR_INDEX + 1;
    private static final int END_INDEX = BEAMED.end();

    /** A note past the beam's end. */
    private static final int OUTSIDE_INDEX = END_INDEX + 1;

    private static final int LINE_LENGTH = OUTSIDE_INDEX + 1;

    private static final int NOT_SHORTENED = 0;
    private static final int SHORTENED_ONE_LEVEL = 1;
    private static final int SHORTENED_TWO_LEVELS = 2;

    /** A line of notes, and the beam over a range of it. */
    private record BeamedLine(Song song, Line line, Beam beam) {}

    /**
     * Where a beam is broken, and the beams left.
     *
     * @param description the break, as the test's display name
     * @param pair        the two elements the beam is broken between
     * @param left        the ranges of the beams left, in line order
     */
    private record BreakCase(String description, ElementRange pair, List<ElementRange> left) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("breakCases")
    void testBreakingABeamKeepsOnEachSideOfThePairTheBeamThatCanStandThere(BreakCase testCase) {
        var beamed = beamedLine();

        beamed.song().withModification(() -> beamed.beam().breakBetween(testCase.pair()));

        assertThat(beamed.line().spanRegistry().findSpans(Beam.class))
            .extracting(Span::range)
            .containsExactlyElementsOf(testCase.left());
    }

    static Stream<BreakCase> breakCases() {
        var begin = BEAMED.begin();
        var end = BEAMED.end();

        return Stream.of(
            new BreakCase("in the middle", new ElementRange(begin + 1, end - 1),
                List.of(new ElementRange(begin, begin + 1), new ElementRange(end - 1, end))),
            new BreakCase("after the first note", new ElementRange(begin, begin + 1),
                List.of(new ElementRange(begin + 1, end))),
            new BreakCase("before the last note", new ElementRange(end - 1, end),
                List.of(new ElementRange(begin, end - 1))),
            new BreakCase("with a note between the pair", new ElementRange(begin + 1, end),
                List.of(new ElementRange(begin, begin + 1)))
        );
    }

    /**
     * One edit to a beamed line that removes the beam, and why.
     *
     * @param description the edit, as the test's display name
     * @param beamed      the range the beam covers before the edit
     * @param edit        makes the edit, inside a modification bracket
     * @param reason      the reason reported
     */
    private record RemovalCase(
        String description, ElementRange beamed, Consumer<Line> edit, ChangeReason reason
    ) {

        RemovalCase(String description, Consumer<Line> edit, ChangeReason reason) {
            this(description, BEAMED, edit, reason);
        }
    }

    /**
     * One edit to a beamed line that takes an end of the beam and leaves enough of the rest.
     *
     * @param description the edit, as the test's display name
     * @param notes       makes the notes of the line, with the beam over {@link #BEAMED}
     * @param edit        makes the edit, inside a modification bracket
     * @param left        the range of the beam after the edit
     */
    private record ShorteningCase(
        String description, Supplier<List<NoteElement>> notes, Consumer<Line> edit, ElementRange left
    ) {

        ShorteningCase(String description, Consumer<Line> edit, ElementRange left) {
            this(description, BeamTest::quavers, edit, left);
        }
    }

    /**
     * One edit to a beamed line that leaves the beam alone.
     *
     * @param description the edit, as the test's display name
     * @param edit        makes the edit, inside a modification bracket
     */
    private record KeptCase(String description, Consumer<Line> edit) {}

    private static BeamedLine beamedLine() {
        return beamedLine(quavers(), BEAMED);
    }

    private static BeamedLine beamedLine(List<NoteElement> notes, ElementRange range) {
        var song = buildSong(line -> {
            line.line().setKey(Key.NO_ACCIDENTALS);
            notes.forEach(line::append);
        });
        var line = song.getLine(FIRST_LINE);
        var beam = addWithoutTracking(song, () -> beamOver(line, range));

        return new BeamedLine(song, line, beam);
    }

    private static List<NoteElement> quavers() {
        return Stream.generate(StaffElementFactory::quaver).limit(LINE_LENGTH).toList();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("shorteningCases")
    void testAnEditThatTakesAnEndShortensTheBeamWithoutAReport(ShorteningCase testCase) {
        var beamed = beamedLine(testCase.notes().get(), BEAMED);
        var spans = beamed.line().spanRegistry();

        BatchRecorder.whileRecording(beamed.song(), recorder -> {
            ReportRecorder.whileEditing(
                beamed.line(), testCase.edit(), reports -> assertThat(reports.reports()).isEmpty());

            assertThat(spans.findSpans(Beam.class))
                .as("after the edit").extracting(Span::range).containsExactly(testCase.left());

            var edit = recorder.edits().getFirst();
            edit.undo();

            assertThat(spans.findSpans(Beam.class)).as("after undo").containsExactly(beamed.beam());
            assertThat(beamed.beam().range()).as("after undo").isEqualTo(BEAMED);

            edit.redo();

            assertThat(spans.findSpans(Beam.class))
                .as("after redo").extracting(Span::range).containsExactly(testCase.left());
        });
    }

    static Stream<ShorteningCase> shorteningCases() {
        var withoutFirst = new ElementRange(ANCHOR_INDEX + 1, END_INDEX);
        var withoutLast = new ElementRange(ANCHOR_INDEX, END_INDEX - 1);
        var firstTwo = new ElementRange(ANCHOR_INDEX, INTERIOR_INDEX);
        var lastTwo = new ElementRange(END_INDEX - 1, END_INDEX);

        return Stream.of(
            // The notes behind a deleted first note move one place to the left.
            new ShorteningCase("deleting the anchor",
                line -> line.removeRange(ElementRange.single(ANCHOR_INDEX)), withoutLast),
            new ShorteningCase("deleting the end",
                line -> line.removeRange(ElementRange.single(END_INDEX)), withoutLast),
            new ShorteningCase("deleting both ends",
                line -> {
                    line.removeRange(ElementRange.single(END_INDEX));
                    line.removeRange(ElementRange.single(ANCHOR_INDEX));
                },
                firstTwo),
            new ShorteningCase("deleting all but the first two notes",
                line -> line.removeRange(lastTwo), firstTwo),
            new ShorteningCase("deleting the first note, with a grace note before the next member",
                () -> List.of(quaver(), quaver(), graceQuaver(), quaver(), quaver(), quaver()),
                line -> line.removeRange(ElementRange.single(ANCHOR_INDEX)),
                new ElementRange(ANCHOR_INDEX + 1, END_INDEX - 1)),
            new ShorteningCase("replacing the end with a grace note",
                line -> line.setElement(END_INDEX, graceQuaver()), withoutLast),
            new ShorteningCase("replacing the first note with a grace note",
                line -> line.setElement(ANCHOR_INDEX, graceQuaver()), withoutFirst),
            new ShorteningCase("replacing the end with a crotchet",
                line -> line.setElement(END_INDEX, crotchet()), withoutLast),
            new ShorteningCase("replacing the end with a rest",
                line -> line.setElement(END_INDEX, crotchetRest()), withoutLast),
            new ShorteningCase("replacing the first two notes with crotchets in one replacement",
                line -> line.replace(new ElementChange.Replacement(
                    line, new TreeMap<>(Map.of(ANCHOR_INDEX, crotchet(), INTERIOR_INDEX, crotchet())))),
                lastTwo),
            new ShorteningCase("replacing the end with a crotchet and the note before it with a quaver in one replacement",
                line -> line.replace(new ElementChange.Replacement(
                    line, new TreeMap<>(Map.of(END_INDEX - 1, quaver(), END_INDEX, crotchet())))),
                withoutLast)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("removalCases")
    void testAnEditThatBreaksTheInvariantRemovesTheBeamAndReportsWhy(RemovalCase testCase) {
        var beamed = beamedLine(quavers(), testCase.beamed());

        ReportRecorder.whileEditing(beamed.line(), testCase.edit(), reports -> {
            assertThat(beamed.line().spanRegistry().findSpans(Beam.class)).isEmpty();
            ReportedChanges.assertOnlyEntry(
                reports.reports(), ChangeHeading.BEAMS_REMOVED, testCase.reason());
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keptCases")
    void testAnEditThatLeavesTheInvariantIntactKeepsTheBeam(KeptCase testCase) {
        var beamed = beamedLine();

        ReportRecorder.whileEditing(beamed.line(), testCase.edit(), reports -> {
            assertThat(beamed.line().spanRegistry().findSpans(Beam.class)).containsExactly(beamed.beam());
            assertThat(reports.reports()).isEmpty();
        });
    }

    static Stream<RemovalCase> removalCases() {
        return Stream.of(
            new RemovalCase("deleting all but the last note",
                line -> line.removeRange(new ElementRange(ANCHOR_INDEX, END_INDEX - 1)),
                ChangeReason.General.ENDPOINT_DELETED),
            new RemovalCase("replacing an interior note with a crotchet",
                line -> line.setElement(INTERIOR_INDEX, crotchet()),
                ChangeReason.General.BEAM_NOT_BEAMABLE),
            new RemovalCase("replacing the end of a beam of two notes with a crotchet",
                new ElementRange(ANCHOR_INDEX, INTERIOR_INDEX),
                line -> line.setElement(INTERIOR_INDEX, crotchet()),
                ChangeReason.General.BEAM_NOT_BEAMABLE),
            insertionRemoval("inserting a rest inside it", StaffElementFactory::crotchetRest),
            insertionRemoval("inserting a barline inside it", StaffElementFactory::singleBarline),
            insertionRemoval("inserting a breath mark inside it", StaffElementFactory::breathMark),
            insertionRemoval("inserting a key change inside it", () -> keyChange(Key.ONE_SHARP)),
            new RemovalCase("inserting a rest at the index of the last note",
                line -> line.addElement(END_INDEX, crotchetRest()),
                ChangeReason.General.BEAM_INSERTION_NOT_BEAMABLE)
        );
    }

    static Stream<KeptCase> keptCases() {
        return Stream.of(
            new KeptCase("deleting an interior member",
                line -> line.removeRange(ElementRange.single(INTERIOR_INDEX))),
            new KeptCase("replacing a note outside the beam with a crotchet",
                line -> line.setElement(OUTSIDE_INDEX, crotchet())),
            new KeptCase("replacing an interior note with a grace note, which the beam passes over",
                line -> line.setElement(INTERIOR_INDEX, graceQuaver())),
            new KeptCase("replacing the end with a semiquaver",
                line -> line.setElement(END_INDEX, semiquaver())),
            new KeptCase("inserting a quaver inside it",
                line -> line.addElement(INTERIOR_INDEX, quaver())),
            new KeptCase("inserting a grace note inside it, which the beam passes over",
                line -> line.addElement(INTERIOR_INDEX, graceQuaver())),
            new KeptCase("modifying a member",
                line -> line.write((NoteElement) line.getElement(INTERIOR_INDEX),
                    new ElementWrite.SetDots(Dots.ONE))),
            new KeptCase("inserting a rest at the index of the first note",
                line -> line.addElement(ANCHOR_INDEX, crotchetRest())),
            new KeptCase("inserting a rest directly after the last note",
                line -> line.addElement(OUTSIDE_INDEX, crotchetRest()))
        );
    }

    /** A removal by inserting what {@code inserted} makes between two members. */
    private static RemovalCase insertionRemoval(String description, Supplier<? extends StaffElement> inserted) {
        return new RemovalCase(description,
            line -> line.addElement(INTERIOR_INDEX, inserted.get()),
            ChangeReason.General.BEAM_INSERTION_NOT_BEAMABLE);
    }

    /**
     * A line of quavers with one tied, and the range a beam is asked over.
     *
     * @param description the case, as the test's display name
     * @param tiedFrom    the index of the note tied to the next note
     * @param range       the range the beam is asked over
     */
    private record TiedRangeCase(String description, int tiedFrom, ElementRange range) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("refusedTiedRanges")
    void testARangeHoldingBothNotesOfATieIsRefused(TiedRangeCase testCase) {
        var line = tiedLine(testCase.tiedFrom());

        assertThat(Beam.spanning(line, testCase.range())).isEqualTo(new Spanning.Refused<Beam>(
            ChangeReason.General.BEAM_TIED_NOTES, Spanning.Cause.RANGE, ChangeHeading.BEAMS_REMOVED));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("acceptedTiedRanges")
    void testARangeHoldingOnlyOneNoteOfATieIsBeamed(TiedRangeCase testCase) {
        var line = tiedLine(testCase.tiedFrom());

        assertThat(Beam.spanning(line, testCase.range())).isInstanceOf(Spanning.Spanned.class);
    }

    static Stream<TiedRangeCase> refusedTiedRanges() {
        return Stream.of(
            new TiedRangeCase("a tie between the first two notes of the range", ANCHOR_INDEX, BEAMED),
            new TiedRangeCase("a tie between the last two notes of the range", END_INDEX - 1, BEAMED)
        );
    }

    static Stream<TiedRangeCase> acceptedTiedRanges() {
        return Stream.of(
            new TiedRangeCase("a last note tied to a note outside the range", END_INDEX, BEAMED),
            new TiedRangeCase("a first note tied from a note outside the range", ANCHOR_INDEX - 1, BEAMED)
        );
    }

    private static Line tiedLine(int tiedFrom) {
        var notes = quavers();
        var song = buildSong(line -> {
            notes.forEach(line::append);
            line.line().addTie(notes.get(tiedFrom));
        });

        return song.getLine(FIRST_LINE);
    }

    /**
     * A beamed group, and how far each stem is shortened.
     *
     * @param description        the group, as the test's display name
     * @param notes              makes the notes of the group, all of them beamed; the first and
     *                           the last are not grace notes
     * @param frenchShortenings  {@link Beam.Member#frenchShortening()} of each member, in order
     */
    private record GroupCase(
        String description,
        Supplier<List<NoteElement>> notes,
        List<Integer> frenchShortenings
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("groupCases")
    void testAStemIsShortenedByTheBeamsItSharesWithBothNeighborsLessOne(GroupCase testCase) {
        var shortenings = beamOverAll(testCase.notes().get()).members().stream()
            .map(Beam.Member::frenchShortening)
            .toList();

        assertThat(shortenings).isEqualTo(testCase.frenchShortenings());
    }

    static Stream<GroupCase> groupCases() {
        return Stream.of(
            new GroupCase("every stem carries a single beam",
                () -> List.of(quaver(), quaver(), quaver()),
                List.of(NOT_SHORTENED, NOT_SHORTENED, NOT_SHORTENED)),
            new GroupCase("sixteenths shorten the middle stem by one level",
                () -> List.of(semiquaver(), semiquaver(), semiquaver()),
                List.of(NOT_SHORTENED, SHORTENED_ONE_LEVEL, NOT_SHORTENED)),
            new GroupCase("a 16th, two 32nds and a 16th shorten the 32nd stems by one level",
                () -> List.of(semiquaver(), demiSemiquaver(), demiSemiquaver(), semiquaver()),
                List.of(NOT_SHORTENED, SHORTENED_ONE_LEVEL, SHORTENED_ONE_LEVEL, NOT_SHORTENED)),
            new GroupCase("thirty-seconds throughout shorten the inner stems by two levels",
                () -> List.of(demiSemiquaver(), demiSemiquaver(), demiSemiquaver(), demiSemiquaver()),
                List.of(NOT_SHORTENED, SHORTENED_TWO_LEVELS, SHORTENED_TWO_LEVELS, NOT_SHORTENED)),
            new GroupCase("a break in the secondary beam shortens no stem",
                () -> List.of(semiquaver(), semiquaver(), quaver(), semiquaver(), semiquaver()),
                List.of(NOT_SHORTENED, NOT_SHORTENED, NOT_SHORTENED, NOT_SHORTENED, NOT_SHORTENED)),
            new GroupCase("a quaver among sixteenths leaves the sixteenths to stack the beams",
                () -> List.of(quaver(), semiquaver(), quaver()),
                List.of(NOT_SHORTENED, NOT_SHORTENED, NOT_SHORTENED)),
            new GroupCase("a grace note between members is neither counted nor a neighbor",
                () -> List.of(semiquaver(), graceQuaver(), semiquaver(), semiquaver()),
                List.of(NOT_SHORTENED, SHORTENED_ONE_LEVEL, NOT_SHORTENED))
        );
    }
}
