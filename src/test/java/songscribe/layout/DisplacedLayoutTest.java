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
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.function.Supplier;
import java.util.stream.Collectors;
import java.util.stream.DoubleStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Articulation;
import songscribe.dom.ArticulationType;
import songscribe.dom.Attachment;
import songscribe.dom.Beam;
import songscribe.dom.BeamLevel;
import songscribe.dom.BeatChange;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.DynamicAttachment;
import songscribe.dom.ElementWrite;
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
import songscribe.dom.UserOffset;
import songscribe.util.SealedTypes;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static songscribe.NullGuards.assertNonNull;
import static songscribe.dom.SongFactory.EMPTY_LINE;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.compactSong;
import static songscribe.dom.SpanFactory.addInEdit;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.SpanFactory.endingOver;
import static songscribe.dom.SpanFactory.hairpinOver;
import static songscribe.dom.SpanFactory.trillOver;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.dom.TempoSongs.SLOWER_BPM;
import static songscribe.dom.TempoSongs.tempoChange;
import static songscribe.layout.LayoutEngine.displaced;
import static songscribe.layout.LineLayouts.LYRIC_MEASUREMENT;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;
import static songscribe.layout.LineLayouts.layOut;

class DisplacedLayoutTest extends UnitTest {

    /** Inside every span of the lines, each of which starts on the first element. */
    private static final int FIRST_MOVED_INDEX = 1;

    private static final double SHIFT_SS = 2.0;

    /** So far that a steep beam whose last note moves by it is almost level. */
    private static final double LEVELING_SHIFT_SS = 100.0;

    /** Leaves the melisma line cut by the syllable that moves. */
    private static final double SHORT_SYLLABLE_SHIFT_SS = 0.1;

    /** Leaves the melisma line whole. */
    private static final double LONG_SYLLABLE_SHIFT_SS = 30.0;

    private static final UserOffset USER_OFFSET = new UserOffset(new Ss(0.7), new Ss(-0.4));

    private static final int LAST_MELISMA_INDEX = 2;
    private static final int SYLLABLE_AFTER_MELISMA_INDEX = 3;

    private record MarkedLine(String description, Supplier<Line> line) {

        @Override
        public String toString() {
            return description;
        }
    }

    @FunctionalInterface
    private interface SpanBuilder {
        Span<?> over(Line line, ElementRange range);
    }

    /** The vertical place of a mark, the rise of a sloped one included. */
    private record VerticalPlace(double ySs, double heightSs, double riseSs) {

        static VerticalPlace of(DecorationLayout layout) {
            var riseSs = layout instanceof TupletGeometry.PlacedMark bracket
                ? bracket.boxTopYAtSs(bracket.xSs() + bracket.widthSs()) - bracket.ySs()
                : 0.0;

            return new VerticalPlace(layout.ySs(), layout.heightSs(), riseSs);
        }
    }

    /** A laid-out line with a beam that starts on its first note. */
    private record LaidOutBeam(LayoutResult committed, BeamLayout committedBeam, Beam beam) {

        static LaidOutBeam of(Line line) {
            var committed = layOut(line);
            var beam = line.spanRegistry().findBeamAt(0);

            assertThat(beam).as("the notes are beamed").isNotNull();

            return new LaidOutBeam(committed, committed.requireBeamLayout(beam), beam);
        }

        LayoutResult displacedLayout() {
            return displaced(committed, displacementOf(committed));
        }
    }

    /** Each holds one span mark over the whole line, and no pinned bar. */
    private static Stream<MarkedLine> linesWithASpanMark() {
        return Stream.of(
            new MarkedLine("a tuplet with a sloped bracket", () -> spannedLine(
                "0 -4 -8", (line, range) -> tripletOver(line, range, NoteValue.QUARTER))),
            new MarkedLine("a hairpin", () -> spannedLine(
                "N N N N", (line, range) -> hairpinOver(line, Hairpin.Kind.CRESCENDO, range))),
            new MarkedLine("a trill", () -> spannedLine("N N N N", (line, range) -> trillOver(line, range))),
            new MarkedLine("an ending", () -> spannedLine("N :| N N", (line, range) -> endingOver(line, range))));
    }

