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
import java.util.Map;
import java.util.Set;
import java.util.function.IntFunction;
import java.util.function.Supplier;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.LineRest;
import songscribe.dom.Lyric;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SpanFactory;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.SyllableEnd;
import songscribe.engraving.LyricMetrics;
import songscribe.shape.WaveRow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.LyricNotes.carrier;
import static songscribe.dom.LyricNotes.pairedGrace;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.LyricNotes.text;
import static songscribe.dom.LyricNotes.withLyric;
import static songscribe.dom.SongFactory.atLineRest;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.gliding;
import static songscribe.dom.StaffElementFactory.graceQuaver;
import static songscribe.dom.StaffElementFactory.movedSideways;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * Where {@link HorizontalNudges} puts the moved notes of a line that a beam, a tie, a melisma or a
 * glissando links to another note, on the line or on the next one.
 */
class HorizontalNudgesTest extends UnitTest {

    /** Farther than a test line is wide, so a note moved by it passes every other note and the end of the line. */
    private static final double CROSSING_NUDGE_SS = 100.0;

    /** Small enough that two notes moved toward each other by it keep the gap that spacing left them. */
    private static final double SMALL_NUDGE_SS = 0.05;

    /** How many times as far as the second of two notes that move toward each other the first one moves. */
    private static final double UNEQUAL_NUDGE_RATIO = 3.0;

    /** Several times the room that spacing leaves a tie at the end of a line that overflows. */
    private static final double BROKEN_TIE_NUDGE_SS = 5.0;

    /** On the middle line, whose pitch {@link #NEXT_KEY} does not alter, so the tie joins one pitch. */
    private static final int TIED_STAFF_POSITION = 0;

    private static final Key FIRST_KEY = Key.NO_ACCIDENTALS;

    /** The key of a second line that makes the first line end in a cautionary. */
    private static final Key NEXT_KEY = Key.TWO_SHARPS;

    private static final int LAST_NOTE_INDEX = 2;

    /** What links each of three notes to the next. */
    private enum Links {
        BEAM {
            @Override
            void join(Song song, List<NoteElement> notes) {
                addBeam(song, new ElementRange(0, LAST_NOTE_INDEX));
            }
        },
        TIES {
            @Override
            void join(Song song, List<NoteElement> notes) {
                addTie(song, notes.get(0));
                addTie(song, notes.get(1));
            }
        },
        BEAM_THEN_TIE {
            @Override
            void join(Song song, List<NoteElement> notes) {
                addBeam(song, new ElementRange(0, 1));
                addTie(song, notes.get(1));
            }
        };

        abstract void join(Song song, List<NoteElement> notes);

        private static void addBeam(Song song, ElementRange range) {
            SpanFactory.addInEdit(song, () -> SpanFactory.beamOver(song.getLine(0), range));
        }
    }

    /**
     * @param nudgesSs         the stored offset of each of the three notes
     * @param limitedIndices   the notes whose offsets carry them too close to a neighbor
     * @param closedGapIndices each note whose gap to the note after it those offsets close
     */
    private record NudgeCase(
        String description, List<Double> nudgesSs, Set<Integer> limitedIndices, Set<Integer> closedGapIndices) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static List<NudgeCase> nudgeCases() {
        return List.of(
            new NudgeCase("the middle note moved a little",
                List.of(0.0, SMALL_NUDGE_SS, 0.0), Set.of(), Set.of()),
            new NudgeCase("the middle and last notes moved a little toward each other",
                List.of(0.0, SMALL_NUDGE_SS, -SMALL_NUDGE_SS), Set.of(), Set.of()),
            new NudgeCase("the middle note moved past the last",
                List.of(0.0, CROSSING_NUDGE_SS, 0.0), Set.of(1), Set.of(1)),
            new NudgeCase("the last note moved past the others",
                List.of(0.0, 0.0, -CROSSING_NUDGE_SS), Set.of(2), Set.of(1)),
            new NudgeCase("the first note moved past a middle note moved a little right",
                List.of(CROSSING_NUDGE_SS, SMALL_NUDGE_SS, 0.0), Set.of(0), Set.of(0)),
            new NudgeCase("the first and last notes moved past each other",
                List.of(CROSSING_NUDGE_SS, 0.0, -CROSSING_NUDGE_SS), Set.of(0, 2), Set.of(0, 1)),
            new NudgeCase("every note but the last moved right",
                List.of(CROSSING_NUDGE_SS, CROSSING_NUDGE_SS, 0.0), Set.of(0, 1), Set.of(0, 1)),
            new NudgeCase("every note but the first moved left",
                List.of(0.0, -CROSSING_NUDGE_SS, -CROSSING_NUDGE_SS), Set.of(1, 2), Set.of(0, 1))
        );
    }

