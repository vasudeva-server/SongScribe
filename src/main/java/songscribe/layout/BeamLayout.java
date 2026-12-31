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

import java.awt.Shape;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.Beam;
import songscribe.dom.BeamLevel;
import songscribe.dom.Direction;
import songscribe.dom.NoteElement;
import songscribe.engraving.BeamMetrics;
import songscribe.util.LogUtils;

/** The drawn geometry of one beam group, in layout space. */
public final class BeamLayout {

    private static final Logger LOG = LoggerFactory.getLogger(BeamLayout.class);

    private static final double HALF_BEAM_THICKNESS_SS = BeamMetrics.BEAM_THICKNESS_SS / 2.0;

    private static final RoundPen BLOT_PEN = new RoundPen(BeamMetrics.BEAM_BLOT_DIAMETER_SS);

    private static final String STEM_LOG_FORMAT = "%.3f";

    private final BeamLine line;
    private final Map<NoteElement, LayoutResult.StemLayout> stems;
    private final List<Shape> beams;

    private BeamLayout(
        BeamLine line,
        Map<NoteElement, LayoutResult.StemLayout> stems,
        List<Shape> beams) {

        this.line = line;
        this.stems = Map.copyOf(stems);
        this.beams = List.copyOf(beams);
    }

    /** @param beam a beam of the line of {@code lineColumns} */
    static BeamLayout scored(Beam beam, LineColumns lineColumns) {
        var members = beam.members();
        var memberCount = members.size();
        var stemDirection = beam.direction();

        if (LogUtils.isTracingBeams(LOG)) {
            LOG.debug(
                "--- beam elements {}..{} ---",
                beam.requireAnchorElementIndex(),
                beam.requireEndElementIndex());
        }

        // Only members are stems here, so a grace note's pitch never tilts the beam, skews
        // the concaveness test, or dilutes the forced fraction.
        var stemInputs = new ArrayList<BeamScoring.StemInput>(memberCount);

        for (var i = 0; i < memberCount; i++) {
            var element = members.get(i).note();
            var staffPosition = element.getStaffPosition();
            var forced = element.stemCountsAsForcedInBeam();

            stemInputs.add(new BeamScoring.StemInput(
                lineColumns.stemCenterXSs(element, stemDirection),
                staffPosition,
                element.getType().beamCount(),
                forced));

            if (LogUtils.isTracingBeams(LOG)) {
                LOG.debug(
                    "  scoring input [{}] {} sp={} dir={} beams={} forced={}",
                    i,
                    element.getType(),
                    staffPosition,
                    element.direction(),
                    element.getType().beamCount(),
                    forced);
            }
        }

        var beamLine = BeamLine.outerEdgeOf(BeamScoring.solve(stemInputs, stemDirection), stemDirection);

        return beamLayoutOn(beamLine, beam, lineColumns);
    }

    /**
     * The Y of the two ends of the beam stays as {@code committed} has it, because a second scoring could
     * tilt the beam in another way.
     *
     * @param committed a layout of the line of {@code beam}
     * @param displaced the columns of that layout, moved
     */
    static BeamLayout moved(Beam beam, LayoutResult committed, LineColumns displaced) {
        var committedLayout = committed.requireBeamLayout(beam);
        var committedLine = committedLayout.line;
        var stemDirection = committedLine.stemDirection();
        var ends = BeamEnds.of(beam);
        var heights = committedLine.endHeights(ends.inkFootprint(stemDirection, committed.lineColumns()));
        var beamLine = BeamLine.through(ends.inkFootprint(stemDirection, displaced), heights, stemDirection);

        return beamLayoutOn(beamLine, beam, displaced);
    }

