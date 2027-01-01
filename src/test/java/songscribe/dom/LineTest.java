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

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.function.BiConsumer;
import java.util.function.Consumer;
import java.util.function.Supplier;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BatchReplay.BatchRecorder;
import songscribe.dom.BatchReplay.ReportRecorder;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.message.mutation.ElementModification;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.EMPTY_LINE;
import static songscribe.dom.SongFactory.addLines;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SongFactory.testLayout;
import static songscribe.dom.SpanFactory.DUPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.TRIPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.ratioOf;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.SpanFactory.tupletOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.dom.TempoSongs.NO_MARK;
import static songscribe.dom.TempoSongs.marked;

/**
 * What {@link Line} promises about a position and about a run landing at one.
 *
 * <p>{@link Line#insertRun} repairs both of its seams — the successor's against the last element
 * of the run, the predecessor's against the first — and a glissando loses its target to an
 * insertion, to {@link Line#deleteRange} and to {@link Line#replace} alike, each reported once.
 * {@link Line#canInsertElementAt} and
 * {@link Line#canBearSyllableAt} are the two questions every caller asks about a position, and
 * both turn on the closed pairs a line can hold. {@link Line#keyAtEndOfLineAfterRemoving} reads
 * the key the line leaves off in once a range is gone, and an append keeps the
 * song's terminal last.
 *
 * <p>An element is on a line exactly while the line holds it, and so is everything hanging on it.
 * {@link Line#setKey} holds no key where the line would inherit the one it is given.
 *
 * <p>{@link Line#ownedTies} lists a tie once in each line that draws it, with the elements it is
 * drawn over there and the edge it runs off.
 *
 * <p>{@link Line#write} records a write whose snapshots share no mark with the song, and records
 * nothing in a load, where no edit need be open.
 *
 * <p>{@link Line#takesTempoChangeAt} and {@link Line#takesBeatChangeAt} say which elements take a
 * tempo change and which take a beat change.
 *
 * <p>{@link Line#performedTicksAt} gives a tuplet's elements times that add up to the time of the
 * tuplet, and gives each element its own played duration at the tuplet's ratio.
 */
class LineTest extends UnitTest {

    /** The index the run lands at in every fixture here: after the line's first element. */
    private static final int RUN_INDEX = 1;

    /** The notes of the written value whose time a group of five or more takes. */
    private static final int LARGE_GROUP_NORMAL_NOTES = 4;

    private static final int TIED = 3;

    /**
     * One edit that changes which element follows the line's first note.
     *
     * @param description      the edit, as part of the test's display name
     * @param edit             performs it on a line holding the note and its follower
     * @param leavesNoteBehind whether a pitched note stands directly after the first note
     *     afterwards, by way of this edit's insertion or replacement
     */
    private record FollowerEdit(String description, Consumer<Line> edit, boolean leavesNoteBehind) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * One slide on the first note, under one {@link FollowerEdit}.
     *
     * @param description the case, as the test's display name
     * @param slide       the slide the first note carries before the edit
     * @param edit        the edit that changes its follower
     */
    private record SlideCase(String description, Slide slide, FollowerEdit edit) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<FollowerEdit> followerEdits() {
        return Stream.of(
            new FollowerEdit("a non-pitched run inserted after it",
                line -> insertRun(line, List.of(singleBarline(), keyChange(Key.NO_ACCIDENTALS))), false),
            new FollowerEdit("a pitched run inserted after it",
                line -> insertRun(line, List.of(crotchet(), crotchet())), true),
            new FollowerEdit("its follower deleted",
                line -> line.deleteRange(
                    line.effectiveRange(new StaffElementRun.ElementRange(RUN_INDEX, RUN_INDEX))),
                false),
            new FollowerEdit("its follower replaced with a rest",
                line -> line.setElement(RUN_INDEX, crotchetRest()), false),
            new FollowerEdit("its follower replaced with a single barline",
                line -> line.setElement(RUN_INDEX, singleBarline()), false),
            new FollowerEdit("its follower replaced with a repeat",
                line -> line.setElement(RUN_INDEX, repeatLeft()), false),
            new FollowerEdit("its follower replaced with a pitched note",
                line -> line.setElement(RUN_INDEX, quaver()), true));
    }

