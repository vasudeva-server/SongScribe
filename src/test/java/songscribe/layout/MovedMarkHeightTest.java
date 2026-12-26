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

import java.util.List;
import java.util.function.DoubleFunction;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Attachment;
import songscribe.dom.Beam;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.Direction;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.ElementWrite;
import songscribe.dom.Ending;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.NoteValue;
import songscribe.dom.OffsetMark;
import songscribe.dom.Span;
import songscribe.dom.Ss;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.StoredLayout;
import songscribe.dom.Tempo;
import songscribe.dom.TempoChangeAttachment;
import songscribe.dom.TempoMarking;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.dom.UserOffset;
import songscribe.util.SealedTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.atLayout;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SongFactory.testLayout;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamOver;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.quaver;

/**
 * The height of a line reaches exactly a mark that is moved past its other content, for each kind of
 * {@link OffsetMark} that layout moves and for the credits block. It also reaches exactly a mark
 * that is the highest content of its line before it moves, and is less high by the distance that
 * such a mark moves toward the staff, for each of those kinds. Only an annotation adds the room of the lint squiggle to the painted bounds.
 */
class MovedMarkHeightTest extends UnitTest {

    /** Farther than any other content of the line reaches, on either side of the staff. */
    private static final double PAST_THE_LINE_SS = 40.0;

    /** Less than the gap between the mark and the content that it stands clear of. */
    private static final double TOWARD_THE_STAFF_SS = 0.1;

    private static final Offset<Double> TOLERANCE = within(LineLayouts.TOLERANCE_SS);

    private static final String FOUR_NOTES = "N N N N";
    private static final String NOTES_AROUND_A_REPEAT = "N :| N N";

    /** The outer note above the staff gives the bracket its slope, because a tip inside the staff counts as the staff top. */
    private static final String ASCENDING_NOTES = "0 -4 -8";
    private static final String DESCENDING_NOTES = "-8 -4 0";

    /** High enough that the stem tips of all three notes, which point up, are above the staff. */
    private static final List<Integer> ASCENDING_POSITIONS = List.of(0, -2, -4);
    private static final List<Integer> DESCENDING_POSITIONS = ASCENDING_POSITIONS.reversed();

    /** Their stems point up, so an articulation stands below them. */
    private static final String LOW_NOTES = "4 4 4 4";

    /** Their stems point down, so an articulation stands above them, outside the staff. */
    private static final String HIGH_NOTES = "-6 -6 -6 -6";

    private static final String EMPTY_LINE = "";