    private static BeamLayout beamLayoutOn(BeamLine beamLine, Beam beam, LineColumns lineColumns) {
        var stemDirection = beamLine.stemDirection();
        var members = beam.members();
        var stemLayouts = new HashMap<NoteElement, LayoutResult.StemLayout>();

        // Only members run to the beam: a grace note's stem stops at its own length, so
        // it is left to the unbeamed stems of the line rather than measured here.
        for (var i = 0; i < members.size(); i++) {
            var member = members.get(i);
            var element = member.note();
            var beamYSs = beamLine.outerEdgeYSs(
                BeamLevel.EIGHTH, lineColumns.stemCenterXSs(element, stemDirection));
            var levelsIn = member.frenchShortening();

            if (LogUtils.isTracingBeams(LOG)) {
                var elementYSs = element.getStaffPosition().toSs();
                var stemLenSs = stemDirection.isUp() ? (elementYSs - beamYSs) : (beamYSs - elementYSs);

                LOG.debug(
                    "  stem [{}] {} sp={} dir={} elementY={} beamY={} stemLen={} french={}",
                    i,
                    element.getType(),
                    element.getStaffPosition(),
                    element.direction(),
                    String.format(STEM_LOG_FORMAT, elementYSs),
                    String.format(STEM_LOG_FORMAT, beamYSs),
                    String.format(STEM_LOG_FORMAT, stemLenSs),
                    levelsIn);
            }

            var drawnInsetSs = HALF_BEAM_THICKNESS_SS + BeamMetrics.levelDistanceSs(levelsIn);
            stemLayouts.put(element, new LayoutResult.StemLayout(beamYSs, drawnInsetSs));
        }

        var outlines = beam.runs().stream()
            .map(run -> outlineOf(beamLine, run.level(), spanOf(run, stemDirection, lineColumns)))
            .toList();

        return new BeamLayout(beamLine, stemLayouts, outlines);
    }

    /** @return from the left to the right end of the beam of {@code run} */
    private static Footprint spanOf(Beam.MemberRun run, Direction stemDirection, LineColumns lineColumns) {
        return switch (run) {
            case Beam.MemberRun.Shared shared -> {
                var members = shared.members();

                yield new BeamEnds(members.getFirst().note(), members.getLast().note())
                    .inkFootprint(stemDirection, lineColumns);
            }
            case Beam.MemberRun.Stub stub -> stubSpanOf(stub, stemDirection, lineColumns);
        };
    }

    private static Footprint stubSpanOf(
        Beam.MemberRun.Stub stub, Direction stemDirection, LineColumns lineColumns) {

        var note = stub.member().note();
        var stem = lineColumns.stemFootprint(note, stemDirection);
        var centerXSs = lineColumns.stemCenterXSs(note, stemDirection);

        return switch (stub.side()) {
            case LEFT -> Footprint.spanning(centerXSs - BeamMetrics.STUB_LENGTH_SS, stem.rightXSs());
            case RIGHT -> Footprint.spanning(stem.xSs(), centerXSs + BeamMetrics.STUB_LENGTH_SS);
        };
    }

    private static Shape outlineOf(BeamLine beamLine, BeamLevel level, Footprint span) {
        // The inset of the corners and the round pen come from LilyPond's Lookup::beam: the pen gives back
        // the extent that the inset takes, so only the corners change. On a slope, the pen gives back a little
        // more. Do not increase the inset to remove that excess, because the beam would then be thinner than
        // LilyPond's. Lookup::beam keeps the Y of the uninset corner, which makes a beam as short as a stub
        // steeper than the shared beam. Here the Y is read at the moved X, so every beam of the group is
        // parallel.
        var insetSs = BLOT_PEN.reachSs();
        var leftXSs = span.xSs() + insetSs;
        var rightXSs = span.rightXSs() - insetSs;
        var outerInsetSs = beamLine.towardNoteheadsSs(insetSs);
        var innerInsetSs = beamLine.depthSs() - outerInsetSs;
        var leftYSs = beamLine.outerEdgeYSs(level, leftXSs);
        var rightYSs = beamLine.outerEdgeYSs(level, rightXSs);

        var interior = new Path2D.Double();
        interior.moveTo(leftXSs, leftYSs + outerInsetSs);
        interior.lineTo(rightXSs, rightYSs + outerInsetSs);
        interior.lineTo(rightXSs, rightYSs + innerInsetSs);
        interior.lineTo(leftXSs, leftYSs + innerInsetSs);
        interior.closePath();

        return BLOT_PEN.inkOf(interior);
    }