    private static Stream<Arguments> linkedNudgeCases() {
        return Stream.of(Links.values())
            .flatMap(links -> nudgeCases().stream().map(nudgeCase -> Arguments.of(links, nudgeCase)));
    }

    @ParameterizedTest(name = "{0}: {1}")
    @MethodSource("linkedNudgeCases")
    void testALinkedNoteMovesByItsWholeOffsetOrStopsAtTheMinimumGap(Links links, NudgeCase testCase) {
        var nudgesSs = testCase.nudgesSs();
        var spaced = LaidOutNotes.unmoved(links);
        var nudged = LaidOutNotes.of(links, nudgesSs);

        for (var i = 0; i < nudgesSs.size(); i++) {
            if (!testCase.limitedIndices().contains(i)) {
                assertThat(nudged.movedSs(spaced, i))
                    .as("how far note %d moved", i)
                    .isCloseTo(nudgesSs.get(i), within(TOLERANCE_SS));
            }
        }

        testCase.closedGapIndices().forEach(nudged::assertMinimumGapAfter);
        nudged.assertEveryTieIsDrawn();
    }

    @ParameterizedTest
    @EnumSource(Links.class)
    void testTwoNotesMovedPastEachOtherShareTheRoomInTheRatioOfTheirOffsets(Links links) {
        var spaced = LaidOutNotes.unmoved(links);
        var nudged = LaidOutNotes.of(
            links, List.of(0.0, UNEQUAL_NUDGE_RATIO * CROSSING_NUDGE_SS, -CROSSING_NUDGE_SS));
        var movedRightSs = nudged.movedSs(spaced, 1);
        var movedLeftSs = -nudged.movedSs(spaced, LAST_NOTE_INDEX);

        assertThat(movedLeftSs).as("how far left the last note moved").isGreaterThan(TOLERANCE_SS);
        assertThat(movedRightSs)
            .as("how far right the middle note moved")
            .isCloseTo(UNEQUAL_NUDGE_RATIO * movedLeftSs, within(TOLERANCE_SS));
        nudged.assertMinimumGapAfter(1);
        nudged.assertEveryTieIsDrawn();
    }

    /** The stored offsets of the note that a broken tie starts on, and of the note that it ends on. */
    private record BrokenTieNudges(double anchorSs, double endSs) {}

    /** @param lineIndex the line that draws the half */
    private record BrokenTieCase(String description, int lineIndex, BrokenTieNudges nudges) {}