    /**
     * @param layOut        lays out the line with the mark where it stands, and answers the layout
     * @param layOutMovedBy moves the mark to the offset and lays out its line
     * @param placeIn       the mark's placement in a layout of its line
     */
    private record MovableMark(
        Supplier<LayoutResult> layOut,
        DoubleFunction<LayoutResult> layOutMovedBy,
        Function<LayoutResult, DecorationLayout> placeIn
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
     * @param kind {@code null} for the credits block, which is no {@link OffsetMark}
     */
    private record MarkCase(
        String description,
        @Nullable Class<? extends OffsetMark> kind,
        Supplier<MovableMark> build
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<MarkCase> markCases() {
        return Stream.concat(markCasesWithoutArticulations(), articulationCases(LOW_NOTES));
    }

    /** Each mark is the highest content of its line until it moves. */
    private static Stream<MarkCase> highestMarkCases() {
        return Stream.concat(markCasesWithoutArticulations(), articulationCases(HIGH_NOTES));
    }

    private static Stream<MarkCase> markCasesWithoutArticulations() {
        return Stream.of(spanCases(), attachmentCases(), creditsCases()).flatMap(Function.identity());
    }

    private static Stream<MarkCase> markCasesWithoutAnnotation() {
        return markCases().filter(testCase -> testCase.kind() != AnnotationAttachment.class);
    }

    private static Stream<MarkCase> spanCases() {
        return Stream.of(
            new MarkCase("a hairpin", Hairpin.class, () -> spanOver(
                FOUR_NOTES, (line, range) -> hairpinOver(line, Hairpin.Kind.CRESCENDO, range))),
            new MarkCase("an ending", Ending.class, () -> spanOver(
                NOTES_AROUND_A_REPEAT, (line, range) -> endingOver(line, range))),
            new MarkCase("a trill", Trill.class, () -> spanOver(
                FOUR_NOTES, (line, range) -> trillOver(line, range))),
            new MarkCase("a tuplet whose bracket ascends", Tuplet.class, () -> bracketedTriplet(ASCENDING_NOTES)),
            new MarkCase("a tuplet whose bracket descends", Tuplet.class, () -> bracketedTriplet(DESCENDING_NOTES)),
            new MarkCase(
                "a beamed tuplet that ascends", Tuplet.class, () -> beamedTriplet(ASCENDING_POSITIONS)),
            new MarkCase(
                "a beamed tuplet that descends", Tuplet.class, () -> beamedTriplet(DESCENDING_POSITIONS))
        );
    }

    private static Stream<MarkCase> attachmentCases() {
        return Stream.of(
            new MarkCase("a dynamic", DynamicAttachment.class, () -> attached(
                new DynamicAttachment(DynamicAttachment.DynamicType.FORTE))),
            new MarkCase("a fermata", FermataAttachment.class, () -> attached(new FermataAttachment())),
            new MarkCase("a tempo change", TempoChangeAttachment.class, () -> attached(
                new TempoChangeAttachment(new Tempo(
                    BeatUnit.MINIM, Tempo.DEFAULT.beatsPerMinute(), new TempoMarking.Metronome("Slow"))))),
            new MarkCase("a beat change", BeatChangeAttachment.class, () -> attached(
                new BeatChangeAttachment(new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET)))),
            new MarkCase("an annotation", AnnotationAttachment.class, MovedMarkHeightTest::annotation)
        );
    }

    private static Stream<MarkCase> articulationCases(String notation) {
        return Stream.of(ArticulationType.values()).map(type -> new MarkCase(
            "the articulation " + type, Articulation.class, () -> articulated(notation, type)));
    }

    private static Stream<MarkCase> creditsCases() {
        return Stream.of(new MarkCase("the credits block", null, MovedMarkHeightTest::credits));
    }

    @Test
    void testTheCasesCoverEveryKindOfMarkThatLayoutMoves() {
        var kinds = markCases()
            .<Class<?>>flatMap(testCase -> Stream.ofNullable(testCase.kind()))
            .collect(Collectors.toSet());

        assertThat(kinds).containsExactlyInAnyOrderElementsOf(
            SealedTypes.leavesOf(OffsetMark.class).stream().filter(leaf -> leaf != Beam.class).toList());
    }

    @Test
    void testTheCasesCoverEveryStyleOfTuplet() {
        var styles = spanCases()
            .map(testCase -> testCase.build().get())
            .map(mark -> mark.placeIn().apply(mark.layOut().get()))
            .flatMap(placed -> placed instanceof TupletGeometry.BracketFrame frame
                ? Stream.of(frame.style())
                : Stream.empty())
            .collect(Collectors.toSet());

        assertThat(styles).containsExactlyInAnyOrder(TupletGeometry.Style.values());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("highestMarkCases")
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
    @MethodSource("highestMarkCases")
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
    @MethodSource("markCasesWithoutAnnotation")
    void testAMarkThatIsNoAnnotationAddsNoSquiggleRoom(MarkCase testCase) {
        var mark = testCase.build().get();

        var result = mark.layOutMovedBy().apply(PAST_THE_LINE_SS);

        assertThat(result.paintBelowMidlineSs()).isCloseTo(result.belowMidlineSs(), TOLERANCE);
    }

    @FunctionalInterface
    private interface SpanBuilder {
        Span<?> over(Line line, ElementRange range);
    }

    private static MovableMark spanOver(String notation, SpanBuilder builder) {
        return spanOver(lineAfterTheFirst(notation), builder);
    }

    private static MovableMark spanOver(Line line, SpanBuilder builder) {
        var wholeLine = new ElementRange(0, line.elementCount() - 1);
        var span = addInEdit(line.getSong(), () -> builder.over(line, wholeLine));

        return MovableMark.of(line, span);
    }

    private static MovableMark bracketedTriplet(String notation) {
        var mark = spanOver(notation, (line, range) -> tripletOver(line, range, NoteValue.QUARTER));

        return slopedIn(TupletGeometry.Style.BRACKETED, mark);
    }

    /** Quavers under one beam, whose stems point up. */
    private static MovableMark beamedTriplet(List<Integer> staffPositions) {
        var line = buildSong(
            draft -> draft.append(crotchet()),
            draft -> staffPositions.forEach(
                position -> draft.append(quaver(position, new Stem.Forced(Direction.UP)))),
            draft -> {}).getLine(1);

        spanOver(line, (beamedLine, range) -> beamOver(beamedLine, range));

        var mark = spanOver(line, (beamedLine, range) -> tripletOver(beamedLine, range, NoteValue.EIGHTH));

        return slopedIn(TupletGeometry.Style.NUMBER_ONLY, mark);
    }

    /** {@code mark}, failing where it is placed unless it is a tuplet of {@code style} that slopes. */
    private static MovableMark slopedIn(TupletGeometry.Style style, MovableMark mark) {
        return new MovableMark(mark.layOut(), mark.layOutMovedBy(), result -> {
            var placed = mark.placeIn().apply(result);
            var reason = "the fixture reaches the case only if the tuplet slopes";
            assertThat(placed).as(reason).isInstanceOfSatisfying(
                TupletGeometry.BracketFrame.class,
                bracket -> {
                    assertThat(bracket.style()).isEqualTo(style);
                    assertThat(leftEndYSs(bracket)).as(reason).isNotEqualTo(rightEndYSs(bracket));
                });

            return placed;
        });
    }

    private static MovableMark annotation() {
        return attached(new AnnotationAttachment(
            Annotation.of("dolce", Annotation.Alignment.LEFT, Direction.UP)));
    }

    private static MovableMark attached(Attachment attachment) {
        return onFirstNoteOf(FOUR_NOTES, attachment, new ElementWrite.PutAttachment(attachment));
    }

    private static MovableMark articulated(String notation, ArticulationType type) {
        var articulation = new Articulation(type);

        return onFirstNoteOf(notation,articulation, new ElementWrite.PutArticulation(articulation));
    }

    /**
     * @param addMark gives {@code mark} to a note
     */
    private static MovableMark onFirstNoteOf(
        String notation, OffsetMark mark, ElementWrite<? super NoteElement> addMark) {

        var line = lineAfterTheFirst(notation);
        var note = (NoteElement) line.getElement(0);
        line.getSong().withModification(() -> line.write(note, addMark));

        return MovableMark.of(line, mark);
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

    private static double inkTopSs(DecorationLayout placed) {
        return switch (placed) {
            case TupletGeometry.BracketFrame bracket -> Math.min(leftEndYSs(bracket), rightEndYSs(bracket));
            case DecorationLayout.Volta volta -> volta.ySs();
            case DecorationLayout.Plain plain -> plain.ySs();
            case DecorationLayout.Typeset<?> typeset -> typeset.ySs();
        };
    }

    private static double inkBottomSs(DecorationLayout placed) {
        var lowestTopSs = placed instanceof TupletGeometry.BracketFrame bracket
            ? Math.max(leftEndYSs(bracket), rightEndYSs(bracket))
            : placed.ySs();

        return lowestTopSs + placed.heightSs();
    }

    private static double leftEndYSs(TupletGeometry.BracketFrame bracket) {
        return bracket.boxTopYAtSs(bracket.reservedFootprint().xSs());
    }

    private static double rightEndYSs(TupletGeometry.BracketFrame bracket) {
        return bracket.boxTopYAtSs(bracket.reservedFootprint().rightXSs());
    }
}