    /**
     * Returns one closed outline for each run of {@link Beam#runs()}, in layout space. Fill an outline and
     * never stroke it.
     *
     * @return an unmodifiable list, never empty
     * @invariant the long edges of an outline lie on the outer and the inner edge of the beam at its level,
     *     which are {@link BeamMetrics#BEAM_THICKNESS_SS} apart, measured vertically. A horizontal outline does
     *     not pass them. On a slope, the round pen passes each one by at most {@code (1 / cos(angle) - 1) / 2}
     *     times {@link BeamMetrics#BEAM_BLOT_DIAMETER_SS}, as LilyPond's does
     * @invariant the tip of each member's stem ({@link LayoutResult.StemLayout}) lies on the outer edge of the
     *     outermost beam, and the outer edge of each further level lies one
     *     {@link BeamMetrics#BEAM_TRANSLATION_SS} nearer to the note heads
     * @invariant a shared beam goes from the outer edge of its first stem to the outer edge of its last stem
     * @invariant a stub ends {@link BeamMetrics#STUB_LENGTH_SS} from the center of its stem, on its side, and
     *     covers the width of the stem: a right stub starts at the left edge of the stem, and a left stub ends
     *     at the right edge
     * @invariant a stub is parallel to the shared beam
     */
    public List<Shape> beamsSs() {
        return beams;
    }

    /** @return the box of the ink of every beam of the group, without the stems; a new rectangle for each call */
    public Rectangle2D boundsSs() {
        // An empty Rectangle2D.Double is the point (0, 0), so a union that starts from one reaches to the
        // origin of the line.
        var bounds = beams.getFirst().getBounds2D();

        for (var beam : beams) {
            bounds.add(beam.getBounds2D());
        }

        return bounds;
    }

    /** @return the stem of each member of the group; unmodifiable */
    Map<NoteElement, LayoutResult.StemLayout> stems() {
        return stems;
    }

    /**
     * The outer edge of the outermost beam of a group: a straight line, on which each member's stem has its
     * tip, at the stem's center.
     *
     * @param stemDirection the direction of every stem of the group
     * @param slope         the change of Y per unit of X
     */
    private record BeamLine(Direction stemDirection, double originXSs, double originYSs, double slope) {

        /** The Y of a beam line at the left and at the right end of a span of X. */
        private record EndHeights(double leftYSs, double rightYSs) {}

        /** @param stemDirection the one that {@code solvedBeam} was solved for */
        static BeamLine outerEdgeOf(BeamScoring.SolvedBeam solvedBeam, Direction stemDirection) {
            var startYSs = -solvedBeam.leftYUpSs() + stemDirection.ySign() * HALF_BEAM_THICKNESS_SS;

            return new BeamLine(stemDirection, solvedBeam.leftEndXSs(), startYSs, -solvedBeam.slopeYUp());
        }

        static BeamLine through(Footprint span, EndHeights heights, Direction stemDirection) {
            var riseSs = heights.rightYSs() - heights.leftYSs();

            return new BeamLine(stemDirection, span.xSs(), heights.leftYSs(), riseSs / span.widthSs());
        }

        /** @return the Y, at {@code xSs}, of the edge of the beam at {@code level} that is toward the stem tips */
        double outerEdgeYSs(BeamLevel level, double xSs) {
            var levelsIn = level.number() - BeamLevel.EIGHTH.number();
            var levelYSs = originYSs + towardNoteheadsSs(BeamMetrics.levelDistanceSs(levelsIn));

            return levelYSs + slope * (xSs - originXSs);
        }

        /** @return the Y of a beam's inner edge less that of its outer edge, at any X and level */
        double depthSs() {
            return towardNoteheadsSs(BeamMetrics.BEAM_THICKNESS_SS);
        }

        /** @return the change of Y of a step of {@code distanceSs} toward the note heads */
        double towardNoteheadsSs(double distanceSs) {
            return stemDirection.opposite().ySign() * distanceSs;
        }

        EndHeights endHeights(Footprint span) {
            return new EndHeights(
                outerEdgeYSs(BeamLevel.EIGHTH, span.xSs()), outerEdgeYSs(BeamLevel.EIGHTH, span.rightXSs()));
        }
    }
}
