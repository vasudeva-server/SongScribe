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

package songscribe.layout;

import java.util.ArrayList;
import java.util.List;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.LinePlace;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.LyricMetrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.text;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.LineLayouts.measuredAsItStands;

/**
 * Where a melisma and a hyphen start and end, on a line and across its two ends, which columns get a
 * missing-lyric placeholder and where it sits, and where the syllable that a paired grace note shares
 * with its host goes.
 */
class LyricLayoutBuilderTest extends UnitTest {

    /** One column standing between two syllables, with the name its row reports. */
    private record InterveningColumn(String description, Supplier<ElementColumn> column) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** Every fixture column stands two staff spaces from the one before it. */
    private static final double COLUMN_PITCH_SS = 2.0;

    private static final double NOTEHEAD_WIDTH_SS = ElementType.CROTCHET.getElementWidthSs();

    private static final double GRACE_NOTEHEAD_WIDTH_SS = ElementType.GRACE_QUAVER.getElementWidthSs();

    /** From the left edge of a paired grace note's notehead to the right edge of its host's. */
    private static final double PAIR_WIDTH_SS = COLUMN_PITCH_SS + NOTEHEAD_WIDTH_SS;

    /** The gap a melisma keeps from the syllable that follows it. */
    private static final double SPACE_WIDTH_SS = 0.25;

    private static final double SYLLABLE_WIDTH_SS = 0.8;

    private static final double HYPHEN_WIDTH_SS = 0.5;

    private static final LyricWidths LYRIC_WIDTHS = new LyricWidths(SPACE_WIDTH_SS, HYPHEN_WIDTH_SS);

    private static final double HYPHEN_CELL_WIDTH_SS = LYRIC_WIDTHS.hyphenCellWidthSs();

    private static final double WORD_GAP_SS = LYRIC_WIDTHS.wordGapSs();

    /** A fixture line has no staff header, so a mark entering it begins at its left edge. */
    private static final double ENTRY_XSS = 0.0;

    /** Where a mark entering a line with a staff header begins: past the line's left edge. */
    private static final double HEADER_ENTRY_XSS = 1.0;

    /** Far past the right edge of every fixture line's last column. */
    private static final double FAR_EXIT_LIMIT_XSS = 20.0;

    /** Narrower than a grace notehead. */
    private static final double NARROW_PLACEHOLDER_WIDTH_SS = 0.5;

    /** Wider than a notehead, narrower than the width that a grace and its host span. */
    private static final double MID_PLACEHOLDER_WIDTH_SS = 2.0;

    /** Wider than the width that a grace and its host span. */
    private static final double WIDE_PLACEHOLDER_WIDTH_SS = 5.0;

    /** Wider than the width that a grace note and the note after it span. */
    private static final double WIDE_SYLLABLE_WIDTH_SS = 5.0;

    /** Wider than a notehead, and short enough that a pair also holds the melisma's minimum length. */
    private static final double SYLLABLE_THAT_FITS_WITH_MELISMA_WIDTH_SS = 1.2;

    /** Narrower than a pair, but too wide for the pair to hold the melisma's minimum length too. */
    private static final double SYLLABLE_THAT_FITS_ALONE_WIDTH_SS = 2.0;

    /** Narrower than every syllable, so that centering it differs from centering the syllable. */
    private static final double FIRST_GRAPHEME_WIDTH_SS = 0.4;

    /**
     * Wide enough that a melisma starting at its end has a minimum length reaching past the column
     * at {@link #NEAR_END_COLUMN_INDEX}.
     */
    private static final double LONG_REACHING_SYLLABLE_WIDTH_SS = 3.0;

    private static final int NEAR_END_COLUMN_INDEX = 1;

    private static final int FAR_END_COLUMN_INDEX = 2;

    /** Far enough right that a syllable there leaves the end of every melisma where it is. */
    private static final int FAR_SYLLABLE_COLUMN_INDEX = 5;

    private static final int STAFF_POSITION = 3;

    private static final String FIRST_SYLLABLE = "hal";

    private static final String LAST_SYLLABLE = "le";