    /** Every {@link Slide} crossed with every {@link FollowerEdit}. */
    static Stream<SlideCase> slideCases() {
        return Stream.of(Slide.values())
            .flatMap(slide -> followerEdits()
                .map(edit -> new SlideCase(slide + ", " + edit.description(), slide, edit)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("slideCases")
    void testASlideSurvivesAChangeOfFollowerUnlessItsTargetIsGone(SlideCase testCase) {
        var line = detachedLine();
        var source = crotchet();
        source.setSlide(testCase.slide());
        line.addElement(source);
        line.addElement(crotchet());
        // A note behind the follower, so a deletion of the follower brings up another note.
        line.addElement(crotchet());

        testCase.edit().edit().accept(line);

        // Slide's own contract: a glissando connects to the note that follows, a fall has no
        // target. Only a slide with a target can lose it.
        var hasTarget = switch (testCase.slide()) {
            case GLISSANDO -> true;
            case FALL -> false;
        };
        var expectedSlide = hasTarget && !testCase.edit().leavesNoteBehind() ? null : testCase.slide();

        assertThat(source.getSlide()).isEqualTo(expectedSlide);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("followerEdits")
    void testAGlissandoThatLosesItsSecondNoteIsReportedOnce(FollowerEdit testCase) {
        // No two notes next to each other sound the same pitch, because such a glissando goes unreported.
        var line = LineStartNotation.song("3/ N 3", EMPTY_LINE).getLine(0);

        ReportRecorder.whileEditing(line, testCase.edit(), reports -> {
            if (testCase.leavesNoteBehind()) {
                assertThat(reports.entries()).isEmpty();
            } else {
                assertThat(reports.entries()).containsExactly(new ReportedChange(
                    ChangeHeading.GLISSANDOS_REMOVED,
                    ChangeReason.General.GLISSANDO_NO_SECOND_NOTE,
                    ReportedChanges.onLine(0)));
            }
        });
    }

    /**
     * One index on {@link #pairedLine()}, and what the line's two position questions answer there.
     *
     * @param description       the case, as the test's display name
     * @param index             the index being asked about
     * @param canInsert         whether an element may be inserted in front of the element there
     * @param canBearSyllable   whether a syllable may be written on the element there
     */
    private record PositionCase(
        String description,
        int index,
        boolean canInsert,
        boolean canBearSyllable
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * A line holding both closed pairs: a grace note with the note it decorates at 0–1, first on
     * the line, and a key change behind its barline at 2–3, then a note.
     */
    private static Line pairedLine() {
        return lineOf(LyricNotes.pairedGrace(null), crotchet(),
            singleBarline(), keyChange(Key.TWO_SHARPS), crotchet());
    }

    static Stream<PositionCase> positionCases() {
        return Stream.of(
            new PositionCase("the slot in front of a grace note is outside the pair, and the grace carries the syllable",
                0, true, true),
            new PositionCase("the slot in front of a paired grace note's host is inside the pair, and the host takes no syllable",
                1, false, false),
            new PositionCase("the barline a key change stands behind takes an insertion, not a syllable",
                2, true, false),
            new PositionCase("the slot in front of a key change is inside the pair",
                3, false, false),
            new PositionCase("a note clear of both pairs takes an insertion in front of it and a syllable on it",
                4, true, true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("positionCases")
    void testCanInsertElementAtRefusesOnlyTheSlotsInsideAPair(PositionCase testCase) {
        assertThat(pairedLine().canInsertElementAt(testCase.index()))
            .isEqualTo(testCase.canInsert());
    }

    @Test
    void testCanInsertElementAtAcceptsTheSlotPastTheLastElement() {
        var line = pairedLine();

        assertThat(line.canInsertElementAt(line.elementCount()))
            .as("nothing stands past the last element, so there is no pair there to split")
            .isTrue();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("positionCases")
    void testCanBearSyllableAtRefusesEveryElementNoSyllableCanBeSungOn(PositionCase testCase) {
        assertThat(pairedLine().canBearSyllableAt(testCase.index()))
            .isEqualTo(testCase.canBearSyllable());
    }

    /** The keys of {@link #keyLine()}: the one it runs in, and the two its key changes establish. */
    private static final Key RUNNING_KEY = Key.NO_ACCIDENTALS;
    private static final Key FIRST_CHANGE_KEY = Key.TWO_SHARPS;
    private static final Key SECOND_CHANGE_KEY = Key.THREE_FLATS;

    /** {@link #keyLine()}, by position. */
    private static final int FIRST_NOTE = 0;
    private static final int FIRST_KEY_CHANGE = 2;
    private static final int SECOND_KEY_CHANGE = 5;
    private static final int LAST_NOTE = 6;

    /**
     * A line in {@link #RUNNING_KEY} holding {@code note, barline, key change, note, barline,
     * key change, note}, the key changes establishing {@link #FIRST_CHANGE_KEY} and then
     * {@link #SECOND_CHANGE_KEY}.
     */
    private static Line keyLine() {
        var line = lineOf(
            crotchet(), singleBarline(), keyChange(FIRST_CHANGE_KEY),
            crotchet(), singleBarline(), keyChange(SECOND_CHANGE_KEY),
            crotchet());
        line.setKey(RUNNING_KEY);

        return line;
    }

    /**
     * One range removed from {@link #keyLine()} and the key the line then leaves off in.
     *
     * @param description the case, as the test's display name
     * @param named       the range a caller names, before widening
     * @param expected    the key the line leaves off in without it
     */
    private record KeyAfterRemovingCase(String description, StaffElementRun.ElementRange named, Key expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<KeyAfterRemovingCase> keyAfterRemovingCases() {
        return Stream.of(
            new KeyAfterRemovingCase("a key change surviving after the range decides",
                StaffElementRun.ElementRange.single(FIRST_KEY_CHANGE), SECOND_CHANGE_KEY),
            new KeyAfterRemovingCase("with none surviving, the key in effect before the range",
                StaffElementRun.ElementRange.single(SECOND_KEY_CHANGE), FIRST_CHANGE_KEY),
            new KeyAfterRemovingCase("a range from index 0 leaves the running key",
                new StaffElementRun.ElementRange(FIRST_NOTE, LAST_NOTE), RUNNING_KEY));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyAfterRemovingCases")
    void testKeyAtEndOfLineAfterRemovingReadsTheSurvivingKeyChangeElseTheKeyBeforeTheRange(
        KeyAfterRemovingCase testCase) {

        var line = keyLine();

        assertThat(line.keyAtEndOfLineAfterRemoving(line.effectiveRange(testCase.named())))
            .isEqualTo(testCase.expected());
    }

    @Test
    void testAppendingToTheLastLineOfASongKeepsTheTerminalLast() {
        var song = EditRelay.blankSong(SongFactory.TEST_LINE_WIDTH);
        var line = lastLine(song);
        var terminal = line.getElement(terminalIndex(song));

        assertThat(terminal.isSongTerminal())
            .as("the fixture reaches the case only if the line carries its song's terminal")
            .isTrue();

        var appended = List.of(crotchet(), crotchet(), crotchet());

        song.withModification(() -> appended.forEach(line::addElement));

        var expected = new ArrayList<StaffElement>(appended);
        expected.add(terminal);

        assertThat(line.getElements(new StaffElementRun.ElementRange(0, line.elementCount() - 1)))
            .containsExactlyElementsOf(expected);
    }

    @Test
    void testOnlyTheBarThatEndsTheSongIsItsTerminal() {
        var song = compactSong(Key.NO_ACCIDENTALS, "N :|", "N :|");
        var firstLine = song.getLine(0);
        var lastLine = lastLine(song);
        var lastBarIndex = lastLine.elementCount() - 1;
        var terminal = lastLine.getElement(lastBarIndex);

        assertThat(terminal.isSongTerminal()).as("the closing repeat that ends the song").isTrue();
        assertThat(firstLine.getElement(firstLine.elementCount() - 1).isSongTerminal())
            .as("the closing repeat of a line that is not the last")
            .isFalse();
        assertThat(lastLine.getElement(lastBarIndex - 1).isSongTerminal())
            .as("the note of the last line")
            .isFalse();
        assertThat(terminal.clone().isSongTerminal()).as("a copy of the closing repeat").isFalse();
    }

    @Test
    void testTheSpansOfAReplacedElementFollowTheReplacement() {
        var line = detachedLine();
        var before = crotchet();
        var replaced = crotchet();
        var after = crotchet();
        line.addElement(before);
        line.addElement(replaced);
        line.addElement(after);

        // Hairpins, because a hairpin survives the replacement of an endpoint by another note.
        var beforeIndex = line.getElementIndex(before);
        var replacedIndex = line.getElementIndex(replaced);
        var afterIndex = line.getElementIndex(after);
        var endingOnIt = hairpinOver(line, Hairpin.Kind.CRESCENDO, new ElementRange(beforeIndex, replacedIndex));
        var anchoredOnIt = hairpinOver(line, Hairpin.Kind.DIMINUENDO, new ElementRange(replacedIndex, afterIndex));
        endingOnIt.addTo();
        anchoredOnIt.addTo();

        var replacement = crotchet();
        line.setElement(line.getElementIndex(replaced), replacement);

        assertThat(line.spanRegistry().getSpans()).containsExactlyInAnyOrder(endingOnIt, anchoredOnIt);
        assertThat(endingOnIt.getEndElement()).isSameAs(replacement);
        assertThat(anchoredOnIt.getAnchorElement()).isSameAs(replacement);
    }

    /** The index every membership case edits at: between two other notes. */
    private static final int MEMBER_INDEX = 1;

    private static final int MEMBERSHIP_LINE_LENGTH = 3;

    /**
     * One edit that moves an element into or out of a line.
     *
     * @param description the case, as the test's display name
     * @param edit        performs it on the line at {@link #MEMBER_INDEX}, given the element that
     *                    enters, which for an exit is the element that takes the leaving one's place
     */
    private record MembershipEdit(String description, BiConsumer<Line, StaffElement> edit) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MembershipEdit> exits() {
        return Stream.of(
            new MembershipEdit("removed",
                (line, unused) -> line.removeRange(StaffElementRun.ElementRange.single(MEMBER_INDEX))),
            new MembershipEdit("replaced",
                (line, replacement) -> line.setElement(MEMBER_INDEX, replacement)));
    }

    static Stream<MembershipEdit> entries() {
        return Stream.of(
            new MembershipEdit("inserted",
                (line, entering) -> line.addElement(MEMBER_INDEX, entering)),
            new MembershipEdit("put in another's place",
                (line, entering) -> line.setElement(MEMBER_INDEX, entering)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("exits")
    void testAnElementLeavingTheLineIsOnNoLine(MembershipEdit exit) {
        var line = membershipLine();
        var leaving = line.getElement(MEMBER_INDEX);

        exit.edit().accept(line, crotchet());

        assertThat(line.contains(leaving)).isFalse();
        assertThat(leaving.getParentLine()).isNull();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("entries")
    void testAnElementEnteringTheLineIsOnIt(MembershipEdit entry) {
        var line = membershipLine();
        var entering = crotchet();

        entry.edit().accept(line, entering);

        assertThat(line.contains(entering)).isTrue();
        assertThat(entering.getParentLine()).isSameAs(line);
    }

    private static Line membershipLine() {
        return lineOf(Stream.generate(StaffElementFactory::crotchet).limit(MEMBERSHIP_LINE_LENGTH).toList());
    }

    /**
     * One key given to a line that inherits {@link #RUNNING_KEY}, and what the line then holds as
     * its own.
     *
     * @param description the case, as the test's display name
     * @param given       the key passed to {@link Line#setKey}
     * @param held        the line's own key afterwards
     */
    private record SetKeyCase(String description, Key given, @Nullable Key held) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<SetKeyCase> setKeyCases() {
        return Stream.of(
            new SetKeyCase("the key the line would inherit is held as none, so the line goes on inheriting",
                RUNNING_KEY, null),
            new SetKeyCase("any other key is held as given", FIRST_CHANGE_KEY, FIRST_CHANGE_KEY));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("setKeyCases")
    void testSetKeyHoldsNoKeyWhereTheLineWouldInheritTheOneGiven(SetKeyCase testCase) {
        var song = SongFactory.buildSong(
            SongFactory.noteLine(RUNNING_KEY),
            SongFactory.noteLine());
        var inheriting = song.getLine(1);

        song.withModification(() -> inheriting.setKey(testCase.given()));

        assertThat(inheriting.getKey()).isEqualTo(testCase.held());
    }

    @Test
    void testATieIsOwnedOnceByEachLineThatDrawsItAndTheEnteringHalfComesFirst() {
        var song = compactSong(Key.NO_ACCIDENTALS, TIED + " ~ " + TIED + " " + TIED + " ~", TIED + " ~ " + TIED);
        var firstLine = song.getLine(0);
        var secondLine = song.getLine(1);

        var lastOfFirstLine = firstLine.elementCount() - 1;

        var inFirstLine = firstLine.noteAt(0).tie();
        var acrossTheBreak = firstLine.noteAt(lastOfFirstLine).tie();
        var inSecondLine = secondLine.noteAt(0).tie();

        assertThat(firstLine.ownedTies())
            .extracting(Line.TiePlacement::tie, Line.TiePlacement::range, Line.TiePlacement::openEdge)
            .containsExactly(
                tuple(inFirstLine, new ElementRange(0, 1), null),
                tuple(acrossTheBreak, ElementRange.single(lastOfFirstLine), Line.Edge.END));
        assertThat(secondLine.ownedTies())
            .extracting(Line.TiePlacement::tie, Line.TiePlacement::range, Line.TiePlacement::openEdge)
            .containsExactly(
                tuple(acrossTheBreak, ElementRange.single(0), Line.Edge.START),
                tuple(inSecondLine, new ElementRange(0, 1), null));
    }

    @Test
    void testARecordedWriteKeepsNoMarkTheSongHolds() {
        var song = compactSong(Key.NO_ACCIDENTALS, String.valueOf(TIED));
        var line = song.getLine(0);
        var note = line.getElement(0);
        var fermata = new FermataAttachment();
        BatchRecorder.whileRecording(song, recorder -> {
            song.withModification(() -> line.write(note, new ElementWrite.PutAttachment(fermata)));

            assertThat(note.findAttachment(fermata.kind())).as("the live note").isSameAs(fermata);
            var modifications = recorder.edits().getFirst().batch().mutations().stream()
                .filter(ElementModification.class::isInstance)
                .map(ElementModification.class::cast)
                .toList();
            assertThat(modifications).singleElement().satisfies(
                modification -> assertThat(modification.afterElement().findAttachment(fermata.kind()))
                    .as("the record's after snapshot").isNotNull().isNotSameAs(fermata));
        });
    }

    @Test
    void testAWriteInALoadLandsWithNoEditOpen() {
        var song = Song.newInLoad(SongFactory.testPageSetup(), testLayout()).song();
        var note = crotchet();
        addLines(song, draft -> draft.append(note));
        var fermata = new FermataAttachment();
        song.getLine(0).write(note, new ElementWrite.PutAttachment(fermata));

        assertThat(note.findAttachment(fermata.kind())).isSameAs(fermata);
    }

    /**
     * A tuplet over a whole line.
     *
     * @param description the group, as the test's display name
     * @param grade       the number the tuplet prints
     * @param ratio       the time the group takes
     * @param elements    the elements under the tuplet, in order
     */
    private record TupletCase(
        String description,
        TupletGrade grade,
        TupletNormalTime ratio,
        List<Supplier<NoteElement>> elements
    ) {

        private Line line() {
            var song = SongFactory.buildSong(line -> elements.forEach(element -> line.append(element.get())));
            var line = song.getLine(0);
            var range = new ElementRange(0, elements.size() - 1);
            addWithoutTracking(song, () -> tupletOver(line, range, grade, ratio));

            return line;
        }

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * For each grade a group of equal semiquavers, whose shares are not whole numbers of ticks for
     * some grades, so rounding each element by itself would not add up to the group's time. Then
     * groups that mix note values, where an equal share for each element is wrong.
     */
    private static Stream<TupletCase> tupletCases() {
        var equalNotes = Stream.of(TupletGrade.values()).map(grade -> {
            var normalNotes = switch (grade) {
                case DUPLET, QUADRUPLET -> DUPLET_NORMAL_NOTES;
                case TRIPLET -> TRIPLET_NORMAL_NOTES;
                case QUINTUPLET, SEXTUPLET, SEPTUPLET -> LARGE_GROUP_NORMAL_NOTES;
            };
            Supplier<NoteElement> note = StaffElementFactory::semiquaver;

            return new TupletCase(
                grade + " of semiquavers",
                grade,
                ratioOf(normalNotes, NoteValue.SIXTEENTH),
                Collections.nCopies(grade.number(), note));
        });
        var tripletRatio = ratioOf(TRIPLET_NORMAL_NOTES, NoteValue.EIGHTH);
        var mixedValues = Stream.of(
            new TupletCase("triplet of a crotchet and a quaver", TupletGrade.TRIPLET, tripletRatio,
                List.of(StaffElementFactory::crotchet, StaffElementFactory::quaver)),
            new TupletCase("triplet of a quaver and a crotchet", TupletGrade.TRIPLET, tripletRatio,
                List.of(StaffElementFactory::quaver, StaffElementFactory::crotchet)),
            new TupletCase("triplet with a dotted quaver", TupletGrade.TRIPLET, tripletRatio,
                List.of(
                    StaffElementFactory::dottedQuaver,
                    StaffElementFactory::semiquaver,
                    StaffElementFactory::quaver)));

        return Stream.concat(equalNotes, mixedValues);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tupletCases")
    void testATupletsElementsTogetherTakeThePerformedTimeOfTheirTotalDuration(TupletCase testCase) {
        var line = testCase.line();
        var indices = IntStream.range(0, line.elementCount());
        var totalWritten = IntStream.range(0, line.elementCount())
            .map(index -> line.getElement(index).playedDuration())
            .sum();
        var exact = (double) totalWritten * testCase.ratio().normalNotes() / testCase.grade().number();

        assertThat((long) indices.map(line::performedTicksAt).sum()).isEqualTo(Math.round(exact));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("tupletCases")
    void testEachElementOfATupletTakesItsOwnPlayedDurationAtTheRatioToWithinOneTick(TupletCase testCase) {
        var line = testCase.line();

        assertThat(IntStream.range(0, line.elementCount())).allSatisfy(index -> {
            var exact = (double) line.getElement(index).playedDuration()
                * testCase.ratio().normalNotes()
                / testCase.grade().number();

            assertThat((double) line.performedTicksAt(index)).isCloseTo(exact, within(1.0));
        });
    }

    private static Line lastLine(Song song) {
        return song.getLine(song.lineCount() - 1);
    }

    /** The index of the last element of {@code song}'s last line, where its terminal stands. */
    private static int terminalIndex(Song song) {
        return lastLine(song).elementCount() - 1;
    }

    private static void insertRun(Line line, List<StaffElement> elements) {
        line.insertRun(RUN_INDEX, elements);
    }

    private static final int SONG_START = 0;
    private static final int PLAIN_NOTE = 1;
    private static final ElementRange TRIPLET = new ElementRange(2, 4);
    private static final int TRIPLET_START = TRIPLET.begin();
    private static final int LATER_TRIPLET_NOTE = TRIPLET.end();
    private static final int LINE_LENGTH = TRIPLET.end() + 1;

    private record MarkCase(
        String description,
        int index,
        @Nullable Attachment mark,
        boolean takesTempoChange,
        boolean takesBeatChange
    ) {}

    static Stream<MarkCase> markCases() {
        return Stream.of(
            new MarkCase("the song's first element", SONG_START, NO_MARK, false, false),
            new MarkCase("a bare note", PLAIN_NOTE, NO_MARK, true, true),
            new MarkCase("a note that holds a tempo change", PLAIN_NOTE, tempoChange(), true, false),
            new MarkCase("a note that holds a beat change", PLAIN_NOTE, beatChange(), false, true),
            new MarkCase("the first note of a tuplet", TRIPLET_START, NO_MARK, true, true),
            new MarkCase("a later note of a tuplet", LATER_TRIPLET_NOTE, NO_MARK, false, false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testAnElementTakesAMarkByItsPlaceAndTheMarkItHolds(MarkCase testCase) {
        var line = lineOfQuavers(LINE_LENGTH);
        var song = line.getSong();
        var index = testCase.index();

        addWithoutTracking(song, () -> tripletOver(line, TRIPLET, NoteValue.EIGHTH));
        song.withoutMutationTracking(() -> marked(line.getElement(index), testCase.mark()));

        assertThat(line.takesTempoChangeAt(index)).as("tempo change").isEqualTo(testCase.takesTempoChange());
        assertThat(line.takesBeatChangeAt(index)).as("beat change").isEqualTo(testCase.takesBeatChange());
    }

    private static Attachment tempoChange() {
        return new TempoChangeAttachment(Tempo.DEFAULT);
    }

    private static Attachment beatChange() {
        return TempoSongs.beatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET);
    }
}
