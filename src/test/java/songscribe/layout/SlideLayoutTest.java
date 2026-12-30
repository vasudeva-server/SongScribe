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

import java.awt.geom.Line2D;
import java.awt.geom.PathIterator;
import java.awt.geom.Point2D;
import java.util.EnumSet;
import java.util.List;
import java.util.Set;
import java.util.function.Supplier;
import java.util.stream.DoubleStream;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElementFactory;
import songscribe.dom.Stem;
import songscribe.engraving.LedgerLine;
import songscribe.engraving.StaffPosition;
import songscribe.layout.GlissandoBounds.JoinedNotes;
import songscribe.shape.UnitVector;
import songscribe.shape.WaveRow;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * Where the glissando from one note to another is drawn, and when it is not drawn, as
 * {@link SlideLayout.SlideNote#glissandoTo} promises.
 */
class SlideLayoutTest extends UnitTest {

    private static final double GAP_SS = SlideLayout.Glissando.DRAWN_GAP_SS;

    /** Far enough from a limit that rounding does not decide which side of it a case is on. */
    private static final double LIMIT_MARGIN_SS = 0.001;

    private static final double ONE_WAVE_SS = WaveRow.of(1).lengthSs();

    /** How much longer a row is for each further wave. */
    private static final double WAVE_STEP_SS = WaveRow.of(2).lengthSs() - ONE_WAVE_SS;

    /** The shortest distance between the two attachment points that leaves room for a wave. */
    private static final double SHORTEST_DRAWABLE_SS = ONE_WAVE_SS + 2 * GAP_SS;

    private static final double SOURCE_INK_RIGHT_SS = 10.0;

    private static final double SOURCE_Y_SS = 1.0;

    private static final double INK_WIDTH_SS = 1.2;

    private static final SlideLayout.SlideNote SOURCE = new SlideLayout.SlideNote(
        Footprint.spanning(SOURCE_INK_RIGHT_SS - INK_WIDTH_SS, SOURCE_INK_RIGHT_SS), SOURCE_Y_SS, List.of());

    /** Between two notes that have no ledger line. */
    private static final double LEAST_SPACE_SS = SOURCE.minInkSpaceToSs(SOURCE);

    /** How far the ink of the second note starts right of the end of the ink of the first one. */
    private static final double[] INK_SPACES_SS = {
        -0.5,
        0.0,
        0.1,
        SHORTEST_DRAWABLE_SS - LIMIT_MARGIN_SS,
        SHORTEST_DRAWABLE_SS + LIMIT_MARGIN_SS,
        LEAST_SPACE_SS - LIMIT_MARGIN_SS,
        LEAST_SPACE_SS,
        LEAST_SPACE_SS + LIMIT_MARGIN_SS,
        8.0
    };

    /** How far the second note stands below the first one; negative is above. */
    private static final double[] RISES_SS = {-6.0, -1.5, 0.0, 0.5, 3.0};

    /** How far a flattened outline may stray from the true one. */
    private static final double FLATNESS_SS = 0.0005;

    private static final double CLEARANCE_TOLERANCE_SS = 0.001;

    private static final double INK_SPACE_STEP_SS = 0.15;

    private static final int INK_SPACE_COUNT = 9;

    /** The most coordinates that {@link PathIterator#currentSegment(double[])} writes for one segment. */
    private static final int MAX_SEGMENT_COORDINATES = 6;

    private record Placement(double inkSpaceSs, double riseSs) {}

    static Stream<Placement> placements() {
        return DoubleStream.of(INK_SPACES_SS).boxed().flatMap(inkSpaceSs ->
            DoubleStream.of(RISES_SS).mapToObj(riseSs -> new Placement(inkSpaceSs, riseSs)));
    }

    @ParameterizedTest
    @MethodSource("placements")
    void testAGlissandoIsARowOfWholeWavesBetweenTheTwoInksOrIsNotDrawn(Placement placement) {
        var targetInkLeftSs = SOURCE_INK_RIGHT_SS + placement.inkSpaceSs();
        var target = new SlideLayout.SlideNote(
            Footprint.spanning(targetInkLeftSs, targetInkLeftSs + INK_WIDTH_SS),
            SOURCE_Y_SS + placement.riseSs(),
            List.of());

        var glissando = SOURCE.glissandoTo(target);

        var distanceSs = Math.hypot(targetInkLeftSs - SOURCE_INK_RIGHT_SS, placement.riseSs());

        if (placement.inkSpaceSs() <= 0 || distanceSs < SHORTEST_DRAWABLE_SS) {
            assertThat(glissando).isNull();
            return;
        }

        assertThat(glissando).isNotNull();

        var row = GlissandoBounds.of(glissando, new JoinedNotes(SOURCE, target));
        var bounds = row.boundsSs();
        var levelWave = WaveRow.of(1).outlineSs(new Point2D.Double(), UnitVector.LEVEL);

        assertThat(row.firstGapSs()).as("the two gaps").isCloseTo(row.secondGapSs(), within(TOLERANCE_SS));
        assertThat(row.firstGapSs()).as("the gap")
            .isGreaterThanOrEqualTo(GAP_SS - TOLERANCE_SS)
            .isLessThan(GAP_SS + WAVE_STEP_SS / 2);
        assertThat(bounds.getCenterY()).isCloseTo(0.0, within(TOLERANCE_SS));
        assertThat(bounds.getHeight())
            .isCloseTo(levelWave.getBounds2D().getHeight(), within(TOLERANCE_SS));

        var waveCount = (int) Math.round((row.widthSs() - ONE_WAVE_SS) / WAVE_STEP_SS) + 1;

        assertThat(row.widthSs()).as("a whole number of waves")
            .isCloseTo(WaveRow.of(waveCount).lengthSs(), within(TOLERANCE_SS));

        if (placement.inkSpaceSs() >= LEAST_SPACE_SS) {
            assertThat(waveCount).isGreaterThanOrEqualTo(SlideLayout.Glissando.MIN_WAVES_WHEN_SPACED);
        } else if (placement.riseSs() == 0) {
            assertThat(waveCount).as("the waves in less than the least space")
                .isLessThan(SlideLayout.Glissando.MIN_WAVES_WHEN_SPACED);
        }
    }

    /** A kind of note, made at a staff position. */
    private enum NoteKind {
        QUARTER {
            @Override
            NoteElement at(int staffPosition) {
                return StaffElementFactory.note(staffPosition);
            }
        },
        WHOLE {
            @Override
            NoteElement at(int staffPosition) {
                return StaffElementFactory.noteOfType(ElementType.SEMIBREVE, staffPosition, Stem.AUTO, Dots.NONE);
            }
        },
        GRACE {
            @Override
            NoteElement at(int staffPosition) {
                return StaffElementFactory.graceQuaver(staffPosition);
            }
        },
        DOTTED_QUARTER {
            @Override
            NoteElement at(int staffPosition) {
                return StaffElementFactory.noteOfType(ElementType.CROTCHET, staffPosition, Stem.AUTO, Dots.ONE);
            }
        },
        FLAT_QUARTER {
            @Override
            NoteElement at(int staffPosition) {
                return StaffElementFactory.note(staffPosition, Accidental.FLAT);
            }
        };

        abstract NoteElement at(int staffPosition);
    }

    private record NotePair(NoteKind first, NoteKind second) {

        static final NotePair TWO_QUARTERS = new NotePair(NoteKind.QUARTER, NoteKind.QUARTER);
    }

    /** The ends of a row that stand farther from their notes because ledger lines are in the way. */
    private enum MovedEnds {
        NONE(false, false),
        FIRST(true, false),
        SECOND(false, true),
        BOTH(true, true);

        private final boolean first;

        private final boolean second;

        MovedEnds(boolean first, boolean second) {
            this.first = first;
            this.second = second;
        }

        /** The same notes, without the ledger lines of each note whose end does not move. */
        JoinedNotes withOnlyLinesInTheWay(JoinedNotes notes) {
            return new JoinedNotes(
                first ? notes.first() : withoutLedgerLines(notes.first()),
                second ? notes.second() : withoutLedgerLines(notes.second()));
        }
    }

    /** How a row stands to the ledger lines of one note. */
    private enum Nearness {
        CLEAR,
        TOO_NEAR,
        /** So close to the limit that the measurement cannot tell the two apart. */
        UNDECIDED;

        static Nearness of(SlideLayout.Glissando row, SlideLayout.SlideNote note) {
            var marginSs = nearestSs(row, note.ledgerLines()) - SlideLayout.Glissando.LEDGER_CLEARANCE_SS;

            if (Math.abs(marginSs) <= CLEARANCE_TOLERANCE_SS) {
                return UNDECIDED;
            }

            return marginSs > 0 ? CLEAR : TOO_NEAR;
        }
    }

    static Stream<NotePair> notePairs() {
        return Stream.of(NoteKind.QUARTER, NoteKind.WHOLE, NoteKind.GRACE, NoteKind.DOTTED_QUARTER)
            .flatMap(first -> Stream.of(NoteKind.QUARTER, NoteKind.WHOLE, NoteKind.FLAT_QUARTER)
                .map(second -> new NotePair(first, second)));
    }

    @ParameterizedTest
    @MethodSource("notePairs")
    void testAGlissandoBetweenNotesWithLedgerLinesMovesOnlyTheEndsThatTheyAreInTheWayOf(NotePair pair) {
        var positions = IntStream.rangeClosed(StaffPosition.MIN.value(), StaffPosition.MAX.value()).toArray();
        var reached = EnumSet.noneOf(MovedEnds.class);
        var reachedWhereBothHaveLines = EnumSet.noneOf(MovedEnds.class);

        for (var firstPosition : positions) {
            for (var secondPosition : positions) {
                var firstHasLines = new StaffPosition(firstPosition).needsLedgerLines();
                var secondHasLines = new StaffPosition(secondPosition).needsLedgerLines();

                if (firstHasLines || secondHasLines) {
                    var movedEnds = assertRowsStandAsPromised(pair, firstPosition, secondPosition);
                    reached.addAll(movedEnds);

                    if (firstHasLines && secondHasLines) {
                        reachedWhereBothHaveLines.addAll(movedEnds);
                    }
                }
            }
        }

        if (pair.equals(NotePair.TWO_QUARTERS)) {
            assertThat(reached).as("the cases that the sweep reaches").contains(MovedEnds.NONE, MovedEnds.BOTH);
            assertThat(reachedWhereBothHaveLines)
                .as("the cases that the sweep reaches where both notes have ledger lines")
                .containsAnyOf(MovedEnds.FIRST, MovedEnds.SECOND);
        }
    }

    private static SlideLayout.SlideNote slideNoteAt(NoteElement note, double elementXSs) {
        return SlideLayout.SlideNote.of(note, elementXSs, Beaming.UNBEAMED);
    }

    /** {@code note}, placed so that its ink starts {@code inkSpaceSs} after the end of that of {@code first}. */
    private static SlideLayout.SlideNote slideNoteAfter(
        SlideLayout.SlideNote first, NoteElement note, double inkSpaceSs) {

        var inkLeftSs = slideNoteAt(note, 0).inkExtent().xSs();

        return slideNoteAt(note, first.inkExtent().rightXSs() + inkSpaceSs - inkLeftSs);
    }

    private static SlideLayout.SlideNote withoutLedgerLines(SlideLayout.SlideNote note) {
        return new SlideLayout.SlideNote(note.inkExtent(), note.centerYSs(), List.of());
    }

    private static SlideLayout.Glissando rowBetween(JoinedNotes notes) {
        var glissando = notes.first().glissandoTo(notes.second());

        assertThat(glissando).as(notes::toString).isNotNull();

        return glissando;
    }

    /** @return which ends moved, over the ink spaces of the sweep where the measurement can tell */
    private static Set<MovedEnds> assertRowsStandAsPromised(NotePair pair, int firstPosition, int secondPosition) {
        var first = slideNoteAt(pair.first().at(firstPosition), 0);
        var secondNote = pair.second().at(secondPosition);
        var leastSpaceSs = first.minInkSpaceToSs(slideNoteAt(secondNote, 0));
        var reached = EnumSet.noneOf(MovedEnds.class);

        for (var i = 0; i < INK_SPACE_COUNT; i++) {
            var inkSpaceSs = leastSpaceSs + i * INK_SPACE_STEP_SS;
            Supplier<String> description = () -> "%s at %d and %d, ink space %f"
                .formatted(pair, firstPosition, secondPosition, inkSpaceSs);
            var notes = new JoinedNotes(first, slideNoteAfter(first, secondNote, inkSpaceSs));

            var glissando = rowBetween(notes);

            assertClearWithItsGapsAndWaves(glissando, notes, description);

            var movedEnds = expectedMovedEnds(notes);

            if (movedEnds == null) {
                continue;
            }

            reached.add(movedEnds);

            if (movedEnds != MovedEnds.BOTH) {
                assertSameBounds(glissando, rowBetween(movedEnds.withOnlyLinesInTheWay(notes)), description);
            }

            if (movedEnds != MovedEnds.NONE) {
                assertCenteredBetweenTheLeastGaps(glissando, notes, movedEnds, description);
            }
        }

        return reached;
    }

    private static void assertClearWithItsGapsAndWaves(
        SlideLayout.Glissando glissando, JoinedNotes notes, Supplier<String> description) {

        for (var note : List.of(notes.first(), notes.second())) {
            assertThat(nearestSs(glissando, note.ledgerLines())).as(description)
                .isGreaterThanOrEqualTo(SlideLayout.Glissando.LEDGER_CLEARANCE_SS - CLEARANCE_TOLERANCE_SS);
        }

        var row = GlissandoBounds.of(glissando, notes);

        assertThat(row.firstGapSs()).as(description).isGreaterThanOrEqualTo(GAP_SS - TOLERANCE_SS);
        assertThat(row.secondGapSs()).as(description).isGreaterThanOrEqualTo(GAP_SS - TOLERANCE_SS);
        assertThat(row.widthSs()).as(description).isGreaterThanOrEqualTo(
            WaveRow.of(SlideLayout.Glissando.MIN_WAVES_WHEN_SPACED).lengthSs() - TOLERANCE_SS);
    }

    /** @return null when a row that decides the answer is too close to the limit to measure */
    private static @Nullable MovedEnds expectedMovedEnds(JoinedNotes notes) {
        var bareRow = rowBetween(MovedEnds.NONE.withOnlyLinesInTheWay(notes));
        var atFirst = Nearness.of(bareRow, notes.first());
        var atSecond = Nearness.of(bareRow, notes.second());

        if (atFirst == Nearness.UNDECIDED || atSecond == Nearness.UNDECIDED) {
            return null;
        }

        if (atFirst == atSecond) {
            return atFirst == Nearness.CLEAR ? MovedEnds.NONE : MovedEnds.BOTH;
        }

        var oneEnd = atFirst == Nearness.TOO_NEAR ? MovedEnds.FIRST : MovedEnds.SECOND;
        var otherNote = oneEnd == MovedEnds.FIRST ? notes.second() : notes.first();
        var rowMovedAtOneEnd = rowBetween(oneEnd.withOnlyLinesInTheWay(notes));

        return switch (Nearness.of(rowMovedAtOneEnd, otherNote)) {
            case CLEAR -> oneEnd;
            case TOO_NEAR -> MovedEnds.BOTH;
            case UNDECIDED -> null;
        };
    }

    private static void assertSameBounds(
        SlideLayout.Glissando actual, SlideLayout.Glissando expected, Supplier<String> description) {

        assertThat(cornersSs(actual)).as(description)
            .containsExactly(cornersSs(expected), within(TOLERANCE_SS));
    }

    private static double[] cornersSs(SlideLayout.Glissando glissando) {
        var boundsSs = glissando.inkOutlineSs().getBounds2D();

        return new double[] {boundsSs.getMinX(), boundsSs.getMinY(), boundsSs.getMaxX(), boundsSs.getMaxY()};
    }

    /** The length that is left over outside the least gaps is the same at both ends, and too short for a wave. */
    private static void assertCenteredBetweenTheLeastGaps(
        SlideLayout.Glissando glissando, JoinedNotes notes, MovedEnds movedEnds, Supplier<String> description) {

        var first = notes.first();
        var second = notes.second();
        var row = GlissandoBounds.of(glissando, notes);
        var boundsSs = glissando.inkOutlineSs().getBounds2D();
        var cosine = (second.inkExtent().xSs() - first.inkExtent().rightXSs()) / row.distanceSs();
        var clearanceSs = SlideLayout.Glissando.LEDGER_CLEARANCE_SS;

        var unusedAtFirstSs = movedEnds.first
            ? (boundsSs.getMinX() - linesRightSs(first) - clearanceSs) / cosine
            : row.firstGapSs() - GAP_SS;
        var unusedAtSecondSs = movedEnds.second
            ? (linesLeftSs(second) - boundsSs.getMaxX() - clearanceSs) / cosine
            : row.secondGapSs() - GAP_SS;

        assertThat(unusedAtFirstSs).as(description)
            .isCloseTo(unusedAtSecondSs, within(TOLERANCE_SS))
            .isGreaterThanOrEqualTo(-TOLERANCE_SS);
        assertThat(unusedAtSecondSs).as(description).isGreaterThanOrEqualTo(-TOLERANCE_SS);
        assertThat(unusedAtFirstSs + unusedAtSecondSs).as(description).isLessThan(WAVE_STEP_SS);
    }

    private static double linesRightSs(SlideLayout.SlideNote note) {
        return note.ledgerLines().stream().mapToDouble(DrawnLedgerLine::rightSs).max().orElseThrow();
    }

    private static double linesLeftSs(SlideLayout.SlideNote note) {
        return note.ledgerLines().stream().mapToDouble(DrawnLedgerLine::leftSs).min().orElseThrow();
    }

    /**
     * @return the least distance from the outline of the glissando to a drawn ledger line; infinite when
     *     there is no ledger line
     */
    private static double nearestSs(SlideLayout.Glissando glissando, List<DrawnLedgerLine> ledgerLines) {
        var radiusSs = LedgerLine.THICKNESS_SS / 2;
        var middleLines = ledgerLines.stream()
            .map(ledgerLine -> new Line2D.Double(
                ledgerLine.leftSs() + radiusSs, ledgerLine.ySs(),
                ledgerLine.rightSs() - radiusSs, ledgerLine.ySs()))
            .toList();
        var nearestSs = Double.POSITIVE_INFINITY;
        var coordinates = new double[MAX_SEGMENT_COORDINATES];
        var edgeStart = new Point2D.Double();

        for (var path = glissando.inkOutlineSs().getPathIterator(null, FLATNESS_SS); !path.isDone(); path.next()) {
            var segmentType = path.currentSegment(coordinates);

            // The outline of each wave ends where it starts, so the segment that closes it has no length.
            if (segmentType == PathIterator.SEG_CLOSE) {
                continue;
            }

            var edgeEnd = new Point2D.Double(coordinates[0], coordinates[1]);

            if (segmentType == PathIterator.SEG_LINETO) {
                var edge = new Line2D.Double(edgeStart, edgeEnd);

                for (var middleLine : middleLines) {
                    nearestSs = Math.min(nearestSs, distanceSs(edge, middleLine) - radiusSs);
                }
            }

            edgeStart = edgeEnd;
        }

        return nearestSs;
    }

    private static double distanceSs(Line2D.Double first, Line2D.Double second) {
        if (first.intersectsLine(second)) {
            return 0;
        }

        var fromFirstSs = Math.min(
            second.ptSegDist(first.x1, first.y1), second.ptSegDist(first.x2, first.y2));
        var fromSecondSs = Math.min(
            first.ptSegDist(second.x1, second.y1), first.ptSegDist(second.x2, second.y2));

        return Math.min(fromFirstSs, fromSecondSs);
    }
}
