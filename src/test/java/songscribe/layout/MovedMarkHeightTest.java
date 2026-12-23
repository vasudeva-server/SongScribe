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

package songscribe.layout;

import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Direction;
import songscribe.dom.ElementWrite;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.NoteValue;
import songscribe.dom.OffsetMark;
import songscribe.dom.Span;
import songscribe.dom.Ss;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.StoredLayout;
import songscribe.dom.UserOffset;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.atLayout;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.testLayout;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.SpanFactory.tripletOver;

/**
 * The height of a line reaches exactly its highest and its lowest mark where they are drawn, for
 * each kind of mark that can stand away from its natural place, by the hand of the user or by the
 * file. Only an annotation adds the room of the lint squiggle
 * to the painted bounds.
 */
class MovedMarkHeightTest extends UnitTest {

    /** Farther than any other content of the line reaches, on either side of the staff. */
    private static final double PAST_THE_LINE_SS = 40.0;

    /** Less than the gap between the mark and the content that it stands clear of. */
    private static final double TOWARD_THE_STAFF_SS = 0.1;

    private static final Offset<Double> TOLERANCE = within(0.0001);

    private static final String FOUR_NOTES = "N N N N";
    private static final String NOTES_AROUND_A_REPEAT = "N :| N N";

    /** The outer note above the staff gives the bracket its slope, because a tip inside the staff counts as the staff top. */
    private static final String ASCENDING_NOTES = "0 -4 -8";
    private static final String DESCENDING_NOTES = "-8 -4 0";

    private static final String EMPTY_LINE = "";

    /**
     * @param layOut        lays out the line with the mark where it stands, and answers the layout
     * @param layOutMovedBy moves the mark to the offset and lays out its line
     * @param placeIn       the mark's placement in a layout of its line
     */
    private record MovableMark(
        Supplier<LayoutResult> layOut,
        DoubleFunction<LayoutResult> layOutMovedBy,
        Function<LayoutResult, LayoutResult.DecorationLayout> placeIn
    ) {

        static MovableMark of(Line line, OffsetMark mark) {
            return new MovableMark(
                () -> LineLayouts.layOut(line),
                userYOffsetSs -> {
                    mark.setUserOffset(UserOffset.vertical(new Ss(userYOffsetSs)));

                    return LineLayouts.layOut(line);
                },
                result -> result.decorationLayouts().requireDecorationLayout(mark));
        }
    }

    /**
     * @param build a mark that is the highest content of its line until it moves
     */
    private record MarkCase(String description, Supplier<MovableMark> build) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<MarkCase> spanAndCreditsCases() {
        return Stream.of(
            new MarkCase("a hairpin", () -> spanOver(
                FOUR_NOTES, (line, range) -> hairpinOver(line, Hairpin.Kind.CRESCENDO, range))),
            new MarkCase("an ending", () -> spanOver(
                NOTES_AROUND_A_REPEAT, (line, range) -> endingOver(line, range))),
            new MarkCase("a trill", () -> spanOver(
                FOUR_NOTES, (line, range) -> trillOver(line, range))),
            new MarkCase("a tuplet whose bracket ascends", () -> tripletOf(ASCENDING_NOTES)),
            new MarkCase("a tuplet whose bracket descends", () -> tripletOf(DESCENDING_NOTES)),
            new MarkCase("the credits block", MovedMarkHeightTest::credits)
        );
    }

