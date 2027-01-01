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

import java.util.List;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.BarStroke;
import songscribe.engraving.EngravingConstants;
import songscribe.engraving.LyricMetrics;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.NullGuards.assertNonNull;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.layout.LineLayouts.layOut;
import static songscribe.layout.LineLayouts.narrowestSongToFit;
import static songscribe.layout.LineLayouts.overfullSong;

/**
 * The geometry {@link CautionaryKeySignature} promises: where the parts of a cautionary stand, and how
 * far they stand from the music. The bar that ends the music stands with the accidentals, and a bar
 * that a note follows stands with the music.
 */
class CautionaryKeySignatureTest extends UnitTest {

    /** Where the last column of an overflowing line stands, past the staff width of every fixture. */
    private static final double OVERFLOWING_COLUMN_X_SS = 1000.0;

    /** A nudge that carries a note far past the element after it, however narrow the line. */
    private static final double NUDGE_PAST_THE_NEXT_ELEMENT_SS = 10.0;

    /** Staff spaces within which two computed coordinates count as the same. */
    private static final double TOLERANCE_SS = 1e-9;

    /** The key the first line of a fixture starts in. */
    private static final Key START_KEY = Key.NO_ACCIDENTALS;

    /** A key that differs from {@link #START_KEY}. */
    private static final Key OTHER_KEY = Key.TWO_SHARPS;

    /**
     * One line ending, and what the cautionary after it owes.
     *
     * @param description  the case, as the test's display name
     * @param elements     makes the line's elements
     * @param drawsBarLine whether the cautionary is expected to draw a barline of its own
     */
    private record LineEndingCase(
        String description,
        Supplier<List<StaffElement>> elements,
        boolean drawsBarLine
    ) {

        Line line() {
            return lineBeforeAnother(elements.get());
        }

        /** The line, with so many fillers in front of its elements that it overflows. */
        Line overfullLine() {
            return overfullLineEndingIn(elements);
        }

        /** The expected span from the ink of the music to the first accidental. */
        double leadInSs(Line line) {
            return drawsBarLine
                ? line.getSong().getLineRest().valueSs()
                    + BarStroke.THIN.widthSs()
                    + EngravingConstants.KEY_SIGNATURE_PADDING_SS
                : EngravingConstants.KEY_SIGNATURE_PADDING_SS;
        }

        @Override
        public String toString() {
            return description;
        }
    }

    /** One song whose first line warns of nothing, so no cautionary is drawn on it. */
    private record NoCautionaryCase(String description, Supplier<Song> song) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** The cases of a line that holds an element, which are the ones that can overflow. */
    static Stream<LineEndingCase> filledLineCases() {
        return Stream.concat(
            Stream.of(new LineEndingCase("a note owes the cautionary its own barline",
                () -> List.of(crotchet()), true)),
            StaffElementFactory.barTypesBeforeTheSongsEnd().map(barType -> new LineEndingCase(
                "a %s is one the cautionary stands behind".formatted(barType),
                () -> List.of(StaffElementFactory.bar(barType)), false)));
    }

    /** Lines of two elements, the first nudged so far right that it reaches past the one after it. */
    static Stream<LineEndingCase> nudgedPastTheLastElementCases() {
        return Stream.concat(
            Stream.of(new LineEndingCase("a note ends the line",
                () -> List.of(nudgedCrotchet(), crotchet()), true)),
            StaffElementFactory.barTypesBeforeTheSongsEnd().map(barType -> new LineEndingCase(
                "a %s ends the line".formatted(barType),
                () -> List.of(nudgedCrotchet(), StaffElementFactory.bar(barType)), false)));
    }

    static Stream<LineEndingCase> lineEndingCases() {
        return Stream.concat(
            filledLineCases(),
            Stream.of(new LineEndingCase("an empty line owes the cautionary its own barline",
                List::of, true)));
    }

    static Stream<NoCautionaryCase> noCautionaryCases() {
        return Stream.of(
            new NoCautionaryCase("the line has no line after it",
                () -> buildSong(line -> line.append(crotchet()))),
            new NoCautionaryCase("the next line begins in the key this one leaves off in",
                () -> buildSong(line -> line.append(crotchet()), line -> line.append(crotchet()))),
            new NoCautionaryCase("the next line continues in the key of a change inside this one",
                () -> lineWithKeyChange(OTHER_KEY).getSong()));
    }

    @Test
    void testCautionaryAfterAKeyChangeInsideTheLineGoesFromThatKeyToTheNextLines() {
        var line = lineWithKeyChange(START_KEY);

        assertThat(cautionaryOf(line).run()).isEqualTo(START_KEY.signatureRunFrom(OTHER_KEY));
    }

