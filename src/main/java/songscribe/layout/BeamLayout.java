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

    private static final double THICKENING_BASE_SS = 0.4;

    private static final double MIN_BEAM_THICKENING_FACTOR = 1.033;
    private static final double MAX_BEAM_THICKENING_FACTOR = 1.088;

    private static final double HALF_BEAM_THICKNESS_SS = BeamMetrics.BEAM_THICKNESS_SS / 2.0;

    private static final String STEM_LOG_FORMAT = "%.3f";

    private final BeamLine line;
    private final Direction direction;
    private final double thickeningSs;
    private final Map<NoteElement, LayoutResult.StemLayout> stems;

    private BeamLayout(
        BeamLine line, Direction direction, double thickeningSs, Map<NoteElement, LayoutResult.StemLayout> stems) {

        this.line = line;
        this.direction = direction;
        this.thickeningSs = thickeningSs;
        this.stems = Map.copyOf(stems);
    }

    static BeamLayout scored(Beam beam, LineColumns lineColumns) {
        var members = beam.members();
        var memberCount = members.size();
        var stemDirection = beam.direction();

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

        if (LogUtils.isTracingBeams(LOG)) {
            LOG.debug(
                "--- beam elements {}..{} ---",
                beam.requireAnchorElementIndex(),
                beam.requireEndElementIndex());
        }

        var beamLine = BeamLine.outerEdgeOf(BeamScoring.solve(stemInputs, stemDirection), stemDirection);

        return beamLayoutOn(beamLine, beam, thickeningSsAt(beamLine.slope()), lineColumns);
    }

    /**
     * Keeps the Y of the two ends and the thickening that {@code beam} has in {@code committed}. The ends
     * stay because a second scoring could tilt the beam in another way. The thickening stays because one
     * computed from the new slope would move the inner beams and the drawn stem ends vertically, which
     * {@link LayoutEngine#displaced} forbids.
     *
     * @param committed a layout of the line of {@code beam}
     * @param displaced the columns of that layout, moved
     */
    static BeamLayout moved(Beam beam, LayoutResult committed, LineColumns displaced) {
        var committedLayout = committed.requireBeamLayout(beam);
        var direction = committedLayout.direction;
        var ends = BeamEnds.of(beam);
        var heights = committedLayout.line.endHeights(ends.inkFootprint(direction, committed));
        var beamLine = BeamLine.through(ends.inkFootprint(direction, displaced), heights);

        return beamLayoutOn(beamLine, beam, committedLayout.thickeningSs, displaced);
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
        BeamLine beamLine, Beam beam, double thickeningSs, LineColumns lineColumns) {

        var stemDirection = beam.direction();
        var members = beam.members();
        var stemLayouts = new HashMap<NoteElement, LayoutResult.StemLayout>();

        // Only members run to the beam: a grace note's stem stops at its own length, so
        // it is left to the unbeamed stems of the line rather than measured here.
        for (var i = 0; i < members.size(); i++) {
            var member = members.get(i);
            var element = member.note();
            var beamYSs = beamLine.yAtSs(lineColumns.stemCenterXSs(element, stemDirection));

            // Stored in the layout so that a paint only reads it.
            var frenchShorteningLevels = member.frenchShortening();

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
                    frenchShorteningLevels);
            }

            stemLayouts.put(element, new LayoutResult.StemLayout(beamYSs, frenchShorteningLevels));
        }

        return new BeamLayout(beamLine, stemDirection, thickeningSs, stemLayouts);
    }

    public BeamLine line() {
        return line;
    }

    /** @return the direction every stem of the group points ({@link Beam#direction()}) */
    public Direction direction() {
        return direction;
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

        return line.yAtSs(xSs)
            + direction.opposite().ySign() * translationsFromTip * BeamMetrics.beamTranslationSs(thickeningSs);
    }

    /** @return the Y, at {@code xSs}, of the edge of the beam at {@code level} that is toward the note heads */
    public double innerEdgeYSs(BeamLevel level, double xSs) {
        return outerEdgeYSs(level, xSs) + depthSs();
    }

    /** @return the Y of a beam's inner edge less that of its outer edge, at any X and level */
    private double depthSs() {
        return direction.opposite().ySign() * (BeamMetrics.BEAM_THICKNESS_SS + thickeningSs);
    }

    /**
     * A stem drawn this far short of its tip ends at the center of the beam that lies
     * {@link LayoutResult.StemLayout#frenchShorteningLevels} levels in from the primary one, at any
     * thickening, so it does not show past the outer edge of an angled beam.
     *
     * @param stem the layout of a member of this beam
     */
    public double stemInsetSs(LayoutResult.StemLayout stem) {
        return HALF_BEAM_THICKNESS_SS + thickeningSs / 2.0
            + stem.frenchShorteningLevels() * BeamMetrics.beamTranslationSs(thickeningSs);
    }

    /**
     * The outer edge of a beam group's outermost beam: a straight line. Each member's stem ends on it at
     * the stem's center.
     *
     * @param originXSs the beam's left end, the outer edge of its first stem
     * @param slope     the change of Y per unit of X
     */
    public record BeamLine(double originXSs, double originYSs, double slope) {

        /** The Y of a beam line at the left and at the right end of a span of X. */
        record EndHeights(double leftYSs, double rightYSs) {}

        /** @param stemDirection the one that {@code solvedBeam} was solved for */
        static BeamLine outerEdgeOf(BeamScoring.SolvedBeam solvedBeam, Direction stemDirection) {
            var startYSs = -solvedBeam.leftYUpSs() + stemDirection.ySign() * HALF_BEAM_THICKNESS_SS;

            return new BeamLine(solvedBeam.leftEndXSs(), startYSs, -solvedBeam.slopeYUp());
        }

        static BeamLine through(Footprint span, EndHeights heights) {
            var riseSs = heights.rightYSs() - heights.leftYSs();

            return new BeamLine(span.xSs(), heights.leftYSs(), riseSs / span.widthSs());
        }

        public double yAtSs(double xSs) {
            return originYSs + slope * (xSs - originXSs);
        }

        EndHeights endHeights(Footprint span) {
            return new EndHeights(yAtSs(span.xSs()), yAtSs(span.rightXSs()));
        }
    }
}
