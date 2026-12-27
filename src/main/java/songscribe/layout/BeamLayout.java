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

    // Not the drawn beam thickness, which is BeamMetrics.BEAM_THICKNESS_SS. With the two bounds of the
    // factor, this gives the least and the greatest addition to that thickness, so the use of the beam
    // thickness here changes every beam.
    private static final double THICKENING_BASE_SS = 0.4;

    private static final double MIN_BEAM_THICKENING_FACTOR = 1.033;
    private static final double MAX_BEAM_THICKENING_FACTOR = 1.088;

    private static final double HALF_BEAM_THICKNESS_SS = BeamMetrics.BEAM_THICKNESS_SS / 2.0;

    private static final String STEM_LOG_FORMAT = "%.3f";

    private final BeamStack stack;
    private final Map<NoteElement, LayoutResult.StemLayout> stems;

    private BeamLayout(BeamStack stack, Map<NoteElement, LayoutResult.StemLayout> stems) {
        this.stack = stack;
        this.stems = Map.copyOf(stems);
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
        var stack = new BeamStack(beamLine, stemDirection, thickeningSsAt(beamLine.slope()));

        return beamLayoutOn(stack, members, lineColumns);
    }

    /**
     * The Y of the two ends of the beam stays as {@code committed} has it, because a second scoring could
     * tilt the beam in another way. The thickening of the beam stays too, because one computed from the
     * new slope would move the inner beams and the drawn stem ends vertically, which
     * {@link LayoutEngine#displaced} forbids.
     *
     * @param committed a layout of the line of {@code beam}
     * @param displaced the columns of that layout, moved
     */
    static BeamLayout moved(Beam beam, LayoutResult committed, LineColumns displaced) {
        var committedStack = committed.requireBeamLayout(beam).stack;
        var direction = committedStack.direction();
        var ends = BeamEnds.of(beam);
        var heights = committedStack.line().endHeights(ends.inkFootprint(direction, committed));
        var beamLine = BeamLine.through(ends.inkFootprint(direction, displaced), heights);

        return beamLayoutOn(committedStack.withLine(beamLine), beam.members(), displaced);
    }

    private static double thickeningSsAt(double slope) {
        // Raster aliasing makes an angled beam look thinner, by the cosine of its angle. The lower bound
        // is above 1, so a level beam is thickened too.
        var angle = Math.atan(slope);
        var factor = Math.clamp(
            1.0 / Math.cos(angle), MIN_BEAM_THICKENING_FACTOR, MAX_BEAM_THICKENING_FACTOR);

        return THICKENING_BASE_SS * (factor - 1.0);
    }

    private static BeamLayout beamLayoutOn(
        BeamStack stack, List<Beam.Member> members, LineColumns lineColumns) {

        var stemDirection = stack.direction();
        var stemLayouts = new HashMap<NoteElement, LayoutResult.StemLayout>();

        // Only members run to the beam: a grace note's stem stops at its own length, so
        // it is left to the unbeamed stems of the line rather than measured here.
        for (var i = 0; i < members.size(); i++) {
            var member = members.get(i);
            var element = member.note();
            var beamYSs = stack.line().yAtSs(lineColumns.stemCenterXSs(element, stemDirection));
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

            stemLayouts.put(element, new LayoutResult.StemLayout(beamYSs, stack.stemInsetSs(levelsIn)));
        }

        return new BeamLayout(stack, stemLayouts);
    }

    /** @return the direction every stem of the group points ({@link Beam#direction()}) */
    public Direction direction() {
        return stack.direction();
    }

    /** @return the stem of each member of the group; unmodifiable */
    public Map<NoteElement, LayoutResult.StemLayout> stems() {
        return stems;
    }

    /** @return the Y, at {@code xSs}, of the edge of the beam at {@code level} that is toward the stem tips */
    public double outerEdgeYSs(BeamLevel level, double xSs) {
        // The primary beam sits on the stem tip; each level further in steps one translation
        // toward the noteheads.
        var translationsFromTip = level.number() - BeamLevel.EIGHTH.number();

        return stack.line().yAtSs(xSs)
            + direction().opposite().ySign() * translationsFromTip
            * BeamMetrics.beamTranslationSs(stack.thickeningSs());
    }

    /** @return the Y, at {@code xSs}, of the edge of the beam at {@code level} that is toward the note heads */
    public double innerEdgeYSs(BeamLevel level, double xSs) {
        return outerEdgeYSs(level, xSs) + depthSs();
    }

    /** @return the Y of a beam's inner edge less that of its outer edge, at any X and level */
    private double depthSs() {
        return direction().opposite().ySign() * (BeamMetrics.BEAM_THICKNESS_SS + stack.thickeningSs());
    }

    /**
     * The stacked beams of a group, without its stems.
     *
     * @param direction    the direction every stem of the group points
     * @param thickeningSs what is added to {@link BeamMetrics#BEAM_THICKNESS_SS}
     */
    private record BeamStack(BeamLine line, Direction direction, double thickeningSs) {

        BeamStack withLine(BeamLine newLine) {
            return new BeamStack(newLine, direction, thickeningSs);
        }

        private double stemInsetSs(int levelsIn) {
            return HALF_BEAM_THICKNESS_SS + thickeningSs / 2.0
                + levelsIn * BeamMetrics.beamTranslationSs(thickeningSs);
        }
    }

    /**
     * The outer edge of a beam group's outermost beam: a straight line. Each member's stem ends on it at
     * the stem's center.
     *
     * @param slope the change of Y per unit of X
     */
    private record BeamLine(double originXSs, double originYSs, double slope) {

        /** The Y of a beam line at the left and at the right end of a span of X. */
        private record EndHeights(double leftYSs, double rightYSs) {}

        /** @param stemDirection the one that {@code solvedBeam} was solved for */
        static BeamLine outerEdgeOf(BeamScoring.SolvedBeam solvedBeam, Direction stemDirection) {
            var startYSs = -solvedBeam.leftYUpSs() + stemDirection.ySign() * HALF_BEAM_THICKNESS_SS;

            return new BeamLine(solvedBeam.leftEndXSs(), startYSs, -solvedBeam.slopeYUp());
        }

        static BeamLine through(Footprint span, EndHeights heights) {
            var riseSs = heights.rightYSs() - heights.leftYSs();

            return new BeamLine(span.xSs(), heights.leftYSs(), riseSs / span.widthSs());
        }

        double yAtSs(double xSs) {
            return originYSs + slope * (xSs - originXSs);
        }

        EndHeights endHeights(Footprint span) {
            return new EndHeights(yAtSs(span.xSs()), yAtSs(span.rightXSs()));
        }
    }
}