    private static Stream<BrokenTieCase> brokenTieCases() {
        return Stream.of(
            new BrokenTieCase("the half that leaves a line", 0, new BrokenTieNudges(CROSSING_NUDGE_SS, 0.0)),
            new BrokenTieCase("the half that enters a line", 1, new BrokenTieNudges(0.0, -CROSSING_NUDGE_SS))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("brokenTieCases")
    void testANoteMovedFarTowardTheLineBreakLeavesItsTieTheMinimumWidth(BrokenTieCase testCase) {
        var song = songWithBrokenTie(testCase.nudges(), NEXT_KEY, 0);

        var result = LineLayouts.layOut(song.getLine(testCase.lineIndex()));

        assertThat(result.overflowsStaffWidth()).as("the line overflows").isFalse();
        assertThat(onlyTieWidthSs(result))
            .as("the width of the tie")
            .isCloseTo(TieLayout.MIN_HALF_WIDTH_SS, within(TOLERANCE_SS));
    }

    @Test
    void testANoteTiedToTheNextLineMovesAllItsOffsetWhereTheBarLineBeforeTheCautionaryMovesWithIt() {
        var spaced = layOutOverfullLineWithBrokenTie(0.0, NEXT_KEY);
        var nudged = layOutOverfullLineWithBrokenTie(BROKEN_TIE_NUDGE_SS, NEXT_KEY);

        assertThat(nudged.overflowsStaffWidth()).as("the line overflows").isTrue();
        assertThat(lastColumnXSs(nudged))
            .as("the note")
            .isCloseTo(lastColumnXSs(spaced) + BROKEN_TIE_NUDGE_SS, within(TOLERANCE_SS));
        assertThat(onlyTieWidthSs(nudged))
            .as("the width of the tie")
            .isGreaterThanOrEqualTo(TieLayout.MIN_HALF_WIDTH_SS);
    }

    @Test
    void testANoteThatSpacingPutsPastTheLimitOfItsTieStaysWhereSpacingPutIt() {
        var spaced = layOutOverfullLineWithBrokenTie(0.0, FIRST_KEY);
        var nudged = layOutOverfullLineWithBrokenTie(BROKEN_TIE_NUDGE_SS, FIRST_KEY);

        assertThat(nudged.cautionaryPlacement()).as("the cautionary").isNull();
        assertThat(nudged.overflowsStaffWidth()).as("the line overflows").isTrue();
        assertThat(lastColumnXSs(nudged)).as("the note").isEqualTo(lastColumnXSs(spaced));
    }

    private static NoteElement heldSyllable() {
        return syllable(LineLayouts.SHORT_SYLLABLE, SyllableEnd.MELISMA);
    }

    private static NoteElement nextSyllable() {
        return syllable(LineLayouts.SHORT_SYLLABLE, SyllableEnd.WORD_END);
    }

    private static NoteElement pairedGraceSyllable(SyllableEnd end) {
        return pairedGrace(new Lyric.Syllable(text(LineLayouts.SHORT_SYLLABLE), end));
    }

    /** The one line of a song, laid out with the offsets of {@code nudgesSs}, by the index of the note. */
    private static LayoutResult layOutMoved(
        Supplier<List<StaffElement>> elements, Map<Integer, Double> nudgesSs) {

        return layOutMoved(elements, nudgesSs, LineLayouts.LYRIC_MEASUREMENT);
    }

    private static LayoutResult layOutMoved(
        Supplier<List<StaffElement>> elements, Map<Integer, Double> nudgesSs, LyricMeasurement lyricMeasurement) {

        return LineLayouts.layOut(songOfLines(moved(elements, nudgesSs)).getLine(0), lyricMeasurement);
    }

    /** As {@link #layOutMoved}, with so many fillers at the end of the line that it overflows. */
    private static LayoutResult layOutMovedOnAnOverfullLine(
        Supplier<List<StaffElement>> elements, Map<Integer, Double> nudgesSs) {

        return layOutOverfull(
            fillerCount -> songOfLines(LineLayouts.withFillersBehind(moved(elements, nudgesSs), fillerCount)));
    }

    /** The first line of the song that {@code songWithFillers} builds, with so many fillers that it overflows. */
    private static LayoutResult layOutOverfull(IntFunction<Song> songWithFillers) {
        return LineLayouts.layOut(LineLayouts.overfullSong(songWithFillers, 0).getLine(0));
    }

    private static List<StaffElement> moved(Supplier<List<StaffElement>> elements, Map<Integer, Double> nudgesSs) {
        var made = elements.get();
        nudgesSs.forEach((index, nudgeSs) -> movedSideways(made.get(index), nudgeSs));

        return made;
    }

    private static double xSs(LayoutResult layout, int index) {
        return layout.lineColumns().columns().get(index).getXSs();
    }

    private static double movedSs(LayoutResult spaced, LayoutResult nudged, int index) {
        return xSs(nudged, index) - xSs(spaced, index);
    }

    private static double distanceAfterSs(LayoutResult layout, int index) {
        return xSs(layout, index + 1) - xSs(layout, index);
    }

    private static double inkGapDistanceAfterSs(LayoutResult layout, int index) {
        var columns = layout.lineColumns().columns();

        return columns.get(index).touchingDistanceToSs(columns.get(index + 1)) + GapKind.NORMAL.minimumInkGapSs();
    }

    private static double onlyMelismaLengthSs(LayoutResult layout) {
        var extenders = layout.getLyricConnectors().stream()
            .filter(connector -> connector.kind() == LyricConnectorLayout.Kind.EXTENDER)
            .toList();

        assertThat(extenders).as("the melisma lines").hasSize(1);

        var extender = extenders.getFirst();

        return extender.extent().widthSs();
    }

    /**
     * Offsets on the first two notes of a line.
     *
     * @param nudgesSs by the index of the note
     */
    private record PairNudgeCase(String description, Map<Integer, Double> nudgesSs) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<PairNudgeCase> pairNudgeCases() {
        return Stream.of(
            new PairNudgeCase("the first note moved right", Map.of(0, CROSSING_NUDGE_SS)),
            new PairNudgeCase("the second note moved left", Map.of(1, -CROSSING_NUDGE_SS)),
            new PairNudgeCase("both moved toward each other",
                Map.of(0, CROSSING_NUDGE_SS, 1, -CROSSING_NUDGE_SS)));
    }

    /**
     * No note stands between the two, so only the melisma line keeps them more than the ink gap apart. The
     * lyrics are narrow, so that spacing leaves the melisma line more than its minimum.
     */
    @ParameterizedTest(name = "{0}")
    @MethodSource("pairNudgeCases")
    void testANoteMovedFarTowardTheOtherEndOfAMelismaLeavesItTheMinimumLength(PairNudgeCase testCase) {
        Supplier<List<StaffElement>> elements = () -> List.of(heldSyllable(), nextSyllable());
        var narrowLyrics = LyricMeasurement.of(LineLayouts.NARROWER_LYRICS_FONT.resolve(), Script.LATIN);
        var spaced = layOutMoved(elements, Map.of(), narrowLyrics);
        var nudged = layOutMoved(elements, testCase.nudgesSs(), narrowLyrics);

        testCase.nudgesSs().forEach((index, nudgeSs) ->
            assertThat(Math.signum(nudgeSs) * movedSs(spaced, nudged, index))
                .as("how far note %d moved the way of its offset", index)
                .isGreaterThan(TOLERANCE_SS));
        assertThat(onlyMelismaLengthSs(nudged))
            .isCloseTo(LyricMetrics.MIN_MELISMA_LENGTH_SS, within(TOLERANCE_SS));
    }

    /** What links the held note to the note that ends its melisma. */
    private enum LinkInsideMelisma {
        BEAM {
            @Override
            void join(Song song, NoteElement heldNote) {
                Links.addBeam(song, new ElementRange(0, 1));
            }
        },
        TIE {
            @Override
            void join(Song song, NoteElement heldNote) {
                addTie(song, heldNote);
            }
        };

        abstract void join(Song song, NoteElement heldNote);
    }

    private static LayoutResult layOutMelismaOnLinkedNotes(LinkInsideMelisma link, Map<Integer, Double> nudgesSs) {
        var heldNote = withLyric(quaver(0, Stem.AUTO), Script.LATIN,
            new Lyric.Syllable(text(LineLayouts.SHORT_SYLLABLE), SyllableEnd.MELISMA));
        var endNote = withLyric(
            quaver(0, Stem.AUTO), Script.LATIN, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END));
        var song = songOfLines(moved(() -> List.of(heldNote, endNote, nextSyllable()), nudgesSs));
        link.join(song, heldNote);

        return LineLayouts.layOut(song.getLine(0));
    }

    @ParameterizedTest
    @EnumSource(LinkInsideMelisma.class)
    void testTwoLinkedNotesOfAMelismaMovedTowardTheNextSyllableStopOneMinimumInkGapApart(LinkInsideMelisma link) {
        var nudged = layOutMelismaOnLinkedNotes(link, Map.of(0, CROSSING_NUDGE_SS, 1, CROSSING_NUDGE_SS));

        assertThat(distanceAfterSs(nudged, 0))
            .as("the distance between the linked notes")
            .isCloseTo(inkGapDistanceAfterSs(nudged, 0), within(TOLERANCE_SS));
        assertThat(distanceAfterSs(nudged, 1))
            .as("the distance to the next syllable")
            .isCloseTo(inkGapDistanceAfterSs(nudged, 1), within(TOLERANCE_SS));
    }

    /** A melisma enters the line, so the line break limits the note of the syllable before the beam does. */
    @Test
    void testTwoNotesMovedTowardEachOtherStayOnTheirSidesWhenALineBreakLimitsOneOfThem() {
        var spaced = layOutBeamAfterALineBreak(0.0);
        var nudged = layOutBeamAfterALineBreak(CROSSING_NUDGE_SS);

        assertThat(movedSs(spaced, nudged, 0))
            .as("how far right the first note moved")
            .isGreaterThanOrEqualTo(-TOLERANCE_SS);
        assertThat(movedSs(spaced, nudged, 1))
            .as("how far the second note moved, which is to the left")
            .isLessThanOrEqualTo(TOLERANCE_SS);
        assertThat(distanceAfterSs(nudged, 0))
            .isCloseTo(inkGapDistanceAfterSs(nudged, 0), within(TOLERANCE_SS));
    }

    /**
     * The end of a melisma that enters the line and the next syllable, on two beamed notes.
     *
     * @param towardEachOtherSs how far right the first note is moved, and how far left the second
     */
    private static LayoutResult layOutBeamAfterALineBreak(double towardEachOtherSs) {
        var endNote = withLyric(
            quaver(0, Stem.AUTO), Script.LATIN, new Lyric.Carrier(Lyric.Carrier.Kind.MELISMA_END));
        var syllableNote = withLyric(quaver(0, Stem.AUTO), Script.LATIN,
            new Lyric.Syllable(text(LineLayouts.SHORT_SYLLABLE), SyllableEnd.WORD_END));
        var song = songOfLines(List.of(
            movedSideways(endNote, towardEachOtherSs), movedSideways(syllableNote, -towardEachOtherSs)));
        Links.addBeam(song, new ElementRange(0, 1));

        return LineLayouts.layOut(song.getLine(0), LyricLayoutBuilder.EnteringMark.EXTENDER);
    }

    /** Which end of a melisma line a paired grace note stands at, with the line that holds the pair. */
    private enum PairedEnd {
        START(0, () -> List.of(
            pairedGraceSyllable(SyllableEnd.MELISMA),
            carrier(Lyric.Carrier.Kind.MELISMA),
            carrier(Lyric.Carrier.Kind.MELISMA_END),
            nextSyllable())),
        END(2, () -> List.of(
            heldSyllable(),
            carrier(Lyric.Carrier.Kind.MELISMA_END),
            pairedGraceSyllable(SyllableEnd.WORD_END),
            crotchet()));

        private final int graceIndex;

        private final Supplier<List<StaffElement>> elements;

        PairedEnd(int graceIndex, Supplier<List<StaffElement>> elements) {
            this.graceIndex = graceIndex;
            this.elements = elements;
        }

        int hostIndex() {
            return graceIndex + 1;
        }

        /** On a line that overflows, every gap is at the least length that spacing allows. */
        double leastPairDistanceSs() {
            var overfull = layOutMovedOnAnOverfullLine(elements, Map.of());

            assertThat(overfull.overflowsStaffWidth()).as("the line overflows").isTrue();

            return distanceAfterSs(overfull, graceIndex);
        }
    }

    @ParameterizedTest
    @EnumSource(PairedEnd.class)
    void testAPairedGraceNoteAtAnEndOfAMelismaKeepsTheLeastDistanceFromItsHost(PairedEnd end) {
        var graceMoved = layOutMoved(end.elements, Map.of(end.graceIndex, CROSSING_NUDGE_SS));
        var hostMoved = layOutMoved(end.elements, Map.of(end.hostIndex(), -CROSSING_NUDGE_SS));
        var leastDistanceSs = end.leastPairDistanceSs();

        assertThat(distanceAfterSs(graceMoved, end.graceIndex))
            .as("the distance when the grace note is moved right")
            .isCloseTo(leastDistanceSs, within(TOLERANCE_SS));
        assertThat(distanceAfterSs(hostMoved, end.graceIndex))
            .as("the distance when the host is moved left")
            .isCloseTo(leastDistanceSs, within(TOLERANCE_SS));
    }

    @ParameterizedTest
    @EnumSource(PairedEnd.class)
    void testAPairMovedFarTowardTheOtherEndOfAMelismaLeavesItTheMinimumLength(PairedEnd end) {
        var nudgesSs = switch (end) {
            case START -> Map.of(end.hostIndex(), CROSSING_NUDGE_SS);
            case END -> Map.of(end.graceIndex, -CROSSING_NUDGE_SS);
        };

        assertThat(onlyMelismaLengthSs(layOutMoved(end.elements, nudgesSs)))
            .isGreaterThanOrEqualTo(LyricMetrics.MIN_MELISMA_LENGTH_SS - TOLERANCE_SS);
    }

    @Test
    void testANoteMovedFarTowardTheEndOfItsLineLeavesItsMelismaTheMinimumLength() {
        var nudged = LineLayouts.layOut(songWithMelismaIntoNextLine(CROSSING_NUDGE_SS, FIRST_KEY, 0).getLine(0));

        assertThat(nudged.overflowsStaffWidth()).as("the line overflows").isFalse();
        assertThat(onlyMelismaLengthSs(nudged))
            .isCloseTo(LyricMetrics.MIN_MELISMA_LENGTH_SS, within(TOLERANCE_SS));
    }

    @Test
    void testANoteWhoseMelismaRunsToABarLineThatMovesWithItMovesAllItsOffset() {
        var spaced = layOutOverfull(fillerCount -> songWithMelismaIntoNextLine(0.0, NEXT_KEY, fillerCount));
        var nudged = layOutOverfull(
            fillerCount -> songWithMelismaIntoNextLine(BROKEN_TIE_NUDGE_SS, NEXT_KEY, fillerCount));

        assertThat(nudged.overflowsStaffWidth()).as("the line overflows").isTrue();
        assertThat(lastColumnXSs(nudged) - lastColumnXSs(spaced))
            .isCloseTo(BROKEN_TIE_NUDGE_SS, within(TOLERANCE_SS));
        assertThat(onlyMelismaLengthSs(nudged))
            .isGreaterThanOrEqualTo(LyricMetrics.MIN_MELISMA_LENGTH_SS - TOLERANCE_SS);
    }

    /** Two lines: the last note of the first starts a melisma that ends on the second. Fillers stand before it. */
    private static Song songWithMelismaIntoNextLine(double nudgeSs, Key secondLineKey, int fillerCount) {
        return buildSong(
            line -> {
                line.line().setKey(FIRST_KEY);
                LineLayouts.fillers(fillerCount).forEach(line::append);
                line.append(movedSideways(heldSyllable(), nudgeSs));
            },
            line -> {
                line.line().setKey(secondLineKey);
                line.append(carrier(Lyric.Carrier.Kind.MELISMA_END));
            });
    }

    @Test
    void testANoteMovedFarTowardTheStartOfItsLineLeavesAMelismaThatEntersTheMinimumLength() {
        var song = songOfLines(List.of(
            movedSideways(carrier(Lyric.Carrier.Kind.MELISMA_END), -CROSSING_NUDGE_SS),
            movedSideways(nextSyllable(), -CROSSING_NUDGE_SS)));

        var nudged = LineLayouts.layOut(song.getLine(0), LyricLayoutBuilder.EnteringMark.EXTENDER);

        assertThat(nudged.getLyricConnectors()).singleElement().satisfies(extender -> {
            assertThat(extender.extent().xSs())
                .as("the melisma starts where a mark enters the line, and not left of it")
                .isCloseTo(
                    nudged.staffHeader().rightEdgeXSs() + LineCrossingLimits.HEADER_GAP_SS, within(TOLERANCE_SS));
            assertThat(extender.extent().widthSs())
                .as("the length of the melisma")
                .isCloseTo(LyricMetrics.MIN_MELISMA_LENGTH_SS, within(TOLERANCE_SS));
        });
    }

    private static Stream<PairNudgeCase> nudgesOfOneNote() {
        return pairNudgeCases().filter(testCase -> testCase.nudgesSs().size() == 1);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("nudgesOfOneNote")
    void testANoteStaysWhereSpacingPutItWhenSpacingLeavesTheMelismaLessThanItsMinimum(PairNudgeCase testCase) {
        Supplier<List<StaffElement>> elements = () -> List.of(
            syllable(LineLayouts.LONG_SYLLABLE, SyllableEnd.MELISMA),
            syllable(LineLayouts.LONG_SYLLABLE, SyllableEnd.WORD_END));
        var spaced = layOutMovedOnAnOverfullLine(elements, Map.of());
        var nudged = layOutMovedOnAnOverfullLine(elements, testCase.nudgesSs());

        assertThat(onlyMelismaLengthSs(spaced))
            .as("the fixture reaches the case only if spacing leaves less than the minimum")
            .isLessThan(LyricMetrics.MIN_MELISMA_LENGTH_SS);
        testCase.nudgesSs().keySet().forEach(index ->
            assertThat(movedSs(spaced, nudged, index))
                .as("how far note %d moved", index)
                .isCloseTo(0.0, within(TOLERANCE_SS)));
    }

    /**
     * A melisma, with offsets that carry two of its notes, or its last note and the note after it, onto
     * each other.
     *
     * @param nudgesSs     by the index of the note
     * @param leftIndex    the left note of the two that end up the minimum ink gap apart
     * @param enteringMark what enters the line
     */
    private record MelismaNeighborCase(
        String description,
        Supplier<List<StaffElement>> elements,
        LyricLayoutBuilder.EnteringMark enteringMark,
        Map<Integer, Double> nudgesSs,
        int leftIndex
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static List<StaffElement> melismaOfThreeNotes() {
        return List.of(
            heldSyllable(),
            carrier(Lyric.Carrier.Kind.MELISMA),
            carrier(Lyric.Carrier.Kind.MELISMA_END),
            nextSyllable());
    }

    private static List<StaffElement> melismaThatEnters() {
        return List.of(
            carrier(Lyric.Carrier.Kind.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA_END), nextSyllable());
    }

    private static List<StaffElement> melismaThatLeaves() {
        return List.of(heldSyllable(), carrier(Lyric.Carrier.Kind.MELISMA), carrier(Lyric.Carrier.Kind.MELISMA));
    }

    private static Stream<MelismaNeighborCase> melismaNeighborCases() {
        var none = LyricLayoutBuilder.EnteringMark.NONE;
        var extender = LyricLayoutBuilder.EnteringMark.EXTENDER;

        return Stream.of(
            new MelismaNeighborCase("a note inside moved right", HorizontalNudgesTest::melismaOfThreeNotes,
                none, Map.of(1, CROSSING_NUDGE_SS), 1),
            new MelismaNeighborCase("a note inside moved left", HorizontalNudgesTest::melismaOfThreeNotes,
                none, Map.of(1, -CROSSING_NUDGE_SS), 0),
            new MelismaNeighborCase("the note after moved left", HorizontalNudgesTest::melismaOfThreeNotes,
                none, Map.of(3, -CROSSING_NUDGE_SS), 2),
            new MelismaNeighborCase("two notes moved toward each other", HorizontalNudgesTest::melismaOfThreeNotes,
                none, Map.of(1, CROSSING_NUDGE_SS, 2, -CROSSING_NUDGE_SS), 1),
            new MelismaNeighborCase("a note of a melisma that enters the line",
                HorizontalNudgesTest::melismaThatEnters, extender, Map.of(1, -CROSSING_NUDGE_SS), 0),
            new MelismaNeighborCase("the note after a melisma that enters the line",
                HorizontalNudgesTest::melismaThatEnters, extender, Map.of(2, -CROSSING_NUDGE_SS), 1),
            new MelismaNeighborCase("the last note of a melisma that leaves the line",
                HorizontalNudgesTest::melismaThatLeaves, none, Map.of(2, -CROSSING_NUDGE_SS), 1));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("melismaNeighborCases")
    void testNeighboringNotesOfAMelismaStayTheMinimumInkGapApart(MelismaNeighborCase testCase) {
        var song = songOfLines(moved(testCase.elements(), testCase.nudgesSs()));

        var nudged = LineLayouts.layOut(song.getLine(0), testCase.enteringMark());

        assertThat(distanceAfterSs(nudged, testCase.leftIndex()))
            .isCloseTo(inkGapDistanceAfterSs(nudged, testCase.leftIndex()), within(TOLERANCE_SS));
    }

    /** An element that stands between two notes of a melisma and takes no syllable. */
    private enum BetweenMelismaNotes {
        REST(StaffElementFactory::crotchetRest),
        BARLINE(StaffElementFactory::singleBarline);

        private final Supplier<StaffElement> element;

        BetweenMelismaNotes(Supplier<StaffElement> element) {
            this.element = element;
        }
    }

    private static List<StaffElement> melismaAround(BetweenMelismaNotes between) {
        return List.of(
            heldSyllable(), between.element.get(), carrier(Lyric.Carrier.Kind.MELISMA_END), nextSyllable());
    }

    @ParameterizedTest
    @EnumSource(BetweenMelismaNotes.class)
    void testTheNotesOnEachSideOfARestOrABarlineInAMelismaStayTheMinimumInkGapApart(BetweenMelismaNotes between) {
        var nudged = layOutMoved(() -> melismaAround(between), Map.of(2, -CROSSING_NUDGE_SS));
        var columns = nudged.lineColumns().columns();

        assertThat(xSs(nudged, 2) - xSs(nudged, 0))
            .isCloseTo(
                columns.get(0).touchingDistanceToSs(columns.get(2)) + GapKind.NORMAL.minimumInkGapSs(),
                within(TOLERANCE_SS));
    }

    @Test
    void testARestInsideAMelismaMovesByItsWholeOffset() {
        Supplier<List<StaffElement>> elements = () -> melismaAround(BetweenMelismaNotes.REST);
        var spaced = layOutMoved(elements, Map.of());
        var nudged = layOutMoved(elements, Map.of(1, -CROSSING_NUDGE_SS));

        assertThat(movedSs(spaced, nudged, 1))
            .as("how far the rest moved")
            .isCloseTo(-CROSSING_NUDGE_SS, within(TOLERANCE_SS));
    }

    /** Wide enough that spacing leaves two notes farther apart than the least distance. */
    private static final double ROOMY_REST_SS = 4.0;

    /** The staff positions of the two notes that a glissando joins. */
    private enum GlissandoPitches {
        INSIDE_THE_STAFF(0, 2),
        ON_LEDGER_LINES(8, 10);

        private final int first;

        private final int second;

        GlissandoPitches(int first, int second) {
            this.first = first;
            this.second = second;
        }
    }

    /** The two notes that a glissando joins. */
    private enum GlissandoNotes {
        ORDINARY {
            @Override
            List<StaffElement> make(GlissandoPitches pitches) {
                return List.of(gliding(note(pitches.first)), note(pitches.second));
            }
        },
        BEAMED {
            @Override
            List<StaffElement> make(GlissandoPitches pitches) {
                return List.of(
                    gliding(quaver(pitches.first, Stem.AUTO)), quaver(pitches.second, Stem.AUTO));
            }

            @Override
            void join(Song song) {
                Links.addBeam(song, new ElementRange(0, 1));
            }
        },
        PAIRED_GRACE {
            @Override
            List<StaffElement> make(GlissandoPitches pitches) {
                return List.of(gliding(graceQuaver(pitches.first)), note(pitches.second));
            }
        };

        abstract List<StaffElement> make(GlissandoPitches pitches);

        void join(Song song) {
        }
    }

    private static Stream<Arguments> glissandoNudgeCases() {
        return Stream.of(GlissandoNotes.values()).flatMap(notes ->
            Stream.of(GlissandoPitches.values()).flatMap(pitches ->
                pairNudgeCases().map(nudge -> Arguments.of(notes, pitches, nudge))));
    }

    /** One line: {@code joinedNotes}, which {@code notes} made, then the fillers. */
    private static Song songWithGlissando(GlissandoNotes notes, List<StaffElement> joinedNotes, int fillerCount) {
        var song = songOfLines(LineLayouts.withFillersBehind(joinedNotes, fillerCount));
        notes.join(song);

        return song;
    }

    @ParameterizedTest(name = "{0} {1}: {2}")
    @MethodSource("glissandoNudgeCases")
    void testTwoNotesOfAGlissandoMovedTowardEachOtherStopAtTheLeastDistanceWithItsWavesDrawn(
        GlissandoNotes notes, GlissandoPitches pitches, PairNudgeCase nudge) {

        var nudgedNotes = moved(() -> notes.make(pitches), nudge.nudgesSs());
        var nudged = LineLayouts.layOut(atLineRest(
            new LineRest(ROOMY_REST_SS), () -> songWithGlissando(notes, nudgedNotes, 0)).getLine(0));
        var overfull = layOutOverfull(
            fillerCount -> songWithGlissando(notes, notes.make(pitches), fillerCount));

        assertThat(overfull.overflowsStaffWidth()).as("the line overflows").isTrue();
        assertThat(distanceAfterSs(nudged, 0))
            .as("the distance between the two notes")
            .isCloseTo(distanceAfterSs(overfull, 0), within(TOLERANCE_SS));

        var columns = nudged.lineColumns();
        var glissando = SlideLayout.of(columns, 0);

        assertThat(glissando).isInstanceOf(SlideLayout.Glissando.class);

        var notesOfRow = new GlissandoBounds.JoinedNotes(
            SlideLayout.SlideNote.at(columns, 0), SlideLayout.SlideNote.at(columns, 1));
        var row = GlissandoBounds.of((SlideLayout.Glissando) glissando, notesOfRow);

        assertThat(row.widthSs()).as("the length of the row").isGreaterThanOrEqualTo(
            WaveRow.of(SlideLayout.Glissando.MIN_WAVES_WHEN_SPACED).lengthSs() - TOLERANCE_SS);
    }

    private static double lastColumnXSs(LayoutResult layout) {
        return layout.lineColumns().columns().getLast().getXSs();
    }

    private static double onlyTieWidthSs(LayoutResult layout) {
        assertThat(layout.tieLayouts()).hasSize(1);

        return layout.tieLayouts().getFirst().outerCurve().widthSs();
    }

    private static void addTie(Song song, NoteElement anchor) {
        song.withModification(() -> song.getLine(0).addTie(anchor));
    }

    private static LayoutResult layOutOverfullLineWithBrokenTie(double nudgeSs, Key secondLineKey) {
        var nudges = new BrokenTieNudges(nudgeSs, 0.0);

        return atLineRest(
            new LineRest(LineRest.MIN_SS),
            () -> layOutOverfull(fillerCount -> songWithBrokenTie(nudges, secondLineKey, fillerCount)));
    }

    /**
     * Two lines, the first in {@link #FIRST_KEY}, with the last note of the first line tied to the one note of
     * the second. The fillers stand in front of the tied note.
     */
    private static Song songWithBrokenTie(BrokenTieNudges nudges, Key secondLineKey, int fillerCount) {
        var anchor = movedSideways(note(TIED_STAFF_POSITION), nudges.anchorSs());
        var song = buildSong(
            line -> {
                line.line().setKey(FIRST_KEY);
                LineLayouts.fillers(fillerCount).forEach(line::append);
                line.append(anchor);
            },
            line -> {
                line.line().setKey(secondLineKey);
                line.append(movedSideways(note(TIED_STAFF_POSITION), nudges.endSs()));
            });
        addTie(song, anchor);

        return song;
    }

    /** Three eighth notes on the middle line, laid out. */
    private record LaidOutNotes(LayoutResult result, List<NoteElement> notes) {

        static LaidOutNotes unmoved(Links links) {
            return of(links, List.of(0.0, 0.0, 0.0));
        }

        static LaidOutNotes of(Links links, List<Double> nudgesSs) {
            var notes = nudgesSs.stream()
                .map(nudgeSs -> movedSideways(quaver(0, Stem.AUTO), nudgeSs))
                .toList();
            var song = buildSong(line -> notes.forEach(line::append));
            links.join(song, notes);

            return new LaidOutNotes(LineLayouts.layOut(song.getLine(0)), notes);
        }

        /** @return how far right of its place in {@code spaced} the note stands, negative for left */
        double movedSs(LaidOutNotes spaced, int index) {
            return column(index).getXSs() - spaced.column(index).getXSs();
        }

        void assertMinimumGapAfter(int index) {
            var left = column(index);
            var right = column(index + 1);

            assertThat(right.getXSs() - left.getXSs())
                .as("the gap after note %d", index)
                .isCloseTo(
                    left.touchingDistanceToSs(right) + GapKind.NORMAL.minimumInkGapSs(),
                    within(TOLERANCE_SS));
        }

        void assertEveryTieIsDrawn() {
            assertThat(result.tieLayouts())
                .as("the ties that have room")
                .hasSameSizeAs(result.line().ownedTies());
        }

        private ElementColumn column(int index) {
            return result.requireElementColumn(notes.get(index));
        }
    }
}