    /**
     * A column between the syllable that opens a melisma and the syllable after it.
     *
     * @param description       the case, which doubles as the parameterized display name
     * @param middle            the column between the two
     * @param nextSyllableWidthSs the width of the syllable after it, which sets how far left it reaches
     */
    private record MelismaBeforeSyllableCase(
        String description, Supplier<ElementColumn> middle, double nextSyllableWidthSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MelismaBeforeSyllableCase> melismaBeforeSyllableCases() {
        var throughCases = interveningColumns().map(column -> new MelismaBeforeSyllableCase(
            "runs through " + column.description(), column.column(), SYLLABLE_WIDTH_SS));

        return Stream.concat(throughCases, Stream.of(
            new MelismaBeforeSyllableCase(
                "runs through a melisma carrier",
                () -> carrierColumn(1, Lyric.Carrier.Kind.MELISMA),
                SYLLABLE_WIDTH_SS),
            new MelismaBeforeSyllableCase(
                "ended by a note that stands past the next syllable's left edge",
                () -> carrierColumn(1, Lyric.Carrier.Kind.MELISMA_END),
                WIDE_SYLLABLE_WIDTH_SS)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("melismaBeforeSyllableCases")
    void testAMelismaStopsOneWordSpaceShortOfTheNextSyllable(MelismaBeforeSyllableCase testCase) {
        var start = syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.MELISMA);
        var next = column(2, StaffElementFactory.crotchet(), new ElementColumn.MeasuredSyllable(
            new Lyric.Syllable(text(LAST_SYLLABLE), SyllableEnd.WORD_END),
            testCase.nextSyllableWidthSs(),
            testCase.nextSyllableWidthSs()));

        var result = build(List.of(start, testCase.middle().get(), next));
        var extender = onlyConnector(result, LyricConnectorLayout.Kind.EXTENDER);

        assertThat(extender.extent().rightXSs())
            .isCloseTo(syllableBoxLeftXSs(next) - SPACE_WIDTH_SS, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("columnsInsideAWord")
    void testAHyphenRunsThroughAColumnThatBearsNoSyllableToTheNextSyllable(InterveningColumn testCase) {
        var start = syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.CONTINUES);
        var next = syllableColumn(2, LAST_SYLLABLE, SyllableEnd.WORD_END);

        var result = build(List.of(start, testCase.column().get(), next));
        var hyphen = onlyConnector(result, LyricConnectorLayout.Kind.HYPHEN);

        assertThat(hyphen.extent().xSs()).isCloseTo(syllableBoxRightXSs(start), within(TOLERANCE_SS));
        assertThat(hyphen.extent().rightXSs()).isCloseTo(syllableBoxLeftXSs(next), within(TOLERANCE_SS));
        assertThat(hyphen.anchor()).as("the first syllable").isEqualTo(new LyricConnectorLayout.OnThisLine(0));
    }

    /**
     * The first note of a line that a word enters. It holds the word's carrier.
     *
     * @param description   the case, which doubles as the parameterized display name
     * @param hasAccidental whether an accidental stands left of the notehead
     */
    private record CarryingNoteCase(String description, Supplier<NoteElement> note, boolean hasAccidental) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<CarryingNoteCase> carryingNoteCases() {
        return Stream.of(
            new CarryingNoteCase("a note with no accidental", StaffElementFactory::crotchet, false),
            new CarryingNoteCase("a note with an accidental",
                () -> StaffElementFactory.note(STAFF_POSITION, Accidental.DOUBLE_FLAT), true));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("carryingNoteCases")
    void testAnEnteringHyphenStartsAtTheFirstNoteThatCanBearASyllable(CarryingNoteCase testCase) {
        var carried = column(1, testCase.note().get(), new Lyric.Carrier(Lyric.Carrier.Kind.HYPHEN));
        var next = syllableColumn(2, LAST_SYLLABLE, SyllableEnd.WORD_END);

        assertThat(carried.getLeftEdgeXSs() < carried.getNoteheadLeftEdgeXSs())
            .as("the fixture reaches the case only if the accidental stands left of the notehead")
            .isEqualTo(testCase.hasAccidental());

        var result = build(
            List.of(bareColumn(0, StaffElementFactory.singleBarline()), carried, next),
            lineEdges(LyricLayoutBuilder.EnteringMark.HYPHEN, ENTRY_XSS));
        var hyphen = onlyConnector(result, LyricConnectorLayout.Kind.HYPHEN);

        assertThat(hyphen.extent().xSs()).isCloseTo(carried.getNoteheadLeftEdgeXSs(), within(TOLERANCE_SS));
        assertThat(hyphen.extent().rightXSs()).isCloseTo(syllableBoxLeftXSs(next), within(TOLERANCE_SS));
        assertThat(hyphen.anchor())
            .as("the hyphen follows the syllable on the line before")
            .isEqualTo(new LyricConnectorLayout.OnEarlierLine());
    }

    /**
     * @param description the case, which doubles as the parameterized display name
     * @param roomSs      from where a mark enters the line to the first syllable's left edge
     */
    private record RoomBeforeFirstSyllableCase(String description, double roomSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<RoomBeforeFirstSyllableCase> roomBeforeFirstSyllableCases() {
        return Stream.of(
            new RoomBeforeFirstSyllableCase("ample room", 2 * HYPHEN_CELL_WIDTH_SS),
            new RoomBeforeFirstSyllableCase("less room than one hyphen cell", HYPHEN_CELL_WIDTH_SS / 2),
            new RoomBeforeFirstSyllableCase("a mark enters right of the syllable's left edge",
                -HYPHEN_CELL_WIDTH_SS / 2));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("roomBeforeFirstSyllableCases")
    void testAnEnteringWordDrawsOneHyphenCellInFrontOfASyllableOnTheFirstNote(
        RoomBeforeFirstSyllableCase testCase) {

        var syllable = syllableColumn(1, LAST_SYLLABLE, SyllableEnd.WORD_END);
        var syllableXSs = syllableBoxLeftXSs(syllable);

        var result = build(
            List.of(syllable),
            lineEdges(LyricLayoutBuilder.EnteringMark.HYPHEN, syllableXSs - testCase.roomSs()));
        var hyphen = onlyConnector(result, LyricConnectorLayout.Kind.HYPHEN);

        assertThat(hyphen.extent().rightXSs()).isCloseTo(syllableXSs, within(TOLERANCE_SS));
        assertThat(hyphen.extent().widthSs())
            .as("the width of the hyphen")
            .isCloseTo(HYPHEN_CELL_WIDTH_SS, within(TOLERANCE_SS));
        assertThat(hyphen.anchor())
            .as("the hyphen follows the syllable on the line before")
            .isEqualTo(new LyricConnectorLayout.OnEarlierLine());
    }

    /** The one column of a line that has no note that can bear a syllable. */
    static Stream<InterveningColumn> onlyColumnsOfACrossedLine() {
        return Stream.of(
            new InterveningColumn("a barline", () -> bareColumn(0, StaffElementFactory.singleBarline())),
            new InterveningColumn("a rest that holds the word's carrier", () -> restInsideAWord(0)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("onlyColumnsOfACrossedLine")
    void testAWordThatOnlyCrossesTheLineDrawsItsHyphenFromTheEntryToTheExit(InterveningColumn testCase) {
        var result = build(
            List.of(testCase.column().get()),
            lineEdges(LyricLayoutBuilder.EnteringMark.HYPHEN, HEADER_ENTRY_XSS));

        assertThat(result.connectors()).containsExactly(LyricConnectorLayout.between(
            HEADER_ENTRY_XSS,
            FAR_EXIT_LIMIT_XSS,
            LyricConnectorLayout.Kind.HYPHEN,
            new LyricConnectorLayout.OnEarlierLine()));
    }

    /**
     * A note that can bear a syllable and holds no lyric.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param columnAt    makes the column of that note at an index
     */
    private record EmptyNoteCase(String description, IntFunction<ElementColumn> columnAt) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<EmptyNoteCase> emptyNoteCases() {
        return Stream.of(
            new EmptyNoteCase("a note whose lyric is missing",
                index -> missingLyricColumn(index, StaffElementFactory.crotchet(), NARROW_PLACEHOLDER_WIDTH_SS)),
            new EmptyNoteCase("a note that needs no lyric",
                index -> bareColumn(index, StaffElementFactory.crotchet())));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("emptyNoteCases")
    void testAnEnteringWordDrawsNoHyphenBeforeASyllableBehindAnEmptyNote(EmptyNoteCase testCase) {
        var result = build(
            List.of(
                testCase.columnAt().apply(0),
                carrierColumn(1, Lyric.Carrier.Kind.HYPHEN),
                syllableColumn(2, LAST_SYLLABLE, SyllableEnd.WORD_END)),
            lineEdges(LyricLayoutBuilder.EnteringMark.HYPHEN, ENTRY_XSS));

        assertThat(result.connectors()).isEmpty();
        assertThat(result.markIntoNextLine()).isEqualTo(LyricLayoutBuilder.EnteringMark.NONE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("emptyNoteCases")
    void testAnEnteringWordDrawsNoHyphenAtAnEmptyNoteWithNoSyllableOnTheLine(EmptyNoteCase testCase) {
        var result = build(
            List.of(testCase.columnAt().apply(0), carrierColumn(1, Lyric.Carrier.Kind.HYPHEN)),
            lineEdges(LyricLayoutBuilder.EnteringMark.HYPHEN, ENTRY_XSS));

        assertThat(result.connectors()).isEmpty();
        assertThat(result.markIntoNextLine()).isEqualTo(LyricLayoutBuilder.EnteringMark.NONE);
    }

    /**
     * A hyphenated word left open whose next syllable slot stands behind a column that can take no
     * syllable.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param opening     the column that opens the word
     * @param middle      the column between it and the slot
     */
    private record DanglingHyphenCase(
        String description, Supplier<ElementColumn> opening, Supplier<ElementColumn> middle) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<DanglingHyphenCase> danglingHyphenCases() {
        return Stream.of(
            new DanglingHyphenCase(
                "a hyphen left open at the end of a line reaches the next syllable slot",
                () -> syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.CONTINUES),
                () -> bareColumn(1, StaffElementFactory.singleBarline())),
            new DanglingHyphenCase(
                "a hyphen left open in front of a rest that starts no line of the lyrics passes under the rest",
                () -> syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.CONTINUES),
                () -> bareColumn(1, StaffElementFactory.crotchetRest())),
            // A note with a grace note paired in front of it carries the grace's syllable, never one
            // of its own, so it is not the slot the word continues on however note-like its type is.
            new DanglingHyphenCase(
                "a hyphen opened on a grace note reaches past the host that can bear no syllable",
                () -> column(0, pairedGrace(null),
                    new Lyric.Syllable(text(FIRST_SYLLABLE), SyllableEnd.CONTINUES)),
                () -> bareColumn(1, StaffElementFactory.crotchet())));
    }

    static Stream<Arguments> danglingHyphenAtEmptyNoteCases() {
        return danglingHyphenCases()
            .flatMap(testCase -> emptyNoteCases().map(emptyNote -> Arguments.of(testCase, emptyNote)));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("danglingHyphenAtEmptyNoteCases")
    void testAHyphenLeftOpenReachesTheNextSyllableSlot(DanglingHyphenCase testCase, EmptyNoteCase emptyNote) {
        var opening = testCase.opening().get();
        var slot = emptyNote.columnAt().apply(2);
        var laterSlot = emptyNote.columnAt().apply(3);

        var result = build(List.of(opening, testCase.middle().get(), slot, laterSlot));
        var hyphen = onlyConnector(result, LyricConnectorLayout.Kind.DANGLING_HYPHEN);

        assertThat(hyphen.extent().xSs())
            .as("the hyphen starts at the end of the syllable")
            .isCloseTo(syllableBoxRightXSs(opening), within(TOLERANCE_SS));
        assertThat(hyphen.extent().rightXSs())
            .as("the hyphen ends at the left edge of the note that will carry the next syllable")
            .isCloseTo(slot.getLeftEdgeXSs(), within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("emptyNoteCases")
    void testAHyphenLeftOpenEndsAWordGapInFrontOfARestThatStartsALine(EmptyNoteCase emptyNote) {
        var rest = startingRestColumn(1);

        var result = build(List.of(
            syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.CONTINUES), rest, emptyNote.columnAt().apply(2)));
        var hyphen = onlyConnector(result, LyricConnectorLayout.Kind.DANGLING_HYPHEN);

        assertThat(hyphen.extent().widthSs())
            .as("the fixture reaches the case only if the hyphen has more room than its own width")
            .isGreaterThan(HYPHEN_WIDTH_SS);
        assertThat(hyphen.extent().rightXSs())
            .isCloseTo(rest.getLeftEdgeXSs() - WORD_GAP_SS, within(TOLERANCE_SS));
    }

    @Test
    void testAHyphenLeftOpenInFrontOfARestThatStartsALineIsNeverShorterThanOneHyphen() {
        var opening = column(0, StaffElementFactory.crotchet(), new ElementColumn.MeasuredSyllable(
            new Lyric.Syllable(text(FIRST_SYLLABLE), SyllableEnd.CONTINUES),
            SYLLABLE_THAT_FITS_ALONE_WIDTH_SS, FIRST_GRAPHEME_WIDTH_SS));

        var result = build(List.of(
            opening, startingRestColumn(1), bareColumn(2, StaffElementFactory.crotchet())));
        var hyphen = onlyConnector(result, LyricConnectorLayout.Kind.DANGLING_HYPHEN);

        assertThat(hyphen.extent().xSs()).isCloseTo(syllableBoxRightXSs(opening), within(TOLERANCE_SS));
        assertThat(hyphen.extent().widthSs()).isCloseTo(HYPHEN_WIDTH_SS, within(TOLERANCE_SS));
    }

    @Test
    void testAHyphenWithNoSyllableSlotLeftOnTheLineReachesTheExitLimit() {
        var opening = syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.CONTINUES);

        var result = build(
            List.of(opening),
            lineEdges(LyricLayoutBuilder.EnteringMark.NONE, ENTRY_XSS));
        var hyphen = onlyConnector(result, LyricConnectorLayout.Kind.HYPHEN);

        assertThat(hyphen.extent().xSs())
            .as("the hyphens start at the end of the syllable")
            .isCloseTo(syllableBoxRightXSs(opening), within(TOLERANCE_SS));
        assertThat(hyphen.extent().rightXSs())
            .as("hyphens fill the space from the syllable to the exit limit")
            .isCloseTo(FAR_EXIT_LIMIT_XSS, within(TOLERANCE_SS));
    }

    /**
     * A melisma that nothing closes before the line ends continues onto the next line.
     *
     * @param description   the case, which doubles as the parameterized display name
     * @param openingColumn the column of the syllable that starts the melisma, or {@code null} when the
     *                      melisma enters the line
     * @param following     the columns after that one, which close nothing
     */
    private record OpenMelismaCase(
        String description, @Nullable ElementColumn openingColumn, List<ElementColumn> following) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<OpenMelismaCase> openMelismaCases() {
        return Stream.of(
            new OpenMelismaCase("the syllable is on the line's last note",
                syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.MELISMA), List.of()),
            new OpenMelismaCase("a barline and a carrier follow the syllable",
                syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.MELISMA),
                List.of(
                    bareColumn(1, StaffElementFactory.singleBarline()),
                    carrierColumn(2, Lyric.Carrier.Kind.MELISMA))),
            new OpenMelismaCase("the melisma crosses the whole line", null,
                List.of(
                    carrierColumn(0, Lyric.Carrier.Kind.MELISMA),
                    carrierColumn(1, Lyric.Carrier.Kind.MELISMA)))
        );
    }

    /**
     * The fixture's leading continuation enters a line whose note that ends it stands far enough
     * past the entry that the melisma's minimum length does not decide the end, as on every real
     * line, where the first note stands past the staff header by more than that length.
     */
    @Test
    void testAMelismaContinuedFromThePreviousLineRunsFromPastTheHeaderToTheNoteheadThatEndsIt() {
        var stop = carrierColumn(2, Lyric.Carrier.Kind.MELISMA_END);

        var result = build(
            List.of(stop),
            lineEdges(LyricLayoutBuilder.EnteringMark.EXTENDER, HEADER_ENTRY_XSS));
        var extender = onlyConnector(result, LyricConnectorLayout.Kind.EXTENDER);

        assertThat(stop.getNoteheadRightEdgeXSs() - HEADER_ENTRY_XSS)
            .as("the fixture reaches the case only if the notehead stands past the minimum melisma length")
            .isGreaterThan(LyricMetrics.MIN_MELISMA_LENGTH_SS);
        assertThat(extender.extent().xSs())
            .as("the melisma starts where a mark enters the line")
            .isCloseTo(HEADER_ENTRY_XSS, within(TOLERANCE_SS));
        assertThat(extender.extent().rightXSs())
            .as("the melisma ends at the right edge of the notehead that ends it")
            .isCloseTo(stop.getNoteheadRightEdgeXSs(), within(TOLERANCE_SS));
        assertThat(extender.anchor())
            .as("the syllable of the melisma is on an earlier line")
            .isEqualTo(new LyricConnectorLayout.OnEarlierLine());
    }

    /**
     * A line that a melisma enters, whose first syllable leaves it less than its minimum length.
     *
     * @param description             the case, which doubles as the parameterized display name
     * @param syllableLeftPastEntrySs how far the syllable's left edge stands right of where the
     *                                melisma enters; negative when it stands left of it
     */
    private record EnteringMelismaShortOfRoomCase(String description, double syllableLeftPastEntrySs) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<EnteringMelismaShortOfRoomCase> enteringMelismaShortOfRoomCases() {
        return Stream.of(
            new EnteringMelismaShortOfRoomCase(
                "the first syllable starts left of where the melisma enters", -SPACE_WIDTH_SS),
            new EnteringMelismaShortOfRoomCase(
                "the first syllable starts less than one word space past it", SPACE_WIDTH_SS / 2),
            new EnteringMelismaShortOfRoomCase(
                "the room is shorter than the minimum melisma length",
                SPACE_WIDTH_SS + LyricMetrics.MIN_MELISMA_LENGTH_SS / 2)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("enteringMelismaShortOfRoomCases")
    void testAnEnteringMelismaShortOfRoomExtendsLeftToItsMinimumLength(
        EnteringMelismaShortOfRoomCase testCase) {

        var syllable = syllableColumn(1, LAST_SYLLABLE, SyllableEnd.WORD_END);
        var entryXSs = syllableBoxLeftXSs(syllable) - testCase.syllableLeftPastEntrySs();

        var result = build(List.of(syllable), lineEdges(LyricLayoutBuilder.EnteringMark.EXTENDER, entryXSs));
        var extender = onlyConnector(result, LyricConnectorLayout.Kind.EXTENDER);
        var endXSs = syllableBoxLeftXSs(syllable) - SPACE_WIDTH_SS;

        assertThat(extender.extent().rightXSs())
            .as("the melisma ends one word space in front of the syllable")
            .isCloseTo(endXSs, within(TOLERANCE_SS));
        assertThat(extender.extent().xSs())
            .as("the melisma has its minimum length")
            .isCloseTo(endXSs - LyricMetrics.MIN_MELISMA_LENGTH_SS, within(TOLERANCE_SS));
        assertThat(result.markIntoNextLine()).isEqualTo(LyricLayoutBuilder.EnteringMark.NONE);
    }

    /** Which of the two places where a melisma can end is the later one. */
    private enum MelismaEndDecider {
        NOTEHEAD_EDGE,
        MINIMUM_LENGTH
    }

    /**
     * A syllable that opens a melisma, and the element that ends it on the same line.
     *
     * @param description     the case, which doubles as the parameterized display name
     * @param element         the element that holds the {@code MELISMA_END} carrier
     * @param endColumnIndex  the column position of that element, which sets how far it stands
     *                        from the syllable
     * @param syllableWidthSs the width of the syllable, which sets where the extender starts
     * @param decider         which place decides the end of the extender
     * @param following       the columns after that element
     */
    private record MelismaEndCase(
        String description,
        Supplier<StaffElement> element,
        int endColumnIndex,
        double syllableWidthSs,
        MelismaEndDecider decider,
        List<ElementColumn> following
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MelismaEndCase> melismaEndCases() {
        var farSyllable = syllableColumn(FAR_SYLLABLE_COLUMN_INDEX, LAST_SYLLABLE, SyllableEnd.WORD_END);

        return Stream.of(
            new MelismaEndCase("the notehead's right edge decides", StaffElementFactory::crotchet,
                FAR_END_COLUMN_INDEX, SYLLABLE_WIDTH_SS, MelismaEndDecider.NOTEHEAD_EDGE, List.of()),
            new MelismaEndCase("the minimum length decides before a note", StaffElementFactory::crotchet,
                NEAR_END_COLUMN_INDEX, LONG_REACHING_SYLLABLE_WIDTH_SS, MelismaEndDecider.MINIMUM_LENGTH, List.of()),
            new MelismaEndCase("the rest's right edge decides", StaffElementFactory::crotchetRest,
                FAR_END_COLUMN_INDEX, SYLLABLE_WIDTH_SS, MelismaEndDecider.NOTEHEAD_EDGE, List.of()),
            new MelismaEndCase("the minimum length decides before a rest", StaffElementFactory::crotchetRest,
                NEAR_END_COLUMN_INDEX, LONG_REACHING_SYLLABLE_WIDTH_SS, MelismaEndDecider.MINIMUM_LENGTH, List.of()),
            new MelismaEndCase("a syllable stands far after the note", StaffElementFactory::crotchet,
                FAR_END_COLUMN_INDEX, SYLLABLE_WIDTH_SS, MelismaEndDecider.NOTEHEAD_EDGE, List.of(farSyllable)),
            new MelismaEndCase("a syllable stands far after the rest", StaffElementFactory::crotchetRest,
                FAR_END_COLUMN_INDEX, SYLLABLE_WIDTH_SS, MelismaEndDecider.NOTEHEAD_EDGE, List.of(farSyllable))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("melismaEndCases")
    void testAMelismaEndsAtTheLaterOfItsMinimumLengthAndTheRightEdgeThatEndsIt(MelismaEndCase testCase) {
        var syllable = new Lyric.Syllable(text(FIRST_SYLLABLE), SyllableEnd.MELISMA);
        var start = column(0, StaffElementFactory.crotchet(), new ElementColumn.MeasuredSyllable(
            syllable, testCase.syllableWidthSs(), testCase.syllableWidthSs()));
        var stop = column(testCase.endColumnIndex(), testCase.element().get(),
            new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END));

        var columns = new ArrayList<>(List.of(start, stop));
        columns.addAll(testCase.following());

        var extender = onlyConnector(build(columns), LyricConnectorLayout.Kind.EXTENDER);

        var syllableEndXSs = start.getNoteheadCenterXSs() + testCase.syllableWidthSs() / 2.0;
        var minimumEndXSs = syllableEndXSs + LyricMetrics.MIN_MELISMA_LENGTH_SS;
        var rightEdgeXSs = stop.getNoteheadRightEdgeXSs();
        var expectedEndXSs = switch (testCase.decider()) {
            case NOTEHEAD_EDGE -> {
                assertThat(rightEdgeXSs)
                    .as("the fixture reaches the case only if the right edge stands past the minimum length")
                    .isGreaterThan(minimumEndXSs);
                yield rightEdgeXSs;
            }
            case MINIMUM_LENGTH -> {
                assertThat(minimumEndXSs)
                    .as("the fixture reaches the case only if the minimum length reaches past the right edge")
                    .isGreaterThan(rightEdgeXSs);
                yield minimumEndXSs;
            }
        };

        assertThat(extender.extent().rightXSs()).isCloseTo(expectedEndXSs, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("openMelismaCases")
    void testAMelismaLeftOpenAtTheEndOfALineReachesTheExitLimit(OpenMelismaCase testCase) {
        var openingColumn = testCase.openingColumn();
        var following = testCase.following();
        LyricLayoutBuilder.Result result;
        double expectedStartXSs;
        LyricConnectorLayout.AnchorSyllable expectedAnchor;

        if (openingColumn == null) {
            result = build(following, lineEdges(LyricLayoutBuilder.EnteringMark.EXTENDER, HEADER_ENTRY_XSS));
            expectedStartXSs = HEADER_ENTRY_XSS;
            expectedAnchor = new LyricConnectorLayout.OnEarlierLine();
        } else {
            var columns = new ArrayList<>(List.of(openingColumn));
            columns.addAll(following);
            result = build(columns);
            expectedStartXSs = syllableBoxRightXSs(openingColumn);
            expectedAnchor = new LyricConnectorLayout.OnThisLine(0);
        }

        var extender = onlyConnector(result, LyricConnectorLayout.Kind.EXTENDER);

        assertThat(result.markIntoNextLine())
            .as("the melisma runs off the line")
            .isEqualTo(LyricLayoutBuilder.EnteringMark.EXTENDER);
        assertThat(extender.extent().xSs())
            .as("the melisma starts at the end of its syllable, or where a mark enters the line")
            .isCloseTo(expectedStartXSs, within(TOLERANCE_SS));
        assertThat(extender.extent().rightXSs())
            .as("the melisma runs to where a mark exiting the line stops")
            .isCloseTo(FAR_EXIT_LIMIT_XSS, within(TOLERANCE_SS));
        assertThat(extender.anchor())
            .as("the syllable that opened the melisma")
            .isEqualTo(expectedAnchor);
    }

    /** @param exitBeforeSyllableEndSs how far left of the end of the syllable a mark exits the line */
    @ParameterizedTest
    @ValueSource(doubles = {0.0, SYLLABLE_WIDTH_SS})
    void testAMelismaWithNoRoomBeforeTheExitLimitIsNotDrawnAndRunsIntoTheNextLine(double exitBeforeSyllableEndSs) {
        var syllable = syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.MELISMA);
        var limits = new LineCrossingLimits(
            ENTRY_XSS, syllableBoxRightXSs(syllable) - exitBeforeSyllableEndSs, LineEndAnchor.STAFF);

        var result = build(
            List.of(syllable),
            new LyricLayoutBuilder.LineEdges(LyricLayoutBuilder.EnteringMark.NONE, limits));

        assertThat(result.connectors()).isEmpty();
        assertThat(result.markIntoNextLine()).isEqualTo(LyricLayoutBuilder.EnteringMark.EXTENDER);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("wordOffLineCases")
    void testAWordThatRunsOffTheLineThroughCarriersReachesTheExitLimit(MarkIntoNextLineCase testCase) {
        var result = build(
            testCase.columns(),
            lineEdges(testCase.entering(), ENTRY_XSS));
        var hyphen = onlyConnector(result, LyricConnectorLayout.Kind.HYPHEN);

        assertThat(result.connectors())
            .as("no single hyphen stands in for the hyphens that run off the line")
            .noneMatch(connector -> connector.kind() == LyricConnectorLayout.Kind.DANGLING_HYPHEN);
        assertThat(hyphen.extent().rightXSs())
            .as("hyphens fill the space over the carriers to the exit limit")
            .isCloseTo(FAR_EXIT_LIMIT_XSS, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markIntoNextLineCases")
    void testTheMarkIntoTheNextLineIsTheChainThatRunsOffTheLine(MarkIntoNextLineCase testCase) {
        var result = build(
            testCase.columns(),
            lineEdges(testCase.entering(), ENTRY_XSS));

        assertThat(result.markIntoNextLine()).isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("placeholderCases")
    void testOnlyAColumnWithAMissingLyricGetsAPlaceholder(PlaceholderCase testCase) {
        var result = build(testCase.columns());

        var expectedBearers = testCase.columns().stream()
            .filter(ElementColumn::isLyricMissing)
            .map(ElementColumn::getElement)
            .toList();

        assertThat(result.placeholders().keySet()).containsExactlyInAnyOrderElementsOf(expectedBearers);
        assertThat(result.placeholders().values())
            .allSatisfy(box -> assertThat(box.text()).isEqualTo(LyricFontMetrics.PLACEHOLDER_TEXT));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("placementCases")
    void testAPlaceholderSitsWhereASyllableOfItsWidthWould(PlacementCase testCase) {
        var bearer = testCase.columns().getFirst();
        var placeholder = build(testCase.columns()).placeholders().get(bearer.getElement());

        assertThat(placeholder).isNotNull();
        assertThat(placeholder.widthSs()).isEqualTo(bearer.getLyricTextWidthSs());
        assertThat(placeholder.xSs()).isCloseTo(testCase.expectedLeftXSs(), within(TOLERANCE_SS));
    }

    @Test
    void testAWideSyllableOnAGraceNoteWithNoGlissandoIsCenteredOnItsOwnNotehead() {
        var lyric = new ElementColumn.MeasuredSyllable(
            new Lyric.Syllable(text(FIRST_SYLLABLE), SyllableEnd.WORD_END), WIDE_SYLLABLE_WIDTH_SS, SYLLABLE_WIDTH_SS);
        var grace = column(0, StaffElementFactory.graceQuaver(), lyric);
        var next = bareColumn(1, StaffElementFactory.crotchet());

        assertThat(build(List.of(grace, next)).boxes().get(grace.getElement()))
            .isNotNull()
            .satisfies(box -> assertThat(box.xSs())
                .isCloseTo(grace.getNoteheadCenterXSs() - WIDE_SYLLABLE_WIDTH_SS / 2.0, within(TOLERANCE_SS)));
    }

    /**
     * The syllable of a paired grace note, whose melisma, if it has one, ends on the host.
     *
     * @param description     the case, which doubles as the parameterized display name
     * @param syllableWidthSs the width of the syllable
     * @param end             whether the syllable opens a melisma
     * @param expectedLeftXSs the left edge of the syllable's box
     * @param drawsExtender   whether the melisma has an extender
     */
    private record PairedSyllableCase(
        String description,
        double syllableWidthSs,
        SyllableEnd end,
        double expectedLeftXSs,
        boolean drawsExtender
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<PairedSyllableCase> pairedSyllableCases() {
        var syllableCenteredOnNoteheadXSs = (GRACE_NOTEHEAD_WIDTH_SS - SYLLABLE_WIDTH_SS) / 2.0;
        var firstGraphemeCenteredOnNoteheadXSs = (GRACE_NOTEHEAD_WIDTH_SS - FIRST_GRAPHEME_WIDTH_SS) / 2.0;
        var syllableAndMelismaWidthSs = SYLLABLE_THAT_FITS_ALONE_WIDTH_SS + LyricMetrics.MIN_MELISMA_LENGTH_SS;

        return Stream.of(
            new PairedSyllableCase("narrower than the grace notehead: centered on it",
                SYLLABLE_WIDTH_SS, SyllableEnd.WORD_END, syllableCenteredOnNoteheadXSs, false),
            new PairedSyllableCase("narrower than the grace notehead, with a melisma: centered on it",
                SYLLABLE_WIDTH_SS, SyllableEnd.MELISMA, syllableCenteredOnNoteheadXSs, true),
            new PairedSyllableCase("fits in the pair: first grapheme centered on the notehead",
                SYLLABLE_THAT_FITS_ALONE_WIDTH_SS, SyllableEnd.WORD_END, firstGraphemeCenteredOnNoteheadXSs, false),
            new PairedSyllableCase("fits in the pair with its melisma: first grapheme centered on the notehead",
                SYLLABLE_THAT_FITS_WITH_MELISMA_WIDTH_SS, SyllableEnd.MELISMA, firstGraphemeCenteredOnNoteheadXSs,
                true),
            new PairedSyllableCase("fits in the pair only without its melisma: the two centered on the pair",
                SYLLABLE_THAT_FITS_ALONE_WIDTH_SS, SyllableEnd.MELISMA,
                (PAIR_WIDTH_SS - syllableAndMelismaWidthSs) / 2.0, true),
            new PairedSyllableCase("as wide as the pair: centered on it, melisma not drawn",
                PAIR_WIDTH_SS, SyllableEnd.MELISMA, 0.0, false),
            new PairedSyllableCase("wider than the pair: centered on it, melisma not drawn",
                WIDE_SYLLABLE_WIDTH_SS, SyllableEnd.MELISMA, (PAIR_WIDTH_SS - WIDE_SYLLABLE_WIDTH_SS) / 2.0, false)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("pairedSyllableCases")
    void testASyllableOnAPairedGraceNoteIsPlacedByWhatThePairHolds(PairedSyllableCase testCase) {
        var end = testCase.end();
        var grace = pairedGraceSyllableColumn(testCase.syllableWidthSs(), end);
        var host = end == SyllableEnd.MELISMA
            ? carrierColumn(1, Lyric.Carrier.Kind.MELISMA_END)
            : bareColumn(1, StaffElementFactory.crotchet());

        var result = build(List.of(grace, host));

        assertThat(result.boxes().get(grace.getElement()))
            .isNotNull()
            .satisfies(box -> assertThat(box.xSs())
                .isCloseTo(testCase.expectedLeftXSs(), within(TOLERANCE_SS)));

        if (testCase.drawsExtender()) {
            onlyConnector(result, LyricConnectorLayout.Kind.EXTENDER);
        } else {
            assertThat(result.connectors()).isEmpty();
        }
    }

    /** Only the host of the grace note that opened the melisma leaves its extender undrawn. */
    @Test
    void testAMelismaFromASyllableWiderThanItsPairIsDrawnWhenItEndsOnTheHostOfALaterPair() {
        var laterHost = carrierColumn(3, Lyric.Carrier.Kind.MELISMA_END);

        var result = build(List.of(
            pairedGraceSyllableColumn(WIDE_SYLLABLE_WIDTH_SS, SyllableEnd.MELISMA),
            carrierColumn(1, Lyric.Carrier.Kind.MELISMA),
            column(2, pairedGrace(null), new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA)),
            laterHost));
        var extender = onlyConnector(result, LyricConnectorLayout.Kind.EXTENDER);

        assertThat(extender.extent().rightXSs())
            .as("the melisma reaches the notehead of the later host")
            .isCloseTo(laterHost.getNoteheadRightEdgeXSs(), within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.LyricNotes#connectorOpeningEnds")
    void testAPlaceholderNeitherOpensNorClosesAConnector(SyllableEnd openingEnd) {
        var openingLyric = new Lyric.Syllable(text(FIRST_SYLLABLE), openingEnd);
        var closingLyric = new Lyric.Syllable(text(LAST_SYLLABLE), SyllableEnd.WORD_END);

        var withPlaceholder = build(List.of(
            column(0, StaffElementFactory.crotchet(), openingLyric),
            missingLyricColumn(1, StaffElementFactory.crotchet(), NARROW_PLACEHOLDER_WIDTH_SS),
            column(2, StaffElementFactory.crotchet(), closingLyric)));
        var withoutPlaceholder = build(List.of(
            column(0, StaffElementFactory.crotchet(), openingLyric),
            bareColumn(1, StaffElementFactory.crotchetRest()),
            column(2, StaffElementFactory.crotchet(), closingLyric)));

        assertThat(withPlaceholder.placeholders()).hasSize(1);
        assertThat(withoutPlaceholder.placeholders()).isEmpty();
        assertThat(withPlaceholder.connectors()).isNotEmpty();
        assertThat(withPlaceholder.connectors()).isEqualTo(withoutPlaceholder.connectors());
    }

    /**
     * One line, whose columns with a missing lyric get a placeholder.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param columns     the line's columns
     */
    private record PlaceholderCase(String description, List<ElementColumn> columns) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * One line, and where the placeholder of its first column goes.
     *
     * @param description     the case, which doubles as the parameterized display name
     * @param columns         the line's columns
     * @param expectedLeftXSs the left edge of the placeholder's box
     */
    private record PlacementCase(
        String description,
        List<ElementColumn> columns,
        double expectedLeftXSs
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * One line, and the chain that runs off its right edge into the next line.
     *
     * @param description the case, which doubles as the parameterized display name
     * @param entering    the mark that enters the line
     * @param columns     the line's columns
     * @param expected    the mark that the next line receives
     */
    private record MarkIntoNextLineCase(
        String description,
        LyricLayoutBuilder.EnteringMark entering,
        List<ElementColumn> columns,
        LyricLayoutBuilder.EnteringMark expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<MarkIntoNextLineCase> markIntoNextLineCases() {
        var none = LyricLayoutBuilder.EnteringMark.NONE;
        var extender = LyricLayoutBuilder.EnteringMark.EXTENDER;
        var hyphen = LyricLayoutBuilder.EnteringMark.HYPHEN;

        return Stream.of(
            new MarkIntoNextLineCase("a word that ends on the line", none,
                List.of(syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.WORD_END)), none),
            new MarkIntoNextLineCase("a melisma that ends on the line", none,
                List.of(
                    syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.MELISMA),
                    carrierColumn(1, Lyric.Carrier.Kind.MELISMA_END)),
                none),
            new MarkIntoNextLineCase("a melisma left open on the line", none,
                List.of(
                    syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.MELISMA),
                    carrierColumn(1, Lyric.Carrier.Kind.MELISMA)),
                extender),
            new MarkIntoNextLineCase("a word that continues from the line's last note", none,
                List.of(syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.CONTINUES)), hyphen),
            new MarkIntoNextLineCase("a word that continues through a carrier on the line's last note", none,
                List.of(
                    syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.CONTINUES),
                    carrierColumn(1, Lyric.Carrier.Kind.HYPHEN)),
                hyphen),
            new MarkIntoNextLineCase("a word left open before an empty note on the line", none,
                List.of(
                    syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.CONTINUES),
                    bareColumn(1, StaffElementFactory.crotchet())),
                none),
            new MarkIntoNextLineCase("a compound word that continues from the line's last note", none,
                List.of(syllableColumn(0, FIRST_SYLLABLE, SyllableEnd.CONTINUES_COMPOUND)), hyphen),
            new MarkIntoNextLineCase("an entering compound word that runs through the line on a carrier", hyphen,
                List.of(carrierColumn(0, Lyric.Carrier.Kind.COMPOUND)), hyphen),
            new MarkIntoNextLineCase("an entering melisma that runs through the line", extender,
                List.of(carrierColumn(0, Lyric.Carrier.Kind.MELISMA)), extender),
            new MarkIntoNextLineCase("an entering melisma that ends on the line", extender,
                List.of(carrierColumn(0, Lyric.Carrier.Kind.MELISMA_END)), none),
            new MarkIntoNextLineCase("an entering word that runs through the line on carriers", hyphen,
                List.of(carrierColumn(0, Lyric.Carrier.Kind.HYPHEN), carrierColumn(1, Lyric.Carrier.Kind.HYPHEN)),
                hyphen),
            new MarkIntoNextLineCase("an entering word on a line with no note that can bear a syllable", hyphen,
                List.of(bareColumn(0, StaffElementFactory.singleBarline())), hyphen),
            new MarkIntoNextLineCase("an entering word on a line with only a rest that holds its carrier", hyphen,
                List.of(restInsideAWord(0)), hyphen),
            new MarkIntoNextLineCase("an entering word that ends on the line", hyphen,
                List.of(
                    carrierColumn(0, Lyric.Carrier.Kind.HYPHEN),
                    syllableColumn(1, LAST_SYLLABLE, SyllableEnd.WORD_END)),
                none)
        );
    }

    /** The rows of {@link #markIntoNextLineCases} where a word runs off the line through a word carrier. */
    static Stream<MarkIntoNextLineCase> wordOffLineCases() {
        return markIntoNextLineCases()
            .filter(testCase -> testCase.expected() == LyricLayoutBuilder.EnteringMark.HYPHEN)
            .filter(testCase -> testCase.columns().stream()
                .anyMatch(column -> column.getLyric() instanceof Lyric.Carrier));
    }

    private static ElementColumn carrierColumn(int index, Lyric.Carrier.Kind kind) {
        return column(index, StaffElementFactory.crotchet(), new Lyric.Carrier(kind));
    }

    private static ElementColumn restInsideAWord(int index) {
        return column(index, StaffElementFactory.crotchetRest(), new Lyric.Carrier(Lyric.Carrier.Kind.HYPHEN));
    }

    private static Lyric lyricOf(String text) {
        return new Lyric.Syllable(text(text), SyllableEnd.WORD_END);
    }

    static Stream<PlaceholderCase> placeholderCases() {
        return Stream.of(
            new PlaceholderCase("a note whose lyric is missing",
                List.of(missingLyricColumn(0, StaffElementFactory.crotchet(), NARROW_PLACEHOLDER_WIDTH_SS))),
            new PlaceholderCase("a note with a syllable",
                List.of(column(0, StaffElementFactory.crotchet(), lyricOf(FIRST_SYLLABLE)))),
            new PlaceholderCase("a note with a carrier",
                List.of(carrierColumn(0, Lyric.Carrier.Kind.HYPHEN))),
            new PlaceholderCase("a note that has no lyric and needs none",
                List.of(bareColumn(0, StaffElementFactory.crotchet()))),
            new PlaceholderCase("a grace note whose lyric is missing, and its host",
                pairedGraceAndHost(NARROW_PLACEHOLDER_WIDTH_SS)),
            new PlaceholderCase("two notes whose lyrics are missing around one with a syllable", List.of(
                missingLyricColumn(0, StaffElementFactory.crotchet(), NARROW_PLACEHOLDER_WIDTH_SS),
                column(1, StaffElementFactory.crotchet(), lyricOf(FIRST_SYLLABLE)),
                missingLyricColumn(2, StaffElementFactory.crotchet(), NARROW_PLACEHOLDER_WIDTH_SS)))
        );
    }

    static Stream<PlacementCase> placementCases() {
        return Stream.of(
            new PlacementCase("a note's placeholder is centered on its notehead",
                List.of(missingLyricColumn(0, StaffElementFactory.crotchet(), NARROW_PLACEHOLDER_WIDTH_SS)),
                (NOTEHEAD_WIDTH_SS - NARROW_PLACEHOLDER_WIDTH_SS) / 2.0),
            new PlacementCase("a grace note's placeholder narrower than its notehead is centered on it",
                pairedGraceAndHost(NARROW_PLACEHOLDER_WIDTH_SS),
                (GRACE_NOTEHEAD_WIDTH_SS - NARROW_PLACEHOLDER_WIDTH_SS) / 2.0),
            new PlacementCase("a grace note's placeholder wider than its notehead starts centered on it",
                pairedGraceAndHost(MID_PLACEHOLDER_WIDTH_SS),
                (GRACE_NOTEHEAD_WIDTH_SS - MID_PLACEHOLDER_WIDTH_SS) / 2.0),
            new PlacementCase("a grace note's placeholder wider than the pair is centered on the pair",
                pairedGraceAndHost(WIDE_PLACEHOLDER_WIDTH_SS),
                (PAIR_WIDTH_SS - WIDE_PLACEHOLDER_WIDTH_SS) / 2.0)
        );
    }

    /** The line's first column: a paired grace note with a syllable. */
    private static ElementColumn pairedGraceSyllableColumn(double syllableWidthSs, SyllableEnd end) {
        return column(0, pairedGrace(null), new ElementColumn.MeasuredSyllable(
            new Lyric.Syllable(text(FIRST_SYLLABLE), end), syllableWidthSs, FIRST_GRAPHEME_WIDTH_SS));
    }

    /** A paired grace note whose lyric is missing, and its host, {@link #PAIR_WIDTH_SS} wide together. */
    private static List<ElementColumn> pairedGraceAndHost(double placeholderWidthSs) {
        return List.of(
            missingLyricColumn(0, pairedGrace(null), placeholderWidthSs),
            bareColumn(1, StaffElementFactory.crotchet()));
    }

    /** The columns, second on their line, that hold no lyric. */
    static Stream<InterveningColumn> interveningColumns() {
        return Stream.of(
            intervening("a note with no lyric", StaffElementFactory::crotchet),
            intervening("a rest", StaffElementFactory::crotchetRest),
            intervening("a barline", StaffElementFactory::singleBarline),
            intervening("a breath mark", StaffElementFactory::breathMark),
            new InterveningColumn("a key change", () -> column(1,
                new ElementColumn.MeasuredElement(
                    StaffElementFactory.keyChange(Key.FOUR_SHARPS),
                    Key.FOUR_SHARPS.signatureRun().widthSs()),
                new ElementColumn.NoLyric()))
        );
    }

    /** The columns, second on their line, that can stand between two syllables of one word. */
    static Stream<InterveningColumn> columnsInsideAWord() {
        var wordCarriers = Stream.of(Lyric.Carrier.Kind.values())
            .filter(Lyric.Carrier.Kind::joinsWord)
            .map(kind -> new InterveningColumn(
                "a note that holds a " + kind + " carrier", () -> carrierColumn(1, kind)));

        return Stream.concat(interveningColumns(), wordCarriers);
    }

    private static InterveningColumn intervening(String description, Supplier<StaffElement> element) {
        return new InterveningColumn(description, () -> bareColumn(1, element.get()));
    }

    /** The ends of a line whose exit limit stands far past every fixture's columns. */
    private static LyricLayoutBuilder.LineEdges lineEdges(
        LyricLayoutBuilder.EnteringMark entering, double entryXSs) {

        return new LyricLayoutBuilder.LineEdges(
            entering, new LineCrossingLimits(entryXSs, FAR_EXIT_LIMIT_XSS, LineEndAnchor.STAFF));
    }

    private static LyricLayoutBuilder.Result build(List<ElementColumn> columns) {
        return build(columns, lineEdges(LyricLayoutBuilder.EnteringMark.NONE, ENTRY_XSS));
    }

    private static LyricLayoutBuilder.Result build(
        List<ElementColumn> columns, LyricLayoutBuilder.LineEdges edges) {

        return LyricLayoutBuilder.build(columns, LYRIC_WIDTHS, edges);
    }

    /**
     * The one connector of {@code kind} the fixture produces. Asserting there is exactly one is
     * part of the promise: a chain that reached its target emits a single span.
     */
    private static LyricConnectorLayout onlyConnector(
        LyricLayoutBuilder.Result result,
        LyricConnectorLayout.Kind kind
    ) {
        var matching = result.connectors().stream().filter(connector -> connector.kind() == kind).toList();

        assertThat(matching).as("connectors of kind %s", kind).hasSize(1);

        return matching.getFirst();
    }

    private static ElementColumn syllableColumn(
        int index,
        String text,
        SyllableEnd end
    ) {
        return column(index, StaffElementFactory.crotchet(),
            new Lyric.Syllable(text(text), end));
    }

    /** A column that has no lyric and needs none. */
    private static ElementColumn bareColumn(int index, StaffElement element) {
        return column(index, element, new ElementColumn.NoLyric());
    }

    private static ElementColumn missingLyricColumn(int index, StaffElement element, double placeholderWidthSs) {
        return column(index, element, new ElementColumn.MissingLyric(placeholderWidthSs));
    }

    private static ElementColumn column(int index, StaffElement element, Lyric lyric) {
        var lyricSlot = switch (lyric) {
            case Lyric.Syllable syllable ->
                new ElementColumn.MeasuredSyllable(syllable, SYLLABLE_WIDTH_SS, SYLLABLE_WIDTH_SS);
            case Lyric.Carrier carrier -> new ElementColumn.CarriedLyric(carrier);
        };
        return column(index, element, lyricSlot);
    }

    private static ElementColumn column(int index, StaffElement element, ElementColumn.LyricSlot lyricSlot) {
        return column(index, measuredAsItStands(element), lyricSlot);
    }

    private static ElementColumn column(
        int index, ElementColumn.MeasuredElement measuredElement, ElementColumn.LyricSlot lyricSlot) {

        return placedAt(
            index, new ElementColumn(measuredElement, LinePlace.IN_LINE, lyricSlot, null, LYRIC_WIDTHS));
    }

    /** A rest with no lyric that starts a line of the lyrics. */
    private static ElementColumn startingRestColumn(int index) {
        return placedAt(index, new ElementColumn(
            measuredAsItStands(StaffElementFactory.crotchetRest()), LinePlace.LINE_START,
            new ElementColumn.NoLyric(), null, LYRIC_WIDTHS));
    }

    private static ElementColumn placedAt(int index, ElementColumn column) {
        column.setSpacedXSs(index * COLUMN_PITCH_SS);

        return column;
    }

    /** Where {@code column}'s syllable box starts: its text centered on the notehead. */
    private static double syllableBoxLeftXSs(ElementColumn column) {
        return column.getNoteheadCenterXSs() - column.getLyricTextWidthSs() / 2.0;
    }

    /** Where a hyphen or a melisma that {@code column}'s syllable opens starts. */
    private static double syllableBoxRightXSs(ElementColumn column) {
        return syllableBoxLeftXSs(column) + column.getLyricTextWidthSs();
    }
}