    private static MarkedLine lineWithAnEndingThatAPinnedBarCloses() {
        return new MarkedLine("an ending that a pinned bar closes", () -> spanMovedByTheUser(
            notatedLine("N :| N F"), (line, range) -> endingOver(line, range)));
    }

    private static Stream<MarkedLine> linesWithMarksOfElements() {
        return Stream.of(
            new MarkedLine("marks on notes that move and on one that does not", DisplacedLayoutTest::lineOfMarkedNotes),
            new MarkedLine("a tempo change", DisplacedLayoutTest::lineWithTempoChange));
    }

    private static Stream<MarkedLine> linesWithATie() {
        return Stream.of(
            new MarkedLine("a tie", () -> notatedLine("N ~ N N")),
            new MarkedLine("a bar that is pinned at the end of the staff", () -> notatedLine("N ~ N N F")));
    }

    private static Stream<MarkedLine> linesWithADecorationOrATie() {
        return Stream.of(
                linesWithASpanMark(),
                Stream.of(lineWithAnEndingThatAPinnedBarCloses()),
                linesWithMarksOfElements(),
                linesWithATie())
            .flatMap(Function.identity());
    }

    private static Stream<MarkedLine> markedLines() {
        return Stream.concat(
            linesWithADecorationOrATie(),
            Stream.of(
                new MarkedLine("a beam", DisplacedLayoutTest::beamedLine),
                new MarkedLine("a melisma", () -> LineLayouts.songWithMelisma().getLine(0))));
    }