    /** The staff end alone decides this placement, so an empty line is a case too. */
    @ParameterizedTest(name = "{0}")
    @MethodSource("lineEndingCases")
    void testOnALineThatFitsTheAccidentalsEndOnePaddingBeforeTheStaffEnd(LineEndingCase testCase) {
        var line = testCase.line();
        var lineWidthSs = line.getSong().getLineWidthSs().value();
        var placement = cautionaryOf(line).placeIn(LineLayouts.columnsOf(line), StaffFit.WITHIN_STAFF);

        assertThat(placement.accidentalsXSs() + placement.run().widthSs())
            .isCloseTo(lineWidthSs - EngravingConstants.KEY_SIGNATURE_PADDING_SS, within(TOLERANCE_SS));

        assertBarLinePlacement(testCase, placement);
    }

    /** The narrowest width at which the line fits is where the solve leaves the least room after the note. */
    @Test
    void testOnALineThatBarelyFitsTheCautionarysBarLineStandsAtLeastOneLineRestPastTheLastNote() {
        var song = narrowestSongToFit(
            fillerCount -> lineBeforeAnother(
                LineLayouts.withFillersInFront(List.of(crotchet(), crotchet()), fillerCount)).getSong(),
            0);
        var line = song.getLine(0);
        var lastNote = LineLayouts.lastElementOf(line);
        var layout = layOut(line);

        assertThat(layout.overflowsStaffWidth()).isFalse();
        assertThat(layout.cautionaryPlacement()).isInstanceOfSatisfying(
            CautionaryKeySignature.Placement.WithBarLine.class,
            placement -> assertThat(
                placement.barLineXSs() - layout.requireElementColumn(lastNote).getRightEdgeXSs())
                .isGreaterThanOrEqualTo(song.getLineRest().valueSs() - TOLERANCE_SS));
    }

