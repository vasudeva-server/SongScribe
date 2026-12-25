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
import java.util.Set;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Key;
import songscribe.dom.LineRest;
import songscribe.dom.NoteElement;
import songscribe.dom.Song;
import songscribe.dom.SpanFactory;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.Stem;
import songscribe.dom.StoredLayout;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.atLayout;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.SongFactory.testLayout;
import static songscribe.dom.StaffElementFactory.movedSideways;
import static songscribe.dom.StaffElementFactory.note;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * Where {@link HorizontalNudges} puts the moved notes of a line that a beam or a tie links to another
 * note, on the line or on the next one.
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
        var song = songWithBrokenTie(testCase.nudges(), NEXT_KEY);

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
        assertThat(firstColumnXSs(nudged))
            .as("the note")
            .isCloseTo(firstColumnXSs(spaced) + BROKEN_TIE_NUDGE_SS, within(TOLERANCE_SS));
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
        assertThat(firstColumnXSs(nudged)).as("the note").isEqualTo(firstColumnXSs(spaced));
    }

    private static double firstColumnXSs(LayoutResult layout) {
        return layout.lineColumns().columns().getFirst().getXSs();
    }

    private static double onlyTieWidthSs(LayoutResult layout) {
        assertThat(layout.tieLayouts()).hasSize(1);

        return layout.tieLayouts().getFirst().outerCurve().widthSs();
    }

    private static void addTie(Song song, NoteElement anchor) {
        song.withModification(() -> song.getLine(0).addTie(anchor));
    }

    private static LayoutResult layOutOverfullLineWithBrokenTie(double nudgeSs, Key secondLineKey) {
        var layout = testLayout();
        var narrowestRest = new StoredLayout(
            layout.lineWidth(), new LineRest(LineRest.MIN_SS), layout.attributionUserYOffsetSs());
        var nudges = new BrokenTieNudges(nudgeSs, 0.0);
        var song = atLayout(
            narrowestRest, () -> LineLayouts.atOverfullWidth(() -> songWithBrokenTie(nudges, secondLineKey)));

        return LineLayouts.layOut(song.getLine(0));
    }

    /**
     * Two lines of one note each, the first line in {@link #FIRST_KEY}, with the first note tied to the
     * second.
     */
    private static Song songWithBrokenTie(BrokenTieNudges nudges, Key secondLineKey) {
        var anchor = movedSideways(note(TIED_STAFF_POSITION), nudges.anchorSs());
        var song = buildSong(
            line -> {
                line.line().setKey(FIRST_KEY);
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
                .hasSameSizeAs(result.lineColumns().line().ownedTies());
        }

        private ElementColumn column(int index) {
            return result.requireElementColumn(notes.get(index));
        }
    }
}
