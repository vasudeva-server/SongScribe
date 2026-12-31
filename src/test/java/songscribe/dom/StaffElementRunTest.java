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
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.StaffElementFactory.annotatedBar;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.dom.StaffElementFactory.barTypes;
import static songscribe.dom.StaffElementFactory.barTypesBeforeTheSongsEnd;
import static songscribe.dom.StaffElementFactory.breathMark;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.keyChange;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.dom.StaffElementFactory.soundingElementOf;

/**
 * What {@link StaffElementRun} promises about a note's real neighbors and about where content
 * may land on a run: a grace note is transparent to {@link StaffElementRun#previousNonGraceIndex}
 * and {@link StaffElementRun#nonGraceRange}, the element asked from is never its own answer, and
 * a direction — or a range — holding nothing but grace notes has no neighbor, or no narrowed
 * range, to offer. {@link StaffElementRun#canInsertRunAt}
 * composes the breath-mark placement rule for a run's two ends with the single-element insertion
 * rule it otherwise defers to, and {@link StaffElementRun#canInsertKeyChangeAt} adds a mid-line
 * key change's own slot rules to both, and {@link StaffElementRun#canReplaceElementAt} refuses
 * either half of a pair, and a bar in front of a line start for anything but another bar.
 * {@link StaffElementRun#effectiveRange} widens a named range over
 * the element paired with either end, behind every kind of bar a key change can stand behind and
 * over the single barline of a line start whose whole opening goes,
 * {@link StaffElementRun#leavesLineStartWithoutBar} says whether the deletion of that range takes the
 * last bar in front of a line start,
 * and {@link StaffElementRun#beginIncludingKeyChangeBarline} takes the barline half of that
 * widening without the grace-note half. {@link StaffElementRun#keyBefore(int, Key)} reads the key
 * a position is in under a supposed start key. {@link StaffElementRun#joinedRepeatIndex} joins a
 * closing repeat and the opening repeat directly behind it, and no other two bars. A glissando
 * leads where {@link StaffElementRun#glissandoTargetAt} says, which agrees with
 * {@link StaffElementRun#pitchedNoteAfter} and {@link StaffElementRun#hasGlissandoWithoutSecondNote}.
 */
class StaffElementRunTest extends UnitTest {

    /**
     * One {@link StaffElementRun#previousNonGraceIndex} lookup and the index it must answer.
     *
     * @param description the case, as the test's display name
     * @param from        the index the lookup asks from
     * @param expected    the neighbor's index, or {@code null} when the run offers none
     */
    private record NeighborCase(String description, int from, @Nullable Integer expected) {}

    /** The fixture line, by position: a grace note, a note, two grace notes, a note, a grace note. */
    private static final int LEADING_GRACE = 0;
    private static final int FIRST_NOTE = 1;
    private static final int FIRST_INNER_GRACE = 2;
    private static final int SECOND_INNER_GRACE = 3;
    private static final int LAST_NOTE = 4;
    private static final int TRAILING_GRACE = 5;

    /**
     * The fixture line for {@link StaffElementRun#canInsertRunAt}, by position: a note, a rest, a
     * barline, a note, a note, a breath mark, a note, a grace note paired with the note after it,
     * and that note — the host of the pair.
     */
    private static final int AFTER_REST = 2;
    private static final int AFTER_BARLINE = 3;
    private static final int AFTER_NOTE = 4;
    private static final int AT_EXISTING_BREATH_MARK = 5;
    private static final int GRACE_PAIR_HOST = 8;

    /** In a run of two notes and one more element, the slot in front of that element. */
    private static final int SLOT_AFTER_TWO_NOTES = 2;

    /**
     * The fixture line for the pairing rule, by position: a note, a barline, the key change behind
     * it, a note, the breath mark after it, a grace note paired with the note after it, that note,
     * a note paired with nothing, and a barline no key change stands behind.
     */
    private static final int PAIRING_BARLINE = 1;
    private static final int PAIRING_KEY_CHANGE = 2;
    private static final int PAIRING_NOTE_BEFORE_BREATH_MARK = 3;
    private static final int PAIRING_BREATH_MARK = 4;
    private static final int PAIRING_GRACE = 5;
    private static final int PAIRING_HOST = 6;
    private static final int PAIRING_LONE_NOTE = 7;
    private static final int PAIRING_LONE_BARLINE = 8;
    private static final int PAST_THE_PAIRING_LINE = 9;

    /** The song-start rule's lines in compact notation: two notes, and a line with none. */
    private static final String TWO_NOTES = "3 3";
    private static final String NO_NOTES = "";
    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;

    /** A staff position other than the one {@link ElementType#newInstance} gives a note. */
    private static final int GLISSANDO_SOURCE_POSITION = 3;

    /** One staff position lower, where an E sharp sounds the pitch of the source's F. */
    private static final int BELOW_GLISSANDO_SOURCE_POSITION = GLISSANDO_SOURCE_POSITION + 1;

    private Line line;
    private Line insertRunLine;
    private Line pairingLine;

    @BeforeAll
    void buildLine() {
        line = detachedLine();
        line.addElement(graceQuaver());
        line.addElement(crotchet());
        line.addElement(graceQuaver());
        line.addElement(graceQuaver());
        line.addElement(crotchet());
        line.addElement(graceQuaver());
    }

    @BeforeAll
    void buildInsertRunLine() {
        insertRunLine = detachedLine();
        insertRunLine.addElement(crotchet());
        insertRunLine.addElement(crotchetRest());
        insertRunLine.addElement(singleBarline());
        insertRunLine.addElement(crotchet());
        insertRunLine.addElement(crotchet());
        insertRunLine.addElement(breathMark());
        insertRunLine.addElement(crotchet());

        var pairedGrace = LyricNotes.pairedGrace(null);
        insertRunLine.addElement(pairedGrace);
        insertRunLine.addElement(crotchet());
    }