    @Test
    void testTheMarkedLinesCoverEveryKindOfMarkThatLayoutMoves() {
        var kinds = markedLines()
            .flatMap(markedLine -> decorationsIn(layOut(markedLine.line().get())).keySet().stream())
            .<Class<?>>map(OffsetMark::getClass)
            .collect(Collectors.toSet());

        assertThat(kinds).containsExactlyInAnyOrderElementsOf(
            SealedTypes.leavesOf(OffsetMark.class).stream().filter(leaf -> leaf != Beam.class).toList());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markedLines")
    void testTheSongTempoMarkAndTheCreditsKeepTheirPlace(MarkedLine markedLine) {
        var line = markedLine.line().get();
        var committed = layOut(line);
        var committedMarks = committed.decorationLayouts();

        var displacedMarks = displaced(committed, displacementOf(committed)).decorationLayouts();

        assertSamePlace("the song's tempo mark", displacedMarks.songTempoMark(), committedMarks.songTempoMark());
        assertSamePlace("the credits", displacedMarks.attribution(), committedMarks.attribution());
    }

    /** Fails also when the committed layout has no such mark. */
    private static void assertSamePlace(
        String description, @Nullable DecorationLayout displaced, @Nullable DecorationLayout committed) {

        assertThat(committed).as("%s in the committed layout", description).isNotNull();
        assertThat(displaced).as("%s in the displaced layout", description).isNotNull();
        assertThat(displaced.inkRectSs()).as(description).isEqualTo(committed.inkRectSs());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markedLines")
    void testEachElementStandsItsShiftRightOfItsCommittedPlace(MarkedLine markedLine) {
        var line = markedLine.line().get();
        var committed = layOut(line);
        var displacement = displacementOf(committed);

        var displaced = displaced(committed, displacement);

        for (var i = 0; i < line.elementCount(); i++) {
            var element = line.getElement(i);

            assertThat(displaced.getElementXSs(element) - committed.getElementXSs(element))
                .as("the shift of element %d", i)
                .isCloseTo(displacement.shiftSsAt(i), within(TOLERANCE_SS));
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markedLines")
    void testTheLineKeepsItsHeights(MarkedLine markedLine) {
        var line = markedLine.line().get();
        var committed = layOut(line);

        var displaced = displaced(committed, displacementOf(committed));

        assertThat(displaced.aboveMidlineSs()).as("above the middle line").isEqualTo(committed.aboveMidlineSs());
        assertThat(displaced.belowMidlineSs()).as("below the middle line").isEqualTo(committed.belowMidlineSs());
        assertThat(displaced.lyricBaselineYSsInLine())
            .as("the lyric baseline")
            .isEqualTo(committed.lyricBaselineYSsInLine());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("linesWithADecorationOrATie")
    void testEachMarkKeepsItsVerticalPlace(MarkedLine markedLine) {
        var line = markedLine.line().get();
        var committed = layOut(line);
        var committedPlaces = verticalPlacesIn(committed);
        var committedTieBaselines = tieBaselinesIn(committed);

        assertThat(committedPlaces.size() + committedTieBaselines.size())
            .as("the vertical places and the tie baselines of the committed layout")
            .isPositive();

        var displaced = displaced(committed, displacementOf(committed));

        assertThat(verticalPlacesIn(displaced))
            .usingRecursiveComparison()
            .withEqualsForType((actual, expected) -> Math.abs(actual - expected) <= TOLERANCE_SS, Double.class)
            .isEqualTo(committedPlaces);
        assertThat(tieBaselinesIn(displaced)).isEqualTo(committedTieBaselines);
    }

    @Test
    void testABeamKeepsItsYAtItsTwoEnds() {
        var laidOut = LaidOutBeam.of(beamedLine());
        var committed = laidOut.committed();
        var committedBeam = laidOut.committedBeam();
        var beam = laidOut.beam();

        var direction = committedBeam.direction();
        var ends = BeamEnds.of(beam);
        var committedFootprint = ends.inkFootprint(direction, committed);
        var committedLeftYSs = committedBeam.outerEdgeYSs(BeamLevel.EIGHTH, committedFootprint.xSs());
        var committedRightYSs = committedBeam.outerEdgeYSs(BeamLevel.EIGHTH, committedFootprint.rightXSs());

        assertThat(committedRightYSs)
            .as("the beam slopes")
            .isNotCloseTo(committedLeftYSs, within(TOLERANCE_SS));

        var displaced = laidOut.displacedLayout();
        var displacedBeam = displaced.requireBeamLayout(beam);
        var displacedFootprint = ends.inkFootprint(direction, displaced);

        assertThat(displacedBeam.outerEdgeYSs(BeamLevel.EIGHTH, displacedFootprint.xSs()))
            .as("the left end")
            .isCloseTo(committedLeftYSs, within(TOLERANCE_SS));
        assertThat(displacedBeam.outerEdgeYSs(BeamLevel.EIGHTH, displacedFootprint.rightXSs()))
            .as("the right end")
            .isCloseTo(committedRightYSs, within(TOLERANCE_SS));
    }

    @Test
    void testABeamKeepsItsThickening() {
        var steep = LaidOutBeam.of(beamedPair(-4, 4));
        var level = LaidOutBeam.of(beamedPair(0, 0));
        var steepDepthSs = depthSs(steep.committedBeam());

        assertThat(steepDepthSs)
            .as("the steep beam is deeper than a level one")
            .isGreaterThan(depthSs(level.committedBeam()) + TOLERANCE_SS);

        var committed = steep.committed();
        var displaced = displaced(committed, displacementOf(committed, LEVELING_SHIFT_SS));

        assertThat(depthSs(displaced.requireBeamLayout(steep.beam())))
            .isCloseTo(steepDepthSs, within(TOLERANCE_SS));
    }

    private static Line beamedPair(int firstStaffPosition, int lastStaffPosition) {
        return beamedSong(List.of(quaver(firstStaffPosition, Stem.AUTO), quaver(lastStaffPosition, Stem.AUTO)))
            .getLine(0);
    }

    /** The depth of a beam is the same at every X. */
    private static double depthSs(BeamLayout beam) {
        return Math.abs(beam.innerEdgeYSs(BeamLevel.EIGHTH, 0) - beam.outerEdgeYSs(BeamLevel.EIGHTH, 0));
    }

    private static Stream<Arguments> linesWithDecorationsAndShifts() {
        return Stream.concat(linesWithASpanMark(), linesWithMarksOfElements()).flatMap(
            markedLine -> DoubleStream.of(0, SHIFT_SS).mapToObj(shiftSs -> arguments(markedLine, shiftSs)));
    }

    @ParameterizedTest(name = "{0}, shift {1}")
    @MethodSource("linesWithDecorationsAndShifts")
    void testAMarkMovesSidewaysByTheShiftOfItsElementsAndKeepsItsWidth(MarkedLine markedLine, double shiftSs) {
        var line = markedLine.line().get();
        var committed = layOut(line);
        var committedMarks = decorationsIn(committed);

        assertThat(committedMarks).as("the marks of the committed layout").isNotEmpty();

        var displaced = displaced(committed, committed.displacementFrom(0, shiftSs));

        assertThat(decorationsIn(displaced)).allSatisfy((mark, layout) -> {
            var committedLayout = committedMarks.get(mark);

            assertThat(committedLayout).isNotNull();
            assertThat(layout.xSs()).isCloseTo(committedLayout.xSs() + shiftSs, within(TOLERANCE_SS));
            assertThat(layout.widthSs()).isCloseTo(committedLayout.widthSs(), within(TOLERANCE_SS));
        });
    }

    /**
     * @param fromIndex    the first element that moves
     * @param leftShiftSs  how far the left edge of the mark moves right
     * @param rightShiftSs how far the right edge of the mark moves right
     */
    private record OneEndMovesCase(MarkedLine markedLine, int fromIndex, double leftShiftSs, double rightShiftSs) {

        @Override
        public String toString() {
            return markedLine.description();
        }
    }

    private static Stream<OneEndMovesCase> oneEndMovesCases() {
        return Stream.concat(
            linesWithASpanMark().map(
                markedLine -> new OneEndMovesCase(markedLine, FIRST_MOVED_INDEX, 0, SHIFT_SS)),
            Stream.of(new OneEndMovesCase(lineWithAnEndingThatAPinnedBarCloses(), 0, SHIFT_SS, 0)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("oneEndMovesCases")
    void testASpanMarkChangesItsWidthWhenOnlyOneOfItsEndsMoves(OneEndMovesCase testCase) {
        var line = testCase.markedLine().line().get();
        var committed = layOut(line);
        var committedMarks = decorationsIn(committed);

        assertThat(committedMarks.keySet()).as("the marks of the line").singleElement().isInstanceOf(Span.class);

        var displacement = committed.displacementFrom(testCase.fromIndex(), SHIFT_SS);
        var displacedMarks = decorationsIn(displaced(committed, displacement));
        var committedLayout = committedMarks.values().iterator().next();
        var layout = displacedMarks.values().iterator().next();

        assertThat(layout.xSs())
            .as("the left edge")
            .isCloseTo(committedLayout.xSs() + testCase.leftShiftSs(), within(TOLERANCE_SS));
        assertThat(layout.xSs() + layout.widthSs())
            .as("the right edge")
            .isCloseTo(
                committedLayout.xSs() + committedLayout.widthSs() + testCase.rightShiftSs(), within(TOLERANCE_SS));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("songscribe.layout.LineLayouts#linesClosedByABar")
    void testAPinnedBarAndItsAnnotationKeepTheirPlaceWhileTheNoteBeforeThemMoves(LineLayouts.ClosedLine closedLine) {
        var line = closedLine.fitting();
        var annotation = new AnnotationAttachment(Annotation.of("dolce"));
        line.getSong().withModification(
            () -> line.write(
                LineLayouts.lastElementOf(line),
                new ElementWrite.PutAttachment(annotation)
            ));
        var note = line.getElement(0);
        var bar = LineLayouts.lastElementOf(line);
        var committed = layOut(line);

        var displaced = displaced(committed, committed.displacementFrom(0, SHIFT_SS));

        assertThat(displaced.getElementXSs(note))
            .as("the note moves right")
            .isCloseTo(committed.getElementXSs(note) + SHIFT_SS, within(TOLERANCE_SS));
        assertThat(displaced.getElementXSs(bar)).as("the bar")
            .isEqualTo(committed.getElementXSs(bar));
        assertSamePlace(
            "the annotation of the bar",
            displaced.decorationLayouts().requireDecorationLayout(annotation),
            committed.decorationLayouts().requireDecorationLayout(annotation)
        );
    }

    @Test
    void testAMelismaLineStaysOneWordSpaceShortOfTheNextSyllableThatCutsIt() {
        var ends = MelismaEnds.afterTheNextSyllableMovesBy(SHORT_SYLLABLE_SHIFT_SS);
        var wordSpaceSs = LYRIC_MEASUREMENT.metrics().widths().spaceWidthSs();

        assertThat(ends.lineEndXSs())
            .isCloseTo(ends.nextSyllableLeftXSs() - wordSpaceSs, within(TOLERANCE_SS))
            .isLessThan(ends.noteheadRightXSs() - TOLERANCE_SS);
    }

    @Test
    void testAMelismaLineEndsAtItsLastNoteheadOnceTheNextSyllableNoLongerCutsIt() {
        var ends = MelismaEnds.afterTheNextSyllableMovesBy(LONG_SYLLABLE_SHIFT_SS);

        assertThat(ends.lineEndXSs()).isCloseTo(ends.noteheadRightXSs(), within(TOLERANCE_SS));
    }

    /**
     * Where a melisma line ends in a displaced layout, and what can end it.
     *
     * @param noteheadRightXSs the right edge of the last notehead of the melisma
     */
    private record MelismaEnds(double lineEndXSs, double noteheadRightXSs, double nextSyllableLeftXSs) {

        /** Fails unless the next syllable cuts the melisma line of the committed layout. */
        static MelismaEnds afterTheNextSyllableMovesBy(double shiftSs) {
            var line = LineLayouts.songWithMelisma().getLine(0);
            var committed = layOut(line);
            var lastNote = line.getElement(LAST_MELISMA_INDEX);
            var nextSyllable = line.getElement(SYLLABLE_AFTER_MELISMA_INDEX);

            assertThat(melismaEndXSs(committed))
                .as("the next syllable cuts the committed line")
                .isLessThan(committed.requireElementColumn(lastNote).getNoteheadRightEdgeXSs() - TOLERANCE_SS);

            var displaced = displaced(committed, committed.displacementFrom(SYLLABLE_AFTER_MELISMA_INDEX, shiftSs));

            return new MelismaEnds(
                melismaEndXSs(displaced),
                displaced.requireElementColumn(lastNote).getNoteheadRightEdgeXSs(),
                assertNonNull(displaced.getLyricBox(nextSyllable)).xSs());
        }
    }

    @Test
    void testAHairpinTipBesideADynamicBeforeItsAnchorStaysWithTheDynamic() {
        var song = buildSong(draft -> {
            var dynamicNote = crotchet();
            ElementWrite.writeDetached(dynamicNote, new ElementWrite.PutAttachment(
                new DynamicAttachment(DynamicAttachment.DynamicType.FORTE)));
            draft.append(dynamicNote);
            draft.append(crotchet());
            draft.append(crotchet());
        });
        var line = song.getLine(0);
        var afterTheDynamic = new ElementRange(FIRST_MOVED_INDEX, line.elementCount() - 1);
        var hairpin = addInEdit(song, () -> hairpinOver(line, Hairpin.Kind.CRESCENDO, afterTheDynamic));
        var committed = layOut(line);
        var committedLayout = committed.decorationLayouts().requirePlain(hairpin);

        assertThat(committedLayout.xSs())
            .as("the left tip stands beside the dynamic and not at its anchor")
            .isNotCloseTo(committed.getElementXSs(hairpin.getAnchorElement()), within(TOLERANCE_SS));

        var layout = displaced(committed, displacementOf(committed)).decorationLayouts().requirePlain(hairpin);

        assertThat(layout.xSs()).as("the left tip").isCloseTo(committedLayout.xSs(), within(TOLERANCE_SS));
        assertThat(layout.xSs() + layout.widthSs())
            .as("the right tip")
            .isCloseTo(committedLayout.xSs() + committedLayout.widthSs() + SHIFT_SS, within(TOLERANCE_SS));
    }

    /** Moves every element after the first, and leaves a pinned bar in place. */
    private static ColumnDisplacement displacementOf(LayoutResult committed) {
        return displacementOf(committed, SHIFT_SS);
    }

    private static ColumnDisplacement displacementOf(LayoutResult committed, double shiftSs) {
        return committed.displacementFrom(FIRST_MOVED_INDEX, shiftSs);
    }

    private static Map<OffsetMark, DecorationLayout> decorationsIn(LayoutResult layout) {
        var line = layout.lineColumns().line();
        var marks = new ArrayList<OffsetMark>(line.spanRegistry().findSpans(Span.class).stream()
            .filter(span -> !(span instanceof Beam))
            .toList());

        for (var element : line.getElements()) {
            marks.addAll(element.getAttachments());

            if (element instanceof NoteElement note) {
                marks.addAll(note.getArticulations());
            }
        }

        var decorationLayouts = layout.decorationLayouts();
        var decorations = new HashMap<OffsetMark, DecorationLayout>();

        for (var mark : marks) {
            decorations.put(mark, decorationLayouts.requireDecorationLayout(mark));
        }

        return decorations;
    }

    private static Map<OffsetMark, VerticalPlace> verticalPlacesIn(LayoutResult layout) {
        return decorationsIn(layout).entrySet().stream()
            .collect(Collectors.toMap(Map.Entry::getKey, entry -> VerticalPlace.of(entry.getValue())));
    }

    private static List<Double> tieBaselinesIn(LayoutResult layout) {
        return layout.tieLayouts().stream().map(tieLayout -> tieLayout.outerCurve().baseYSs()).toList();
    }

    private static double melismaEndXSs(LayoutResult layout) {
        var connectors = layout.getLyricConnectors();

        assertThat(connectors).as("the line holds one melisma line").hasSize(1);

        return connectors.getFirst().extent().rightXSs();
    }

    private static Line notatedLine(String notation) {
        return compactSong(Key.NO_ACCIDENTALS, notation).getLine(0);
    }

    private static Line beamedLine() {
        return beamedSong(List.of(quaver(4, Stem.AUTO), quaver(3, Stem.AUTO), quaver(2, Stem.AUTO))).getLine(0);
    }

    /** A line of {@code notation} with a span over all of it, which the user moved. */
    private static Line spannedLine(String notation, SpanBuilder builder) {
        return spanMovedByTheUser(compactSong(Key.NO_ACCIDENTALS, notation, EMPTY_LINE).getLine(0), builder);
    }

    /** {@code line}, with a span over all of it, which the user moved. */
    private static Line spanMovedByTheUser(Line line, SpanBuilder builder) {
        var span = addInEdit(line.getSong(), () -> builder.over(line, wholeRangeOf(line)));
        span.setUserOffset(USER_OFFSET);

        return line;
    }

    private static Line lineOfMarkedNotes() {
        return buildSong(draft -> {
            draft.append(markedNote());
            draft.append(markedNote());
            draft.append(crotchet());
        }).getLine(0);
    }

    /**
     * The tempo change is on the second note, because the first element of a song holds none, and on a
     * note of its own, because no note holds both a tempo change and a beat change.
     */
    private static Line lineWithTempoChange() {
        var note = crotchet();
        putMovedAttachment(note, tempoChange(BeatUnit.MINIM, SLOWER_BPM));

        return buildSong(draft -> {
            draft.append(crotchet());
            draft.append(note);
            draft.append(crotchet());
        }).getLine(0);
    }

    private static void putMovedAttachment(NoteElement note, Attachment attachment) {
        attachment.setUserOffset(USER_OFFSET);
        ElementWrite.writeDetached(note, new ElementWrite.PutAttachment(attachment));
    }

    /**
     * A note with an articulation of each type, and an attachment of each kind but a tempo change, which
     * the user moved.
     */
    private static NoteElement markedNote() {
        var note = crotchet();

        for (var type : ArticulationType.values()) {
            var articulation = new Articulation(type);
            articulation.setUserOffset(USER_OFFSET);
            ElementWrite.writeDetached(note, new ElementWrite.PutArticulation(articulation));
        }

        var attachments = List.of(
            new FermataAttachment(),
            new DynamicAttachment(DynamicAttachment.DynamicType.FORTE),
            new AnnotationAttachment(Annotation.of("dolce")),
            new BeatChangeAttachment(new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET)));

        for (var attachment : attachments) {
            putMovedAttachment(note, attachment);
        }

        return note;
    }
}