    private static Stream<MarkCase> markCases() {
        return Stream.concat(
            spanAndCreditsCases(), Stream.of(new MarkCase("an annotation", MovedMarkHeightTest::annotation)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testALineReachesExactlyItsHighestMarkThatHasNoOffset(MarkCase testCase) {
        var mark = testCase.build().get();

        var result = mark.layOut().get();

        assertThat(result.aboveMidlineSs()).isCloseTo(-inkTopSs(mark.placeIn().apply(result)), TOLERANCE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testALineReachesExactlyAMarkMovedPastItsTop(MarkCase testCase) {
        var mark = testCase.build().get();

        var result = mark.layOutMovedBy().apply(-PAST_THE_LINE_SS);

        assertThat(result.aboveMidlineSs()).isCloseTo(-inkTopSs(mark.placeIn().apply(result)), TOLERANCE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testALineReachesExactlyAMarkMovedPastItsBottom(MarkCase testCase) {
        var mark = testCase.build().get();

        var result = mark.layOutMovedBy().apply(PAST_THE_LINE_SS);

        assertThat(result.belowMidlineSs()).isCloseTo(inkBottomSs(mark.placeIn().apply(result)), TOLERANCE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testALineIsLessHighByTheDistanceItsHighestMarkMovesTowardTheStaff(MarkCase testCase) {
        var mark = testCase.build().get();
        var heightBeforeSs = mark.layOut().get().aboveMidlineSs();

        var heightAfterSs = mark.layOutMovedBy().apply(TOWARD_THE_STAFF_SS).aboveMidlineSs();

        assertThat(heightBeforeSs - heightAfterSs).isCloseTo(TOWARD_THE_STAFF_SS, TOLERANCE);
    }

    @Test
    void testThePaintedBoundsHoldTheSquiggleOfAnAnnotationMovedDownPastTheLyrics() {
        var annotation = annotation();

        var result = annotation.layOutMovedBy().apply(PAST_THE_LINE_SS);

        assertThat(result.paintBelowMidlineSs()).isGreaterThanOrEqualTo(
            inkBottomSs(annotation.placeIn().apply(result)) + AnnotationSquiggle.depthBelowBaselineSs()
                - TOLERANCE.value);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("spanAndCreditsCases")
    void testAMarkThatIsNoAnnotationAddsNoSquiggleRoom(MarkCase testCase) {
        var mark = testCase.build().get();

        var result = mark.layOutMovedBy().apply(PAST_THE_LINE_SS);

        assertThat(result.paintBelowMidlineSs()).isCloseTo(result.belowMidlineSs(), TOLERANCE);
    }

    @ParameterizedTest
    @MethodSource("slopingNotes")
    void testTheTupletFixturesHaveASlopingBracket(String notation) {
        var tuplet = tripletOf(notation);

        var placed = tuplet.placeIn().apply(tuplet.layOut().get());

        assertThat(placed).isInstanceOfSatisfying(
            LayoutResult.DecorationLayout.Sloped.class, sloped -> assertThat(sloped.dySs()).isNotZero());
    }

    private static Stream<String> slopingNotes() {
        return Stream.of(ASCENDING_NOTES, DESCENDING_NOTES);
    }

    @FunctionalInterface
    private interface SpanBuilder {
        Span<?> over(Line line, ElementRange range);
    }

    private static MovableMark spanOver(String notation, SpanBuilder builder) {
        var line = lineAfterTheFirst(notation);
        var wholeLine = new ElementRange(0, line.elementCount() - 1);
        var span = addInEdit(line.getSong(), () -> builder.over(line, wholeLine));

        return MovableMark.of(line, span);
    }

    private static MovableMark tripletOf(String notation) {
        return spanOver(notation, (line, range) -> tripletOver(line, range, NoteValue.QUARTER));
    }

    private static MovableMark annotation() {
        var line = lineAfterTheFirst(FOUR_NOTES);
        var attachment = new AnnotationAttachment(
            Annotation.of("dolce", Annotation.Alignment.LEFT, Direction.UP));
        line.getSong().withModification(() -> line.write(line.getElement(0), new ElementWrite.PutAttachment(attachment)));

        return MovableMark.of(line, attachment);
    }

    private static MovableMark credits() {
        DoubleFunction<LayoutResult> layOutMovedBy = userYOffsetSs -> {
            var layout = testLayout();
            var movedLayout = new StoredLayout(layout.lineWidth(), layout.lineRest(), new Ss(userYOffsetSs));
            var song = atLayout(movedLayout, () -> compactSong(Key.NO_ACCIDENTALS, FOUR_NOTES, EMPTY_LINE));

            return LineLayouts.layOut(song.getLine(0));
        };

        return new MovableMark(() -> layOutMovedBy.apply(testLayout().attributionUserYOffsetSs().value()), layOutMovedBy,
            result -> {
                var credits = result.decorationLayouts().attribution();
                assertThat(credits).isNotNull();

                return credits;
            });
    }

    /** The first line of a song also holds the tempo mark and the credits, which stand above every other mark. */
    private static Line lineAfterTheFirst(String notation) {
        return compactSong(Key.NO_ACCIDENTALS, FOUR_NOTES, notation, EMPTY_LINE).getLine(1);
    }

    private static double inkTopSs(LayoutResult.DecorationLayout placed) {
        return switch (placed) {
            case LayoutResult.DecorationLayout.Sloped sloped -> Math.min(leftEndYSs(sloped), rightEndYSs(sloped));
            case LayoutResult.DecorationLayout.Volta volta -> volta.ySs();
            case LayoutResult.DecorationLayout.Plain plain -> plain.ySs();
            case LayoutResult.DecorationLayout.Typeset<?> typeset -> typeset.ySs();
        };
    }

    private static double inkBottomSs(LayoutResult.DecorationLayout placed) {
        var lowestTopSs = placed instanceof LayoutResult.DecorationLayout.Sloped sloped
            ? Math.max(leftEndYSs(sloped), rightEndYSs(sloped))
            : placed.ySs();

        return lowestTopSs + placed.heightSs();
    }

    private static double leftEndYSs(LayoutResult.DecorationLayout.Sloped sloped) {
        return sloped.topYAtSs(sloped.xSs());
    }

    private static double rightEndYSs(LayoutResult.DecorationLayout.Sloped sloped) {
        return sloped.topYAtSs(sloped.xSs() + sloped.widthSs());
    }
}