    @BeforeAll
    void buildPairingLine() {
        pairingLine = detachedLine();
        pairingLine.addElement(crotchet());
        pairingLine.addElement(singleBarline());
        pairingLine.addElement(keyChange(Key.TWO_SHARPS));
        pairingLine.addElement(crotchet());
        pairingLine.addElement(breathMark());

        var pairedGrace = LyricNotes.pairedGrace(null);
        pairingLine.addElement(pairedGrace);
        pairingLine.addElement(crotchet());
        pairingLine.addElement(crotchet());
        pairingLine.addElement(singleBarline());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("neighborCases")
    void testTheNearestNonGraceNeighborStepsOverGraceNotesAndIsAbsentPastTheEnds(NeighborCase testCase) {
        assertThat(line.previousNonGraceIndex(testCase.from())).isEqualTo(testCase.expected());
    }

    static Stream<NeighborCase> neighborCases() {
        return Stream.of(
            new NeighborCase("a run of grace notes before is stepped over", LAST_NOTE, FIRST_NOTE),
            new NeighborCase("a single grace note before is stepped over", SECOND_INNER_GRACE, FIRST_NOTE),
            new NeighborCase("only a grace note before leaves no predecessor", FIRST_NOTE, null),
            new NeighborCase("nothing before leaves no predecessor", LEADING_GRACE, null)
        );
    }

    /**
     * One {@link StaffElementRun#nonGraceRange} call and the range it must narrow to.
     *
     * @param description the case, as the test's display name
     * @param range        the range to narrow
     * @param expected     the narrowed range, or {@code null} when {@code range} holds only
     *                     grace notes
     */
    private record NonGraceRangeCase(
        String description, StaffElementRun.ElementRange range, StaffElementRun.@Nullable ElementRange expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("nonGraceRangeCases")
    void testNonGraceRangeNarrowsToTheNonGraceEndpoints(NonGraceRangeCase testCase) {
        assertThat(line.nonGraceRange(testCase.range())).isEqualTo(testCase.expected());
    }

    static Stream<NonGraceRangeCase> nonGraceRangeCases() {
        return Stream.of(
            new NonGraceRangeCase("grace notes at both ends are excluded",
                new StaffElementRun.ElementRange(LEADING_GRACE, TRAILING_GRACE),
                new StaffElementRun.ElementRange(FIRST_NOTE, LAST_NOTE)),
            new NonGraceRangeCase("a range of only grace notes yields null",
                new StaffElementRun.ElementRange(FIRST_INNER_GRACE, SECOND_INNER_GRACE), null),
            new NonGraceRangeCase("a range with one non-grace element yields that single",
                new StaffElementRun.ElementRange(SECOND_INNER_GRACE, LAST_NOTE),
                StaffElementRun.ElementRange.single(LAST_NOTE))
        );
    }

    /**
     * One {@link StaffElementRun#canInsertRunAt} call and the answer it must give.
     *
     * @param description the case, as the test's display name
     * @param index        the slot the run would be inserted at
     * @param run          the elements that would land there
     * @param expected     whether the run may be inserted
     */
    private record InsertRunCase(
        String description, LineSource lineSource, int index, List<? extends StaffElement> run, boolean expected
    ) {

        /** A case on {@link #insertRunLine}. */
        InsertRunCase(String description, int index, List<? extends StaffElement> run, boolean expected) {
            this(description, INSERT_RUN_LINE, index, run, expected);
        }
    }

    /** Which line a case asks about, given the test instance that holds the shared fixture lines. */
    @FunctionalInterface
    private interface LineSource {
        Line lineOf(StaffElementRunTest test);
    }

    private static final LineSource INSERT_RUN_LINE = test -> test.insertRunLine;
    private static final LineSource PAIRING_LINE = test -> test.pairingLine;
    /** A line whose element at index 1 is the bar in front of a line start. */
    private static final LineSource BAR_OF_LINE_START =
        test -> LineStartNotation.song("*N=a | *N=b").getLine(FIRST_LINE);

    /** A line of a song, for a rule that reads the song: the line's neighbors decide the answer. */
    private static LineSource lineOfSong(int lineIndex, String... notations) {
        return test -> compactSong(Key.NO_ACCIDENTALS, notations).getLine(lineIndex);
    }

    /** The slot of the host in {@link #SONG_STARTING_WITH_GRACE_PAIR}, behind its paired grace note. */
    private static final int SONG_START_HOST = 1;

    /** The first line of a song that opens with a grace note paired with the note after it. */
    private static final LineSource SONG_STARTING_WITH_GRACE_PAIR = test -> buildSong(line -> {
        var pairedGrace = LyricNotes.pairedGrace(null);
        line.append(pairedGrace);
        line.append(crotchet());
    }).getLine(FIRST_LINE);

    /** Every place the first element of the song may land: the lines that precede any element. */
    private static final List<LineSource> SONG_START_LINES = List.of(
        lineOfSong(FIRST_LINE, TWO_NOTES),
        lineOfSong(FIRST_LINE, NO_NOTES),
        lineOfSong(SECOND_LINE, NO_NOTES, TWO_NOTES));

    /** The song-start lines that hold an element at index 0, which is all a replacement can name. */
    private static final List<LineSource> SONG_START_LINES_WITH_AN_ELEMENT_FIRST = List.of(
        lineOfSong(FIRST_LINE, TWO_NOTES),
        lineOfSong(SECOND_LINE, NO_NOTES, TWO_NOTES));

    @ParameterizedTest(name = "{0}")
    @MethodSource("insertRunCases")
    void testCanInsertRunAtComposesInsertionAndBreathMarkRules(InsertRunCase testCase) {
        assertThat(testCase.lineSource().lineOf(this).canInsertRunAt(testCase.index(), testCase.run()))
            .isEqualTo(testCase.expected());
    }

    static Stream<InsertRunCase> insertRunCases() {
        return Stream.of(
            new InsertRunCase("a run starting with a barline is accepted at index 1 of the first line",
                lineOfSong(FIRST_LINE, TWO_NOTES), 1, List.of(singleBarline(), crotchet()), true),
            new InsertRunCase("a run starting with a barline is accepted at index 0 of a line "
                + "that follows a line with elements",
                lineOfSong(SECOND_LINE, TWO_NOTES, TWO_NOTES), 0, List.of(singleBarline(), crotchet()), true),
            new InsertRunCase("a run starting with a note is accepted at index 0 of the first line",
                lineOfSong(FIRST_LINE, TWO_NOTES), 0, List.of(crotchet(), singleBarline()), true),
            new InsertRunCase("a run starting with a note is accepted in a song with no elements",
                lineOfSong(FIRST_LINE, NO_NOTES), 0, List.of(crotchet(), singleBarline()), true),
            new InsertRunCase("a breath mark leading a run after a barline is refused",
                AFTER_BARLINE, List.of(breathMark()), false),
            new InsertRunCase("a breath mark leading a run at index 0 is refused",
                0, List.of(breathMark()), false),
            new InsertRunCase("a breath mark leading a run in front of a breath mark is refused",
                AT_EXISTING_BREATH_MARK, List.of(breathMark()), false),
            new InsertRunCase("a breath mark leading a run after a note is accepted",
                AFTER_NOTE, List.of(breathMark()), true),
            new InsertRunCase("a breath mark leading a run after a rest is accepted",
                AFTER_REST, List.of(breathMark()), true),
            new InsertRunCase("a run ending in a barline in front of a breath mark is refused",
                AT_EXISTING_BREATH_MARK, List.of(singleBarline()), false),
            new InsertRunCase("a run ending in a note in front of a breath mark is accepted",
                AT_EXISTING_BREATH_MARK, List.of(crotchet()), true),
            new InsertRunCase("a run holding a note is refused inside a grace pair",
                GRACE_PAIR_HOST, List.of(crotchet()), false),
            new InsertRunCase("a run holding a breath mark is refused inside a grace pair",
                GRACE_PAIR_HOST, List.of(breathMark()), false)
        );
    }

    /**
     * One {@link StaffElementRun#canInsertKeyChangeAt} call.
     *
     * @param description the case, as the test's display name
     * @param run         the run asked about, given the test instance that holds the shared fixture lines
     * @param index       the slot the key change would be inserted at
     * @param expected    whether a key change may be inserted there
     */
    private record KeyChangeSlotCase(
        String description, Function<StaffElementRunTest, StaffElementRun> run, int index, boolean expected
    ) {

        /** A case on {@link #pairingLine}. */
        KeyChangeSlotCase(String description, int index, boolean expected) {
            this(description, test -> test.pairingLine, index, expected);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyChangeSlotCases")
    void testAKeyChangeLandsOnlyWhereItReachesANoteAndTouchesNoPairOrBreathMark(KeyChangeSlotCase testCase) {
        assertThat(testCase.run().apply(this).canInsertKeyChangeAt(testCase.index()))
            .isEqualTo(testCase.expected());
    }

    static Stream<KeyChangeSlotCase> keyChangeSlotCases() {
        return Stream.of(
            new KeyChangeSlotCase(
                "index 0 is refused, since a key change is never a line's first element", 0, false),
            new KeyChangeSlotCase(
                "the slot before the barline a key change sits behind is refused",
                PAIRING_BARLINE, false),
            new KeyChangeSlotCase(
                "the slot between a key change and its barline is refused",
                PAIRING_KEY_CHANGE, false),
            new KeyChangeSlotCase(
                "the slot immediately after a key change is refused",
                PAIRING_NOTE_BEFORE_BREATH_MARK, false),
            new KeyChangeSlotCase(
                "the slot in front of a breath mark is refused, since a breath mark stands only "
                    + "directly after a duration element",
                PAIRING_BREATH_MARK, false),
            new KeyChangeSlotCase(
                "a slot clear of every pair and breath mark is accepted", PAIRING_GRACE, true),
            new KeyChangeSlotCase(
                "the slot between a paired grace note and its host is refused", PAIRING_HOST, false),
            new KeyChangeSlotCase(
                "the last note's slot is accepted, since the change governs that note",
                PAIRING_LONE_NOTE, true),
            new KeyChangeSlotCase(
                "the slot past the last note is refused, since the change governs nothing",
                PAIRING_LONE_NOTE + 1, false),
            new KeyChangeSlotCase(
                "the slot before a trailing barline is refused",
                test -> new DetachedRun(List.of(crotchet(), crotchet(), singleBarline())),
                SLOT_AFTER_TWO_NOTES, false),
            new KeyChangeSlotCase(
                "the slot before a trailing rest is refused, since a key affects no rest",
                test -> new DetachedRun(List.of(crotchet(), crotchet(), crotchetRest())),
                SLOT_AFTER_TWO_NOTES, false),
            new KeyChangeSlotCase(
                "a run holding no note offers no slot at all",
                test -> new DetachedRun(List.of(singleBarline(), singleBarline())),
                1, false)
        );
    }

    /**
     * One {@link StaffElementRun#effectiveRange} call on {@link #pairingLine} and the range it
     * must widen to.
     *
     * @param description the case, as the test's display name
     * @param named        the range the caller names
     * @param expected     the range the pairing rule widens it to
     */
    private record EffectiveRangeCase(
        String description, StaffElementRun.ElementRange named, StaffElementRun.ElementRange expected
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("effectiveRangeCases")
    void testEffectiveRangeWidensOverTheElementPairedWithEitherEnd(EffectiveRangeCase testCase) {
        assertThat(pairingLine.effectiveRange(testCase.named()).range()).isEqualTo(testCase.expected());
    }

    static Stream<EffectiveRangeCase> effectiveRangeCases() {
        return Stream.of(
            new EffectiveRangeCase("a host reaches back over its paired grace note",
                StaffElementRun.ElementRange.single(PAIRING_HOST),
                new StaffElementRun.ElementRange(PAIRING_GRACE, PAIRING_HOST)),
            new EffectiveRangeCase("an end reaches forward over a breath mark",
                StaffElementRun.ElementRange.single(PAIRING_NOTE_BEFORE_BREATH_MARK),
                new StaffElementRun.ElementRange(PAIRING_NOTE_BEFORE_BREATH_MARK, PAIRING_BREATH_MARK)),
            new EffectiveRangeCase("a note alone widens nothing",
                StaffElementRun.ElementRange.single(PAIRING_LONE_NOTE),
                StaffElementRun.ElementRange.single(PAIRING_LONE_NOTE))
        );
    }

    /**
     * One range of a run that holds a line start, in the notation of {@link LineStartNotation}.
     *
     * @param description  the case, as the test's display name
     * @param named        the range the caller names
     * @param widened      the range that a deletion of {@code named} takes
     * @param takesLastBar whether that deletion leaves a line start with no bar, although it is not first
     *                     in the run
     */
    private record LineStartRangeCase(
        String description, String run, ElementRange named, ElementRange widened, boolean takesLastBar
    ) {

        StaffElementRun build() {
            return new DetachedRun(LineStartNotation.elements(run));
        }

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineStartRangeCases")
    void testADeletionTakesTheBarlineOfALineStartOnlyWithTheWholeOpeningOfTheLine(LineStartRangeCase testCase) {
        assertThat(testCase.build().effectiveRange(testCase.named()).range()).isEqualTo(testCase.widened());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lineStartRangeCases")
    void testADeletionThatLeavesALineStartWithNoBarIsRecognized(LineStartRangeCase testCase) {
        var run = testCase.build();

        assertThat(run.leavesLineStartWithoutBar(run.effectiveRange(testCase.named())))
            .isEqualTo(testCase.takesLastBar());
    }

    static Stream<LineStartRangeCase> lineStartRangeCases() {
        return Stream.of(barOfLineStartCases(), openingAtRestCases(), rangesUpToTheBar()).flatMap(cases -> cases);
    }

    private static Stream<LineStartRangeCase> barOfLineStartCases() {
        var barsThatStay = barTypesBeforeTheSongsEnd()
            .filter(type -> type != ElementType.SINGLE_BARLINE)
            .map(type -> new LineStartRangeCase("a line start leaves a " + type,
                "N " + LineStartNotation.notation(new DetachedRun(List.of(bar(type)))) + " *N=a",
                ElementRange.single(2), ElementRange.single(2), false));

        return Stream.concat(barsThatStay, Stream.of(
            new LineStartRangeCase("a line start takes its single barline",
                "N | *N=a", ElementRange.single(2), rangeOf(1, 2), false),
            new LineStartRangeCase("a line start leaves its annotated single barline",
                "N |a *N=a", ElementRange.single(2), ElementRange.single(2), false),
            new LineStartRangeCase("the host of a line-starting grace note takes the grace note and the barline",
                "N | *g/=a N", ElementRange.single(3), rangeOf(1, 3), false),
            new LineStartRangeCase("a line start leaves the key change in front of it and the barline of that",
                "N | K:ONE_SHARP *N=a", ElementRange.single(3), ElementRange.single(3), false),
            new LineStartRangeCase("a key change leaves the bar to the line start behind it",
                "N | K:ONE_SHARP *N=a", ElementRange.single(2), ElementRange.single(2), false),
            new LineStartRangeCase("a key change that is named with its bar takes it",
                "N | K:ONE_SHARP *N=a", rangeOf(1, 2), rangeOf(1, 2), true)));
    }

    private static Stream<LineStartRangeCase> openingAtRestCases() {
        return Stream.of(
            new LineStartRangeCase("a starting rest alone leaves the barline to its syllable",
                "N | *R N=a", ElementRange.single(2), ElementRange.single(2), false),
            new LineStartRangeCase("the syllable behind a starting rest alone leaves the rest and the barline",
                "N | *R N=a", ElementRange.single(3), ElementRange.single(3), false),
            new LineStartRangeCase("a starting rest and its syllable take the barline",
                "N | *R N=a", rangeOf(2, 3), rangeOf(1, 3), false),
            new LineStartRangeCase("a starting rest and its syllable leave a repeat",
                "N :| *R N=a", rangeOf(2, 3), rangeOf(2, 3), false),
            new LineStartRangeCase("a barline and the starting rest behind it, without the syllable",
                "N | *R N=a", rangeOf(1, 2), rangeOf(1, 2), true));
    }

    private static Stream<LineStartRangeCase> rangesUpToTheBar() {
        return Stream.of(
            new LineStartRangeCase("a bar alone",
                "N | *N=a", ElementRange.single(1), ElementRange.single(1), true),
            new LineStartRangeCase("a repeat alone",
                "N :| *N=a", ElementRange.single(1), ElementRange.single(1), true),
            new LineStartRangeCase("a bar behind another bar",
                "N | | *N=a", ElementRange.single(2), ElementRange.single(2), false),
            new LineStartRangeCase("every element from the start of the run up to the bar",
                "N N | *N=a", rangeOf(0, 2), rangeOf(0, 2), false),
            new LineStartRangeCase("the elements from a later one up to the bar",
                "N N | *N=a", rangeOf(1, 2), rangeOf(1, 2), true),
            new LineStartRangeCase("an element in front of the bar",
                "N N | *N=a", ElementRange.single(1), ElementRange.single(1), false));
    }

    /**
     * One {@link StaffElementRun#beginIncludingKeyChangeBarline} call on {@link #pairingLine}.
     *
     * @param description the case, as the test's display name
     * @param begin        the first element a copy names
     * @param expected     the first element the copy takes
     */
    private record CopyBeginCase(String description, int begin, int expected) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("copyBeginCases")
    void testACopyReachesBackOverAKeyChangesBarlineAndNotOverAHostsGraceNote(CopyBeginCase testCase) {
        assertThat(pairingLine.beginIncludingKeyChangeBarline(testCase.begin())).isEqualTo(testCase.expected());
    }

    static Stream<CopyBeginCase> copyBeginCases() {
        return Stream.of(
            new CopyBeginCase("a copy beginning at a key change takes its barline",
                PAIRING_KEY_CHANGE, PAIRING_BARLINE),
            new CopyBeginCase("a copy beginning at a host leaves its grace note behind",
                PAIRING_HOST, PAIRING_HOST)
        );
    }

    /**
     * One kind of bar a key change can stand behind.
     *
     * @param type the bar's type, as the test's display name and for the coverage assertion
     * @param bar  builds a bar of that type
     */
    private record BarCase(ElementType type, Supplier<StaffElement> bar) {}

    static Stream<BarCase> barCases() {
        return Stream.<Supplier<StaffElement>>of(
                StaffElementFactory::singleBarline,
                StaffElementFactory::doubleBarline,
                StaffElementFactory::finalDoubleBarline,
                StaffElementFactory::repeatLeft,
                StaffElementFactory::repeatRight,
                StaffElementFactory::repeatLeftRight)
            .map(bar -> new BarCase(bar.get().getType(), bar));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("barCases")
    void testAKeyChangePairsWithEveryKindOfBar(BarCase testCase) {
        var barLine = detachedLine();
        barLine.addElement(crotchet());
        barLine.addElement(testCase.bar().get());
        barLine.addElement(keyChange(Key.TWO_SHARPS));
        barLine.addElement(crotchet());

        var pair = new StaffElementRun.ElementRange(PAIRING_BARLINE, PAIRING_KEY_CHANGE);

        assertThat(barLine.effectiveRange(StaffElementRun.ElementRange.single(PAIRING_KEY_CHANGE)).range())
            .isEqualTo(pair);
        assertThat(barLine.effectiveRange(StaffElementRun.ElementRange.single(PAIRING_BARLINE)).range())
            .isEqualTo(pair);
    }

    /**
     * One {@link StaffElementRun#canReplaceElementAt} call on {@link #pairingLine}.
     *
     * @param description the case, as the test's display name
     * @param index       the element note entry would write over
     * @param expected    whether it may
     */
    private record ReplaceCase(
        String description, LineSource lineSource, int index, ElementType incoming, boolean expected
    ) {

        /** A case on {@link #pairingLine}, replaced by an element that is not a barline. */
        ReplaceCase(String description, int index, boolean expected) {
            this(description, PAIRING_LINE, index, ElementType.CROTCHET, expected);
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("replaceCases")
    void testAnElementMayBeReplacedUnlessItIsHalfOfAPairOrABarLineWouldStartTheSong(ReplaceCase testCase) {
        assertThat(testCase.lineSource().lineOf(this).canReplaceElementAt(testCase.index(), testCase.incoming()))
            .isEqualTo(testCase.expected());
    }

    static Stream<ReplaceCase> replaceCases() {
        return Stream.of(
            new ReplaceCase("an incoming barline is accepted at index 1 of the first line",
                lineOfSong(FIRST_LINE, TWO_NOTES), 1, ElementType.SINGLE_BARLINE, true),
            new ReplaceCase("an incoming barline is accepted at index 0 of a line that follows a line with elements",
                lineOfSong(SECOND_LINE, TWO_NOTES, TWO_NOTES), 0, ElementType.SINGLE_BARLINE, true),
            new ReplaceCase("an incoming note is accepted at index 0 of the first line",
                lineOfSong(FIRST_LINE, TWO_NOTES), 0, ElementType.CROTCHET, true),
            new ReplaceCase("an incoming note is accepted on the host of a paired grace note "
                + "at the song start",
                SONG_STARTING_WITH_GRACE_PAIR, SONG_START_HOST, ElementType.CROTCHET, true),
            new ReplaceCase("a note paired with nothing may be replaced", PAIRING_LONE_NOTE, true),
            new ReplaceCase("a grace note may not", PAIRING_GRACE, false),
            new ReplaceCase("a key change may not", PAIRING_KEY_CHANGE, false),
            new ReplaceCase("the barline a key change sits behind may not", PAIRING_BARLINE, false),
            new ReplaceCase("a barline no key change sits behind may", PAIRING_LONE_BARLINE, true),
            new ReplaceCase("the bar of a line start may not be replaced by a note",
                BAR_OF_LINE_START, 1, ElementType.CROTCHET, false),
            new ReplaceCase("the bar of a line start may be replaced by another bar",
                BAR_OF_LINE_START, 1, ElementType.DOUBLE_BARLINE, true),
            new ReplaceCase("an index past the run protects nothing", PAST_THE_PAIRING_LINE, true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("barCases")
    void testNoKindOfBarMayBeInsertedAtTheSongStart(BarCase testCase) {
        assertThat(SONG_START_LINES)
            .allSatisfy(lineSource -> assertThat(
                lineSource.lineOf(this).canInsertRunAt(0, List.of(testCase.bar().get(), crotchet())))
                .isFalse());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("barCases")
    void testNoKindOfBarMayReplaceAnElementAtTheSongStart(BarCase testCase) {
        assertThat(SONG_START_LINES_WITH_AN_ELEMENT_FIRST)
            .allSatisfy(lineSource -> assertThat(lineSource.lineOf(this).canReplaceElementAt(0, testCase.type()))
                .isFalse());
        assertThat(SONG_STARTING_WITH_GRACE_PAIR.lineOf(this).canReplaceElementAt(SONG_START_HOST, testCase.type()))
            .isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("barCases")
    void testAKeyChangeWrittenBehindAnyKindOfBarOwesNoBarline(BarCase testCase) {
        var barLine = detachedLine();
        barLine.addElement(crotchet());
        barLine.addElement(testCase.bar().get());

        assertThat(barLine.needsBarlineBeforeKeyChangeAt(barLine.elementCount())).isFalse();
    }

    @Test
    void testAKeyChangeWrittenAfterANoteOwesABarline() {
        var noteLine = detachedLine();
        noteLine.addElement(crotchet());

        assertThat(noteLine.needsBarlineBeforeKeyChangeAt(noteLine.elementCount())).isTrue();
    }

    @Test
    void testBarCasesCoverEveryBarType() {
        assertThat(barCases().map(BarCase::type))
            .containsExactlyInAnyOrderElementsOf(barTypes().toList());
    }

    /**
     * The key {@link #keyRun()} is supposed to start in, and the two its key changes establish. No
     * two are equal, so a case cannot pass on the wrong one.
     */
    private static final Key KEY_RUN_START_KEY = Key.ONE_SHARP;
    private static final Key KEY_RUN_FIRST_CHANGE_KEY = Key.TWO_SHARPS;
    private static final Key KEY_RUN_SECOND_CHANGE_KEY = Key.THREE_FLATS;

    /** {@link #keyRun()}, by position. */
    private static final int KEY_RUN_FIRST_BARLINE = 1;
    private static final int KEY_RUN_FIRST_KEY_CHANGE = 2;
    private static final int KEY_RUN_SECOND_KEY_CHANGE = 5;

    /**
     * {@code note, barline, key change, note, barline, key change, note}, the key changes
     * establishing {@link #KEY_RUN_FIRST_CHANGE_KEY} and then {@link #KEY_RUN_SECOND_CHANGE_KEY}.
     */
    private static StaffElementRun keyRun() {
        return new DetachedRun(List.of(
            crotchet(), singleBarline(), keyChange(KEY_RUN_FIRST_CHANGE_KEY),
            crotchet(), singleBarline(), keyChange(KEY_RUN_SECOND_CHANGE_KEY),
            crotchet()));
    }

    /**
     * One insertion index on {@link #keyRun()} and the key an element inserted there is in.
     *
     * @param description the case, as the test's display name
     * @param index       the insertion index asked about
     * @param expected    the key in effect just before it
     */
    private record KeyBeforeCase(String description, int index, Key expected) {}

    static Stream<KeyBeforeCase> keyBeforeCases() {
        return Stream.of(
            new KeyBeforeCase("index 0 is the start key", 0, KEY_RUN_START_KEY),
            new KeyBeforeCase("an index with no key change below it is the start key",
                KEY_RUN_FIRST_BARLINE, KEY_RUN_START_KEY),
            new KeyBeforeCase("a key change is not counted at its own index",
                KEY_RUN_FIRST_KEY_CHANGE, KEY_RUN_START_KEY),
            new KeyBeforeCase("a key change is counted at the index just after it",
                KEY_RUN_FIRST_KEY_CHANGE + 1, KEY_RUN_FIRST_CHANGE_KEY),
            new KeyBeforeCase("a key change stays in effect until the next one",
                KEY_RUN_SECOND_KEY_CHANGE, KEY_RUN_FIRST_CHANGE_KEY),
            new KeyBeforeCase("the insertion index past the last element is in the last key change's key",
                keyRun().elementCount(), KEY_RUN_SECOND_CHANGE_KEY));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("keyBeforeCases")
    void testKeyBeforeIsTheLastKeyChangeBelowTheIndexElseTheStartKey(KeyBeforeCase testCase) {
        assertThat(keyRun().keyBefore(testCase.index(), KEY_RUN_START_KEY)).isEqualTo(testCase.expected());
    }

    /** The keys the key changes in the {@link #leadingBarsCases()} runs establish; they differ. */
    private static final Key LEADING_FIRST_CHANGE_KEY = Key.TWO_SHARPS;
    private static final Key LEADING_LAST_CHANGE_KEY = Key.THREE_FLATS;

    /** The index of the second barline in a run of two leading barlines, each with a key change behind it. */
    private static final int SECOND_LEADING_BAR_WITH_KEY_CHANGE = 2;

    /** The compact notation of a line of two barlines and the terminal. */
    private static final String TWO_BARS_AND_TERMINAL = "| | F";

    private static StaffElementRun.ElementRange rangeOf(int begin, int end) {
        return new StaffElementRun.ElementRange(begin, end);
    }

    /**
     * One run that starts with barlines, and what {@link StaffElementRun#leadingBars} must find.
     *
     * @param description      the case, as the test's display name
     * @param run              the run, built fresh for each use
     * @param expectedRanges   the ranges it must answer, in order
     * @param expectedMovedKey the key it must move, or {@code null} when it moves none
     */
    private record LeadingBarsCase(
        String description, Supplier<StaffElementRun> run,
        List<StaffElementRun.ElementRange> expectedRanges, @Nullable Key expectedMovedKey
    ) {}

    static Stream<LeadingBarsCase> leadingBarsCases() {
        return Stream.of(
            new LeadingBarsCase("one barline is the one range and moves no key",
                () -> new DetachedRun(List.of(singleBarline(), crotchet())),
                List.of(StaffElementRun.ElementRange.single(0)), null),
            new LeadingBarsCase("two barlines, each with a key change, are two ranges and move the last key",
                () -> new DetachedRun(List.of(
                    singleBarline(), keyChange(LEADING_FIRST_CHANGE_KEY),
                    singleBarline(), keyChange(LEADING_LAST_CHANGE_KEY),
                    crotchet())),
                List.of(
                    rangeOf(0, 1),
                    rangeOf(SECOND_LEADING_BAR_WITH_KEY_CHANGE, SECOND_LEADING_BAR_WITH_KEY_CHANGE + 1)),
                LEADING_LAST_CHANGE_KEY),
            new LeadingBarsCase("barlines followed by the terminal leave the terminal out",
                () -> compactSong(Key.NO_ACCIDENTALS, TWO_BARS_AND_TERMINAL).getLine(0),
                List.of(StaffElementRun.ElementRange.single(0), StaffElementRun.ElementRange.single(1)), null)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("leadingBarsCases")
    void testLeadingBarsAreTheBarlinesFirstInTheRunAndTheKeyTheyMove(LeadingBarsCase testCase) {
        var leadingBars = testCase.run().get().leadingBars();

        assertThat(leadingBars).isNotNull();
        assertThat(leadingBars.ranges().stream().map(StaffElementRun.EffectiveRange::range))
            .containsExactlyElementsOf(testCase.expectedRanges());
        assertThat(leadingBars.movedKey()).isEqualTo(testCase.expectedMovedKey());
    }

    static Stream<Arguments> runsWithoutLeadingBars() {
        return Stream.of(
            Arguments.of("a run that starts with a note",
                (Supplier<StaffElementRun>) () -> new DetachedRun(List.of(crotchet(), singleBarline()))),
            Arguments.of("a song with no elements",
                (Supplier<StaffElementRun>) () -> compactSong(Key.NO_ACCIDENTALS, NO_NOTES).getLine(0))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("runsWithoutLeadingBars")
    void testARunThatDoesNotStartWithABarlineHasNoLeadingBars(String description, Supplier<StaffElementRun> run) {
        assertThat(run.get().leadingBars()).isNull();
    }

    private static NoteElement noteWith(Slide slide) {
        var note = crotchet();

        note.setSlide(slide);

        return note;
    }

    /** What stands directly after a note with a glissando, and what the glissando queries make of it. */
    private record FollowerCase(
        String description,
        Supplier<List<StaffElement>> following,
        boolean isPitchedNote,
        boolean isSamePitch
    ) {

        /** A run of a note with a glissando at index 0 and {@link #following} directly after it. */
        FollowerRun build() {
            var source = StaffElementFactory.note(GLISSANDO_SOURCE_POSITION, Accidental.NATURAL);
            source.setSlide(Slide.GLISSANDO);
            var after = following.get();
            var run = new DetachedRun(Stream.concat(Stream.of(source), after.stream()).toList());

            return new FollowerRun(run, isPitchedNote ? after.getFirst() : null);
        }

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * The run of a {@link FollowerCase}.
     *
     * @param run      the run
     * @param follower the pitched note directly after the note with the glissando, or {@code null} when none is
     */
    private record FollowerRun(StaffElementRun run, @Nullable StaffElement follower) {}

    static Stream<FollowerCase> followerCases() {
        var ofEachType = Stream.of(ElementType.values()).map(type -> new FollowerCase(
            type.name(), () -> List.of(soundingElementOf(type)), type.isPitchedNote(), false));

        return Stream.concat(ofEachType, Stream.of(
            new FollowerCase("nothing", List::of, false, false),
            new FollowerCase("a note at the same pitch",
                () -> List.of(StaffElementFactory.note(GLISSANDO_SOURCE_POSITION, Accidental.NATURAL)), true, true),
            new FollowerCase("a note written differently at the same pitch",
                () -> List.of(StaffElementFactory.note(BELOW_GLISSANDO_SOURCE_POSITION, Accidental.SHARP)), true, true),
            new FollowerCase("a note at another pitch on the same position",
                () -> List.of(StaffElementFactory.note(GLISSANDO_SOURCE_POSITION, Accidental.SHARP)), true, false)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("followerCases")
    void testThePitchedNoteAfterIsTheOneDirectlyAfterAlsoAtTheSamePitch(FollowerCase testCase) {
        var built = testCase.build();

        assertThat(built.run().pitchedNoteAfter(0)).isSameAs(built.follower());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("followerCases")
    void testAGlissandoLeadsOnlyToAPitchedNoteOfAnotherPitchDirectlyAfterIt(FollowerCase testCase) {
        var built = testCase.build();

        assertThat(built.run().glissandoTargetAt(0)).isSameAs(testCase.isSamePitch() ? null : built.follower());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("followerCases")
    void testAGlissandoLacksASecondNoteOnlyWhenNoPitchedNoteIsDirectlyAfterIt(FollowerCase testCase) {
        assertThat(testCase.build().run().hasGlissandoWithoutSecondNote(0)).isEqualTo(!testCase.isPitchedNote());
    }

    @Test
    void testAFallANoteWithNoSlideAndTheIndexBeforeTheRunHaveNoGlissandoWithoutASecondNote() {
        var run = new DetachedRun(List.of(noteWith(Slide.FALL), crotchet(), singleBarline()));

        assertThat(run.hasGlissandoWithoutSecondNote(0)).as("a fall").isFalse();
        assertThat(run.hasGlissandoWithoutSecondNote(1)).as("a note with no slide").isFalse();
        assertThat(run.hasGlissandoWithoutSecondNote(2)).as("a barline").isFalse();
        assertThat(run.hasGlissandoWithoutSecondNote(-1)).as("before the run").isFalse();
    }

    /** Two bars, which are the whole run, so each also stands at an end of it. */
    private record BarPair(ElementType first, ElementType second) {

        boolean joins() {
            return first == ElementType.REPEAT_RIGHT && second == ElementType.REPEAT_LEFT;
        }

        @Override
        public String toString() {
            return first + " then " + second;
        }
    }

    static Stream<BarPair> barPairs() {
        return barTypes().flatMap(first -> barTypes().map(second -> new BarPair(first, second)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("barPairs")
    void testAClosingRepeatAndTheOpeningRepeatBehindItJoinEachOtherAndNoOtherTwoBarsJoin(BarPair pair) {
        var run = new DetachedRun(List.of(bar(pair.first()), bar(pair.second())));

        assertThat(run.joinedRepeatIndex(0)).as("the join of the first bar").isEqualTo(pair.joins() ? 1 : null);
        assertThat(run.joinedRepeatIndex(1)).as("the join of the second bar").isEqualTo(pair.joins() ? 0 : null);
    }

    /**
     * Which key changes restate the key already in effect where they stand, and what goes with one
     * when it is removed.
     *
     * <p>One question: {@link StaffElementRun#redundantKeyChangeRanges(int, Key)} names each such key
     * change by the range that goes with it, which holds the bar in front of it only when that is a
     * single barline without an annotation.
     *
     * <p>It is asked here of a {@link DetachedRun} as well as of a {@link Line}, because a
     * clipboard fragment has to answer it too and the rule is one rule.
     *
     * <p>What rides on the answer is that a stranded key change draws nothing: it cancels no
     * accidentals and reserves no width, so it is invisible on screen while still refusing the two
     * insertion slots flanking it and still reaching MusicXML on the next save. Nothing on screen
     * reports the miss, which is why the query rather than the rendering is what is asserted here.
     */
    @Nested
    class RestatedKeyChanges {

        /** The key every fixture here starts in, and the one a restatement restates. */
        private static final Key RUNNING_KEY = Key.NO_ACCIDENTALS;

        /** A key {@link #RUNNING_KEY} is not, so a key change establishing it is never stranded. */
        private static final Key OTHER_KEY = Key.TWO_SHARPS;

        /** A third key, so a case needing two changes has two that differ from each other. */
        private static final Key THIRD_KEY = Key.THREE_FLATS;

        /** The index of the sole mid-line key change in the two-element-preamble fixtures. */
        private static final int FIRST_KEY_CHANGE_INDEX = 2;

        /** The index of a second mid-line key change, three elements past the first. */
        private static final int SECOND_KEY_CHANGE_INDEX = 5;

        /**
         * One list of elements to scan, and what
         * {@link StaffElementRun#redundantKeyChangeRanges(int, Key)} must answer.
         *
         * @param description the case, which doubles as the parameterized display name
         * @param elements    the elements to scan
         * @param fromIndex   the lowest index to count a key change at
         * @param keyInEffect the key in effect at {@code fromIndex}
         * @param expected    the ranges the scan must report, ascending
         */
        private record StrandedCase(
            String description,
            List<StaffElement> elements,
            int fromIndex,
            Key keyInEffect,
            List<StaffElementRun.ElementRange> expected
        ) {

            @Override
            public String toString() {
                return description;
            }
        }

        /**
         * One list of elements, and the key {@link StaffElementRun#keyAtEndUnder(int, Key)} must say
         * it leaves off in.
         *
         * @param description the case, which doubles as the parameterized display name
         * @param elements    the elements to scan
         * @param fromIndex   the lowest index to count a key change at
         * @param runningKey  the key to suppose the run is in from {@code fromIndex} onward
         * @param expected    the key the run leaves off in
         */
        private record EndKeyCase(
            String description,
            List<StaffElement> elements,
            int fromIndex,
            Key runningKey,
            Key expected
        ) {

            @Override
            public String toString() {
                return description;
            }
        }

        /** A run of {@code note, barline, key change}, which is the shortest legal placement. */
        private static List<StaffElement> keyChangeRun(Key key) {
            return List.of(crotchet(), singleBarline(), keyChange(key));
        }

        /** Two such runs back to back, so the second key change is measured against the first. */
        private static List<StaffElement> twoKeyChangeRuns(Key first, Key second) {
            return List.of(
                crotchet(), singleBarline(), keyChange(first),
                crotchet(), singleBarline(), keyChange(second));
        }

        /** The range of the key change at {@code index} and the barline in front of it. */
        private static StaffElementRun.ElementRange pairAt(int index) {
            return new StaffElementRun.ElementRange(index - 1, index);
        }

        static Stream<StrandedCase> strandedCases() {
            return Stream.concat(keyChangePositionCases(), barInFrontCases());
        }

        /** A restating key change behind each type of bar, with and without an annotation. */
        private static Stream<StrandedCase> barInFrontCases() {
            var keyChangeOnly = StaffElementRun.ElementRange.single(FIRST_KEY_CHANGE_INDEX);

            return barTypes().flatMap(type -> Stream.of(
                barInFrontCase("a bare " + type, bar(type),
                    type == ElementType.SINGLE_BARLINE ? pairAt(FIRST_KEY_CHANGE_INDEX) : keyChangeOnly),
                barInFrontCase("an annotated " + type, annotatedBar(type), keyChangeOnly)));
        }

        private static StrandedCase barInFrontCase(
            String description, BarElement bar, StaffElementRun.ElementRange expected) {

            return new StrandedCase(
                "a restating key change behind " + description,
                List.of(crotchet(), bar, keyChange(RUNNING_KEY)), 1, RUNNING_KEY, List.of(expected));
        }

        private static Stream<StrandedCase> keyChangePositionCases() {
            return Stream.of(
                new StrandedCase(
                    "each of two restating key changes answers its own range",
                    List.of(
                        crotchet(), repeatRight(), keyChange(RUNNING_KEY),
                        crotchet(), singleBarline(), keyChange(RUNNING_KEY)),
                    1, RUNNING_KEY,
                    List.of(
                        StaffElementRun.ElementRange.single(FIRST_KEY_CHANGE_INDEX),
                        pairAt(SECOND_KEY_CHANGE_INDEX))),
                new StrandedCase(
                    "a restating key change leaves its barline to the line start behind it",
                    LineStartNotation.elements("N | K:" + RUNNING_KEY.name() + " *N=a"), 1, RUNNING_KEY,
                    List.of(StaffElementRun.ElementRange.single(FIRST_KEY_CHANGE_INDEX))),
                new StrandedCase(
                    "a key change that changes the key is not stranded",
                    keyChangeRun(OTHER_KEY), 1, RUNNING_KEY, List.of()),
                new StrandedCase(
                    "a key change restating the key in effect is stranded",
                    keyChangeRun(RUNNING_KEY), 1, RUNNING_KEY, List.of(pairAt(FIRST_KEY_CHANGE_INDEX))),
                new StrandedCase(
                    "a key change restating what an earlier key change established is stranded",
                    twoKeyChangeRuns(OTHER_KEY, OTHER_KEY), 1, RUNNING_KEY,
                    List.of(pairAt(SECOND_KEY_CHANGE_INDEX))),
                new StrandedCase(
                    "consecutive restatements are all reported, since the tracked key never advances "
                        + "past a stranded one",
                    twoKeyChangeRuns(RUNNING_KEY, RUNNING_KEY), 1, RUNNING_KEY,
                    List.of(pairAt(FIRST_KEY_CHANGE_INDEX), pairAt(SECOND_KEY_CHANGE_INDEX))),
                new StrandedCase(
                    "a key change below fromIndex is neither reported nor allowed to move the "
                        + "tracked key",
                    twoKeyChangeRuns(OTHER_KEY, RUNNING_KEY), SECOND_KEY_CHANGE_INDEX - 1, RUNNING_KEY,
                    List.of(pairAt(SECOND_KEY_CHANGE_INDEX))),
                new StrandedCase(
                    "the range of a key change at or after fromIndex may reach one element below it",
                    twoKeyChangeRuns(OTHER_KEY, THIRD_KEY), SECOND_KEY_CHANGE_INDEX, THIRD_KEY,
                    List.of(pairAt(SECOND_KEY_CHANGE_INDEX))),
                new StrandedCase(
                    "the first key change is measured against keyInEffect, not against the key the "
                        + "list opens in",
                    keyChangeRun(OTHER_KEY), 1, OTHER_KEY, List.of(pairAt(FIRST_KEY_CHANGE_INDEX))));
        }

        /**
         * Every supposed key differs from every key the case's run holds, so a key change the scan
         * misses shows as the supposed key coming back.
         */
        static Stream<EndKeyCase> endKeyCases() {
            return Stream.of(
                new EndKeyCase(
                    "the last of several key changes decides the key the run leaves off in",
                    twoKeyChangeRuns(OTHER_KEY, THIRD_KEY), 0, RUNNING_KEY, THIRD_KEY),
                new EndKeyCase(
                    "a key change at fromIndex counts",
                    keyChangeRun(OTHER_KEY), FIRST_KEY_CHANGE_INDEX, THIRD_KEY, OTHER_KEY),
                new EndKeyCase(
                    "a key change below fromIndex is ignored",
                    keyChangeRun(OTHER_KEY), FIRST_KEY_CHANGE_INDEX + 1, THIRD_KEY, THIRD_KEY),
                new EndKeyCase(
                    "a run holding no key change leaves off in the key it was supposed to be in",
                    List.of(crotchet(), singleBarline(), crotchet()), 0, OTHER_KEY, OTHER_KEY));
        }

        /** A line in {@link #RUNNING_KEY} holding {@code elements} from index 0. */
        private static Line lineHolding(List<StaffElement> elements) {
            var line = detachedLine();

            line.setKey(RUNNING_KEY);

            for (var element : elements) {
                line.addElement(element);
            }

            return line;
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("strandedCases")
        void testEveryKeyChangeRestatingTheKeyTrackedWhereItStandsIsReported(StrandedCase testCase) {
            assertThat(new DetachedRun(testCase.elements())
                .redundantKeyChangeRanges(testCase.fromIndex(), testCase.keyInEffect()))
                .extracting(StaffElementRun.EffectiveRange::range)
                .containsExactlyElementsOf(testCase.expected());
        }

        @ParameterizedTest(name = "{0}")
        @MethodSource("endKeyCases")
        void testARunLeavesOffInItsLastKeyChangeAtOrAfterTheIndexElseTheKeySupposedFromThere(
            EndKeyCase testCase) {

            assertThat(new DetachedRun(testCase.elements())
                .keyAtEndUnder(testCase.fromIndex(), testCase.runningKey()))
                .isEqualTo(testCase.expected());
        }

        @Test
        void testRangesAreMeasuredAgainstTheKeyPassedInRatherThanTheLinesOwn() {
            var keyedLine = lineHolding(keyChangeRun(OTHER_KEY));

            assertThat(keyedLine.redundantKeyChangeRanges(keyedLine.getRunningKey()))
                .as("the key change changes the key the line actually runs in, so nothing is stranded")
                .isEmpty();

            assertThat(keyedLine.redundantKeyChangeRanges(OTHER_KEY))
                .as("under the key the caller's edit will leave the line in, the key change restates it")
                .extracting(StaffElementRun.EffectiveRange::range)
                .containsExactly(
                    new StaffElementRun.ElementRange(FIRST_KEY_CHANGE_INDEX - 1, FIRST_KEY_CHANGE_INDEX));
        }
    }
}