    /**
     * On a line whose content already overflows the staff, the margin the other placement pins to
     * is behind the last element, so the cautionary starts one lead-in past the rightmost element
     * edge and extends the overflow instead.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("filledLineCases")
    void testPlacementOnAnOverflowingLineStartsOneLeadInPastTheContent(LineEndingCase testCase) {
        var line = testCase.line();
        var columns = LineLayouts.columnsOf(line);
        var lastColumn = columns.columns().getLast();
        lastColumn.setSpacedXSs(OVERFLOWING_COLUMN_X_SS);

        var placement = cautionaryOf(line).placeIn(columns, StaffFit.OVERFLOWS);

        assertThat(placement.accidentalsXSs() - lastColumn.getRightEdgeXSs())
            .as("the run starts one lead-in past the content rather than being pinned to the staff")
            .isCloseTo(testCase.leadInSs(line), within(TOLERANCE_SS));

        assertBarLinePlacement(testCase, placement);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nudgedPastTheLastElementCases")
    void testPlacementOnAnOverflowingLineStartsOneLeadInPastAnElementThatReachesFartherThanTheLast(
        LineEndingCase testCase) {

        var line = testCase.overfullLine();
        var layout = layOut(line);
        var nudgedElement = line.getElement(line.elementCount() - 2);
        var nudgedRightEdgeXSs = layout.requireElementColumn(nudgedElement).getRightEdgeXSs();
        var lastElement = LineLayouts.lastElementOf(line);

        assertThat(layout.overflowsStaffWidth()).isTrue();
        assertThat(nudgedRightEdgeXSs)
            .as("the element before the last reaches farther right than the last")
            .isGreaterThan(layout.requireElementColumn(lastElement).getRightEdgeXSs());

        var placement = assertNonNull(layout.cautionaryPlacement());

        assertThat(placement.accidentalsXSs() - nudgedRightEdgeXSs)
            .isCloseTo(testCase.leadInSs(line), within(TOLERANCE_SS));

        assertBarLinePlacement(testCase, placement);
    }

    @Test
    void testOnAnOverflowingLineTheBarLineLeavesAMelismaThatARestFollowsItsMinimumLength() {
        var line = overfullLineEndingIn(() -> List.of(
            StaffElementFactory.movedSideways(
                syllable(LineLayouts.LONG_SYLLABLE, SyllableEnd.MELISMA), NUDGE_PAST_THE_NEXT_ELEMENT_SS),
            StaffElementFactory.crotchetRest()));
        var layout = layOut(line);

        assertThat(layout.overflowsStaffWidth()).isTrue();
        assertThat(layout.cautionaryPlacement()).isInstanceOf(CautionaryKeySignature.Placement.WithBarLine.class);
        assertThat(layout.getLyricConnectors())
            .singleElement()
            .satisfies(extender -> assertThat(extender.extent().widthSs())
                .as("the length of the melisma in front of the barline")
                .isCloseTo(LyricMetrics.MIN_MELISMA_LENGTH_SS, within(TOLERANCE_SS)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.StaffElementFactory#barTypesBeforeTheSongsEnd")
    void testABarThatEndsALineWithRoomToSpareStandsOnePaddingBeforeTheAccidentals(ElementType barType) {
        var bar = StaffElementFactory.bar(barType);
        var layout = layOut(lineBeforeAnother(List.of(crotchet(), bar)));

        assertThat(layout.overflowsStaffWidth()).isFalse();
        assertThat(layout.cautionaryPlacement()).isInstanceOf(CautionaryKeySignature.Placement.AccidentalsOnly.class);
        assertThat(layout.cautionaryPlacement().accidentalsXSs() - layout.requireElementColumn(bar).getRightEdgeXSs())
            .isCloseTo(EngravingConstants.KEY_SIGNATURE_PADDING_SS, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.dom.StaffElementFactory#barTypesBeforeTheSongsEnd")
    void testABarThatANoteFollowsStandsWithTheMusicAndTheCautionaryDrawsItsOwn(ElementType barType) {
        var bar = StaffElementFactory.bar(barType);
        var layout = layOut(lineBeforeAnother(List.of(crotchet(), bar, crotchet())));
        var sameBarWithNoCautionary = StaffElementFactory.bar(barType);
        var layoutWithNoCautionary = layOut(
            lineBeforeAnother(List.of(crotchet(), sameBarWithNoCautionary, crotchet()), START_KEY));

        assertThat(layout.cautionaryPlacement()).isInstanceOf(CautionaryKeySignature.Placement.WithBarLine.class);
        assertThat(layout.getElementXSs(bar))
            .isCloseTo(layoutWithNoCautionary.getElementXSs(sameBarWithNoCautionary), within(TOLERANCE_SS));
    }

    /**
     * Asserts that {@code placement} is the variant the case owes, and that a barline the cautionary
     * draws for itself stands one padding ahead of the accidentals. That relation holds wherever
     * the run lands, so both placements are checked against it here rather than each stating it.
     */
    private static void assertBarLinePlacement(
        LineEndingCase testCase, CautionaryKeySignature.Placement placement) {

        assertThat(placement instanceof CautionaryKeySignature.Placement.WithBarLine)
            .as("a cautionary places a barline only when the line has none of its own")
            .isEqualTo(testCase.drawsBarLine());

        if (placement instanceof CautionaryKeySignature.Placement.WithBarLine withBarLine) {
            assertThat(placement.accidentalsXSs() - withBarLine.barLineXSs() - BarStroke.THIN.widthSs())
                .as("the accidentals stand one padding past that barline's ink")
                .isCloseTo(EngravingConstants.KEY_SIGNATURE_PADDING_SS, within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("noCautionaryCases")
    void testNoCautionaryWhereTheNextLineWarnsOfNothing(NoCautionaryCase testCase) {
        assertThat(CautionaryKeySignature.from(testCase.song().get().getLine(0))).isNull();
    }

    private static StaffElement nudgedCrotchet() {
        var note = crotchet();
        StaffElementFactory.movedSideways(note, NUDGE_PAST_THE_NEXT_ELEMENT_SS);

        return note;
    }

    /**
     * A line with so many fillers in front of {@code elements} that it overflows, and that a line in another
     * key follows.
     */
    private static Line overfullLineEndingIn(Supplier<List<StaffElement>> elements) {
        return overfullSong(
            fillerCount -> lineBeforeAnother(
                LineLayouts.withFillersInFront(elements.get(), fillerCount)).getSong(),
            0).getLine(0);
    }

    /** A line that holds {@code elements}, and that a line in another key follows. */
    private static Line lineBeforeAnother(List<? extends StaffElement> elements) {
        return lineBeforeAnother(elements, OTHER_KEY);
    }

    private static Line lineBeforeAnother(List<? extends StaffElement> elements, Key nextLineKey) {
        return buildSong(
            line -> {
                line.line().setKey(START_KEY);
                elements.forEach(line::append);
            },
            line -> {
                line.line().setKey(nextLineKey);
                line.append(crotchet());
            }).getLine(0);
    }

    /** A line that changes from {@link #START_KEY} to {@link #OTHER_KEY} behind a barline. */
    private static Line lineWithKeyChange(Key nextLineKey) {
        return lineBeforeAnother(
            List.of(
                crotchet(),
                StaffElementFactory.singleBarline(),
                StaffElementFactory.keyChange(OTHER_KEY),
                crotchet()),
            nextLineKey);
    }

    private static CautionaryKeySignature cautionaryOf(Line line) {
        return assertNonNull(CautionaryKeySignature.from(line));
    }
}
