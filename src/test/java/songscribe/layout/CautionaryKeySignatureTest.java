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
import java.util.Objects;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementType;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.engraving.BarStroke;
import songscribe.engraving.EngravingConstants;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.finalDoubleBarline;
import static songscribe.dom.StaffElementFactory.repeatRight;
import static songscribe.dom.StaffElementFactory.singleBarline;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.layOut;

/**
 * The geometry {@link CautionaryKeySignature} promises: how much room a line reserves for a
 * cautionary at its end, and where the parts of it then land. The bar that ends the music stands with
 * the accidentals, and a bar that a note follows stands with the music.
 * <p>
 * The two are asserted against each other rather than separately, because the failure this type
 * exists to prevent is the two drifting apart — a reservation the drawn glyphs do not fill, or
 * glyphs that spill past what was reserved.
 */
class CautionaryKeySignatureTest extends UnitTest {

    /** Where the last column of an overflowing line stands, past the staff width of every fixture. */
    private static final double OVERFLOWING_COLUMN_X_SS = 1000.0;

    /** Staff spaces within which two computed coordinates count as the same. */
    private static final double TOLERANCE_SS = 1e-9;

    /** The key a line leaves off in, for every case that draws a cautionary. */
    private static final Key PREVIOUS_KEY = Key.NO_ACCIDENTALS;

    /** The key the next line begins in, chosen to differ from {@link #PREVIOUS_KEY}. */
    private static final Key NEXT_KEY = Key.TWO_SHARPS;

    /**
     * One line ending, and what the cautionary after it owes.
     *
     * @param description  the case, as the test's display name
     * @param elements     makes the line's elements, at most one
     * @param drawsBarLine whether the cautionary is expected to draw a barline of its own
     */
    private record LineEndingCase(
        String description,
        Supplier<List<StaffElement>> elements,
        boolean drawsBarLine
    ) {

        Line line() {
            return lineOf(elements.get());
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
        return Stream.of(
            new LineEndingCase("a note owes the cautionary its own barline",
                () -> List.of(crotchet()), true),
            new LineEndingCase("a single barline is the one the cautionary stands behind",
                () -> List.of(singleBarline()), false),
            new LineEndingCase("a final double barline is one the cautionary stands behind",
                () -> List.of(finalDoubleBarline()), false),
            new LineEndingCase("a repeat is one the cautionary stands behind",
                () -> List.of(repeatRight()), false));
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
                () -> buildSong(line -> line.append(crotchet()), line -> line.append(crotchet()))));
    }

    /**
     * The reservation and the placement are two halves of one promise, so this reads the line's
     * last element back out of the reservation — the solver lands its ink at
     * {@code lineWidth - reservationSs()} — and measures the drawn parts from there.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("lineEndingCases")
    void testPlacementLeavesThePaddingEitherSideOfTheAccidentals(LineEndingCase testCase) {
        var line = testCase.line();
        var cautionary = cautionaryOf(line);
        var lineWidthSs = line.getSong().getLineWidthSs().value();
        var placement = cautionary.placeIn(columnsOf(line), StaffFit.WITHIN_STAFF);
        var accidentalsXSs = placement.accidentalsXSs();
        var lastElementInkEndSs = lineWidthSs - cautionary.reservationSs();

        assertThat(accidentalsXSs - lastElementInkEndSs)
            .isCloseTo(testCase.leadInSs(line), within(TOLERANCE_SS));
        assertThat(accidentalsXSs + placement.extent().widthSs())
            .isCloseTo(lineWidthSs - EngravingConstants.KEY_SIGNATURE_PADDING_SS, within(TOLERANCE_SS));

        assertBarLinePlacement(testCase, placement);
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
        var columns = columnsOf(line);
        var lastColumn = columns.columns().getLast();
        lastColumn.setXSs(OVERFLOWING_COLUMN_X_SS);

        var placement = cautionaryOf(line).placeIn(columns, StaffFit.OVERFLOWS);

        assertThat(placement.accidentalsXSs() - lastColumn.getRightEdgeXSs())
            .as("the run starts one lead-in past the content rather than being pinned to the staff")
            .isCloseTo(testCase.leadInSs(line), within(TOLERANCE_SS));

        assertBarLinePlacement(testCase, placement);
    }

    static Stream<ElementType> barTypes() {
        return Stream.of(ElementType.values()).filter(ElementType::isBar);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("barTypes")
    void testABarThatEndsALineWithRoomToSpareStandsOnePaddingBeforeTheAccidentals(ElementType barType) {
        var bar = barType.newInstance();
        var layout = layOut(lineOf(List.of(crotchet(), bar)));

        assertThat(layout.overflowsStaffWidth()).isFalse();
        assertThat(layout.cautionary()).isInstanceOf(CautionaryKeySignature.Placement.AccidentalsOnly.class);
        assertThat(layout.cautionary().accidentalsXSs() - layout.requireElementColumn(bar).getRightEdgeXSs())
            .isCloseTo(EngravingConstants.KEY_SIGNATURE_PADDING_SS, within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("barTypes")
    void testABarThatANoteFollowsStandsWithTheMusicAndTheCautionaryDrawsItsOwn(ElementType barType) {
        var bar = barType.newInstance();
        var layout = layOut(lineOf(List.of(crotchet(), bar, crotchet())));
        var sameBarWithNoCautionary = barType.newInstance();
        var layoutWithNoCautionary = layOut(
            lineOf(List.of(crotchet(), sameBarWithNoCautionary, crotchet()), PREVIOUS_KEY));

        assertThat(layout.cautionary()).isInstanceOf(CautionaryKeySignature.Placement.WithBarLine.class);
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

    /** A line that holds {@code elements}, and that a line in another key follows. */
    private static Line lineOf(List<? extends StaffElement> elements) {
        return lineOf(elements, NEXT_KEY);
    }

    private static Line lineOf(List<? extends StaffElement> elements, Key nextLineKey) {
        return buildSong(
            line -> {
                line.line().setKey(PREVIOUS_KEY);
                elements.forEach(line::append);
            },
            line -> {
                line.line().setKey(nextLineKey);
                line.append(crotchet());
            }).getLine(0);
    }

    private static CautionaryKeySignature cautionaryOf(Line line) {
        return Objects.requireNonNull(CautionaryKeySignature.from(line));
    }

    private static LineColumns columnsOf(Line line) {
        return new ElementColumnBuilder(LYRIC_MEASUREMENT).buildColumns(line);
    }
}
