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

import java.util.Arrays;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.Direction;
import songscribe.engraving.BeamMetrics;
import songscribe.engraving.EngravingConstants;
import songscribe.engraving.Staff;
import songscribe.engraving.StaffPosition;
import songscribe.engraving.StemMetrics;
import songscribe.error.RuntimeError;
import songscribe.util.LogUtils;

/**
 * Port of LilyPond's beam-positioning pipeline ({@code Beam_scoring_problem}),
 * as a pure-math, layout-state-free computation.
 *
 * <p>Inside this class Y grows upward from the middle staff line, in staff spaces, as in
 * LilyPond.
 *
 * <p>Deliberate simplifications relative to LilyPond: no knees, no cross-staff
 * beams, no collision avoidance (beams score only against staff lines), no
 * tremolos, no broken beams, {@code length-fraction = 1}, and single noteheads
 * (no chords).
 */
final class BeamScoring {

    private static final Logger LOG = LoggerFactory.getLogger(BeamScoring.class);

    private static final String LOG_NUMBER_FORMAT = "%.3f";

    /**
     * How far past the stem-length feasibility bound the beam is placed when the unquanted
     * position violates it (LilyPond's {@code point_in_interval}).
     */
    private static final double FEASIBLE_POINT_INSET_SS = 2.0;

    /**
     * LilyPond's grob defaults ({@code scm/define-grobs.scm}). Each array is indexed by
     * {@code beamCount - 1} with LilyPond's {@code robust_list_ref} clamp-to-last behavior.
     */
    private static final class GrobDefaults {

        /** {@code beamed-lengths}. */
        private static final double[] BEAMED_LENGTHS_SS = { 3.26, 3.5, 3.6 };

        /** {@code beamed-minimum-free-lengths}. */
        private static final double[] BEAMED_MINIMUM_FREE_LENGTHS_SS = { 1.83, 1.5, 1.25 };

        /** {@code beamed-extreme-minimum-free-lengths}: LilyPond defines only two entries. */
        private static final double[] BEAMED_EXTREME_MINIMUM_FREE_LENGTHS_SS = { 2.0, 1.25 };

        /** {@code beamed-stem-shorten}. */
        private static final double[] BEAMED_STEM_SHORTEN_SS = { 1.0, 0.5, 0.25 };

        private GrobDefaults() {
        }
    }

    /** LilyPond's quant scoring parameters ({@code Beam_quant_parameters::fill}, {@code beam-quanting.cc}). */
    private static final class QuantParameters {

        private static final int REGION_SIZE = 2;

        private static final double BEAM_EPS = 1e-3;

        private static final double SECONDARY_BEAM_DEMERIT = 10.0;
        private static final double STEM_LENGTH_DEMERIT_FACTOR = 5.0;
        private static final double HORIZONTAL_INTER_QUANT_PENALTY = 500.0;
        private static final double STEM_LENGTH_LIMIT_PENALTY = 5000.0;
        private static final double DAMPING_DIRECTION_PENALTY = 800.0;
        private static final double HINT_DIRECTION_PENALTY = 20.0;
        private static final double MUSICAL_DIRECTION_FACTOR = 400.0;
        private static final double IDEAL_SLOPE_FACTOR = 10.0;
        private static final double ROUND_TO_ZERO_SLOPE = 0.02;

        private QuantParameters() {
        }
    }

    /** Tuning values that LilyPond writes as bare literals inside its scorers. */
    private static final class ScorerLiterals {

        private static final double SHRINK_EXTRA_WEIGHT_FACTOR = 1.5;

        private static final double INITIAL_DEMERIT_SCALE = 1000.0;

        private static final double QUANT_RANGE_PADDING_SS = 0.5;

        private static final double FORBIDDEN_QUANT_FUDGE_FACTOR = 2.2;

        private static final double FORBIDDEN_QUANT_FIXED_DEMERIT = 0.39;

        private static final double HORIZONTAL_INTER_QUANT_TOLERANCE_SS = 0.01;

        private ScorerLiterals() {
        }
    }

    /** LilyPond's slope damping and concaveness ({@code beam-quanting.cc} {@code slope_damping}). */
    private static final class SlopeDamping {

        private static final double SLOPE_DAMPING_COEFFICIENT = 0.6;
        private static final double DAMPING = 1.0;

        private static final double CONCAVE_FORCE_FLAT = 10000.0;

        private SlopeDamping() {
        }
    }

    /** The quant offsets: where a beam may sit relative to a staff line. */
    private static final class QuantOffsets {

        /** Beam center sits on a staff line. */
        private static final double STRADDLE_SS = 0.0;

        /** Beam sits on top of a staff line. */
        private static final double SIT_SS =
            (BeamMetrics.BEAM_THICKNESS_SS - EngravingConstants.STAFF_LINE_THICKNESS_SS) / 2.0;

        /** Beam center sits between two staff lines. */
        private static final double INTER_SS = 0.5;

        /** Beam hangs below a staff line. */
        private static final double HANG_SS = Staff.LINE_SPACING_SS - SIT_SS;

        private QuantOffsets() {
        }
    }

    /**
     * One stem of the beam group.
     *
     * @param xSs       the X of the stem's center in staff spaces, on the same origin for every stem
     * @param head      the notehead's staff position, Y down as the layout keeps it
     * @param beamCount the number of beams on the stem, at least 1
     * @param forced    the head is off the middle line and the stem points away from its natural
     *                  direction, as {@link songscribe.dom.NoteElement#stemCountsAsForcedInBeam()}
     *                  answers
     */
    record StemInput(double xSs, StaffPosition head, int beamCount, boolean forced) {}

    /**
     * The solved beam. The beam's ends are the outer edges of its first and last stems, as the
     * ends of LilyPond's {@code Beam.positions} are.
     *
     * @param leftEndXSs the X of the beam's left end, on the origin of {@link StemInput#xSs}
     * @param leftYUpSs  the Y of the center of the beam farthest from the noteheads at the beam's
     *                   left end, Y up from the middle staff line
     * @param slopeYUp   the beam's slope, Y up per X
     */
    record SolvedBeam(double leftEndXSs, double leftYUpSs, double slopeYUp) {}

    /**
     * One stem in scoring space (Y-up ss): its center's X from the beam's left end, its head, and
     * the ideal and shortest beam-side ends.
     */
    private record Stem(double xSs, StaffPosition head, double idealYUpSs, double shortestYUpSs) {

        double headYUpSs() {
            return -head.toSs();
        }

        int headHalfPosYUp() {
            return -head.value();
        }
    }

    /**
     * A beam position: the Y of the center of the beam farthest from the noteheads, at the beam's
     * left and right ends, in scoring space (Y-up ss).
     */
    private record BeamPosition(double leftYUpSs, double rightYUpSs) {

        double dy() {
            return rightYUpSs - leftYUpSs;
        }
    }

    /**
     * The beam position before quanting, and the slope the notes ask for, which damping and the
     * feasibility shift do not change.
     */
    private record UnquantedPosition(BeamPosition position, double musicalDy) {}

    private final int directionSign;

    private final double forcedFraction;

    private final int maxBeamCount;

    private final double leftEndXSs;

    /** The beam's width, from the outer edge of the first stem to that of the last. */
    private final double xSpan;

    private final int stemCount;
    private final List<Stem> stems;

    private final int edgeBeamCountLeft;

    private final int edgeBeamCountRight;

    private final double extraDemerit;

    private final double idealLengthSs;
    private final double minimumLengthSs;
    private final double idealFloorSs;
    private final double stemShortenSs;

    private BeamScoring(List<StemInput> inputs, Direction direction) {
        directionSign = direction.sign();

        stemCount = inputs.size();

        var count = 1;
        var forcedCount = 0;

        for (var input : inputs) {
            count = Math.max(count, input.beamCount());

            if (input.forced()) {
                forcedCount++;
            }
        }

        maxBeamCount = count;
        forcedFraction = (double) forcedCount / stemCount;
        edgeBeamCountLeft = inputs.getFirst().beamCount();
        edgeBeamCountRight = inputs.getLast().beamCount();
        extraDemerit = QuantParameters.SECONDARY_BEAM_DEMERIT / Math.max(edgeBeamCountLeft, edgeBeamCountRight);

        // Not the stem's own beam count: LilyPond feeds calc_stem_info
        // Beam::get_direction_beam_count, the group's maximum for this direction.
        // Its comment in stem.cc gives the reason — "a8[ a32] must be horizontal"
        // — and only that shared count makes the ideal ends of equal-pitch edge
        // stems agree, which is what lets least_squares_positions see dy == 0.
        var heightOfBeams = BeamMetrics.beamStackHeightSs(maxBeamCount);
        var halfBeamThickness = BeamMetrics.BEAM_THICKNESS_SS / 2.0;

        // Stems only extend to the center of the beam, hence the half-thickness terms.
        idealLengthSs = Math.max(
            entryOrLast(GrobDefaults.BEAMED_LENGTHS_SS, maxBeamCount - 1) - halfBeamThickness,
            entryOrLast(GrobDefaults.BEAMED_MINIMUM_FREE_LENGTHS_SS, maxBeamCount - 1) + heightOfBeams - halfBeamThickness
        );
        minimumLengthSs = entryOrLast(GrobDefaults.BEAMED_EXTREME_MINIMUM_FREE_LENGTHS_SS, maxBeamCount - 1)
            + heightOfBeams
            - halfBeamThickness;

        // The lowest beam of an (UP) beam must never be lower than the second staff line.
        idealFloorSs = -Staff.LINE_SPACING_SS - BeamMetrics.BEAM_THICKNESS_SS + heightOfBeams;

        stemShortenSs = entryOrLast(GrobDefaults.BEAMED_STEM_SHORTEN_SS, maxBeamCount - 1) * forcedFraction;

        // LilyPond's x_span_ is the beam's X-positions (Beam::calc_x_positions in beam.cc), which
        // run from the outer edge of the first stem to the outer edge of the last, and
        // Beam_scoring_problem measures every stem from its left end.
        var halfStemWidth = StemMetrics.halfWidthSs();
        var beamLeftEndXSs = inputs.getFirst().xSs() - halfStemWidth;
        leftEndXSs = beamLeftEndXSs;
        stems = inputs.stream().map(input -> stemFor(input, beamLeftEndXSs)).toList();
        xSpan = inputs.getLast().xSs() + halfStemWidth - beamLeftEndXSs;
    }

    /**
     * Port of {@code Stem::calc_stem_info} with {@code staff_space = 1}, {@code length-fraction = 1},
     * no tremolo, no {@code no-stem-extend} and no knee.
     */
    private Stem stemFor(StemInput input, double beamLeftEndXSs) {
        var head = input.head();

        // Direction-multiplied space: positive is "away from the notehead".
        var noteStart = -head.toSs() * directionSign;
        var idealY = noteStart + idealLengthSs;

        // The highest beam of an (UP) beam must never be lower than the middle staff line…
        idealY = Math.max(idealY, 0.0);
        // …and its lowest beam must never be lower than the second staff line.
        idealY = Math.max(idealY, idealFloorSs);

        idealY -= stemShortenSs;

        return new Stem(input.xSs() - beamLeftEndXSs, head, idealY * directionSign, (noteStart + minimumLengthSs) * directionSign);
    }

    private static double entryOrLast(double[] values, int index) {
        return values[Math.clamp(index, 0, values.length - 1)];
    }

    private UnquantedPosition computeUnquantedPosition() {
        var leastSquares = leastSquaresPosition();
        logStage("leastSquares", leastSquares);
        var damped = dampSlope(leastSquares);
        logStage("dampSlope", damped);
        var shifted = shiftRegionToValid(damped);
        logStage("shiftRegionToValid", shifted);
        return shifted;
    }

    private void logStage(String stage, UnquantedPosition unquanted) {
        if (!LogUtils.isTracingBeams(LOG)) {
            return;
        }

        var position = unquanted.position();
        var dy = position.dy();
        LOG.debug(
            "  after {}: left={} right={} dy={} slope={} musicalDy={}",
            stage,
            formatted(position.leftYUpSs()),
            formatted(position.rightYUpSs()),
            formatted(dy),
            formatted(dy / xSpan),
            formatted(unquanted.musicalDy())
        );
    }

    private static String formatted(double value) {
        return String.format(LOG_NUMBER_FORMAT, value);
    }

    private UnquantedPosition leastSquaresPosition() {
        var idealLeft = stems.getFirst().idealYUpSs();
        var idealRight = stems.getLast().idealYUpSs();

        if (idealRight - idealLeft == 0.0) {
            var chordDy = stems.getLast().headYUpSs() - stems.getFirst().headYUpSs();
            BeamPosition position;

            // Simple two-stem beams whose stems both reach the middle line get an
            // artificial slope, since the ideal positions cannot express one.
            if (idealLeft == 0.0 && stemCount == 2 && chordDy != 0.0) {
                var half = BeamMetrics.BEAM_THICKNESS_SS / 2.0;
                var towardHigherHead = chordDy > 0.0;
                position = new BeamPosition(towardHigherHead ? -half : half, towardHigherHead ? half : -half);
            } else {
                position = new BeamPosition(idealLeft, idealRight);
            }

            return new UnquantedPosition(position, position.dy());
        }

        var fit = minimiseLeastSquares();
        var dy = atLeastSmallestQuant(fit.slope() * xSpan);

        return new UnquantedPosition(new BeamPosition(fit.offset(), fit.offset() + dy), dy);
    }

    private record LeastSquaresFit(double slope, double offset) {}

    private LeastSquaresFit minimiseLeastSquares() {
        var sx = 0.0;
        var sy = 0.0;
        var sqx = 0.0;
        var sxy = 0.0;

        for (var stem : stems) {
            var stemX = stem.xSs();
            var idealY = stem.idealYUpSs();
            sx += stemX;
            sy += idealY;
            sqx += stemX * stemX;
            sxy += stemX * idealY;
        }

        double count = stemCount;
        var den = count * sqx - sx * sx;
        var slope = (count * sxy - sx * sy) / den;
        return new LeastSquaresFit(slope, (sy - slope * sx) / count);
    }

    private static double atLeastSmallestQuant(double dy) {
        var smallestQuant = Math.min(Math.min(QuantOffsets.SIT_SS, QuantOffsets.INTER_SS), QuantOffsets.HANG_SS);
        return Math.signum(dy) * Math.max(Math.abs(dy), smallestQuant);
    }

    private UnquantedPosition dampSlope(UnquantedPosition unquanted) {
        var leftY = unquanted.position().leftYUpSs();
        var rightY = unquanted.position().rightYUpSs();
        var musicalDy = unquanted.musicalDy();
        var damping = SlopeDamping.DAMPING;
        var concaveness = concaveness();
        var forcedFlat = concaveness >= SlopeDamping.CONCAVE_FORCE_FLAT;

        if (forcedFlat) {
            leftY = rightY;
            musicalDy = 0.0;
            damping = 0.0;
        }

        if (LogUtils.isTracingBeams(LOG)) {
            LOG.debug(
                "  concaveness={} forcedFlat={} (>= {} forces flat)",
                formatted(concaveness),
                forcedFlat,
                formatted(SlopeDamping.CONCAVE_FORCE_FLAT)
            );
        }

        if (damping != 0.0) {
            var dy = rightY - leftY;
            var slope = SlopeDamping.SLOPE_DAMPING_COEFFICIENT * Math.tanh(dy / xSpan) / (damping + concaveness);
            var dampedDy = atLeastSmallestQuant(slope * xSpan);

            leftY += (dy - dampedDy) / 2.0;
            rightY -= (dy - dampedDy) / 2.0;

            if (LogUtils.isTracingBeams(LOG)) {
                LOG.debug("  damping: dy {} -> {}", formatted(dy), formatted(dampedDy));
            }
        }

        return new UnquantedPosition(new BeamPosition(leftY, rightY), musicalDy);
    }

    private double concaveness() {
        if (stemCount <= 2) {
            return 0.0;
        }

        var headHalfPositions = stems.stream().mapToInt(Stem::headHalfPosYUp).toArray();
        var singleNotesConcave = isConcaveSingleNotes(headHalfPositions, directionSign);

        if (LogUtils.isTracingBeams(LOG)) {
            LOG.debug(
                "  headPositions={} isConcaveSingleNotes={}",
                Arrays.toString(headHalfPositions),
                singleNotesConcave
            );
        }

        if (singleNotesConcave) {
            return SlopeDamping.CONCAVE_FORCE_FLAT;
        }

        return positionsConcaveness(headHalfPositions, directionSign);
    }

    /** A beam is concave when the middle notes get closer to the beam than the outer notes do. */
    private static boolean isConcaveSingleNotes(int[] positions, int beamDir) {
        var last = positions.length - 1;
        var coveringDown = Math.min(positions[0], positions[last]);
        var coveringUp = Math.max(positions[0], positions[last]);

        // Notes above and below the interval covered by the 1st and last note.
        var above = false;
        var below = false;

        for (var i = 1; i < last; i++) {
            above = above || positions[i] > coveringUp;
            below = below || positions[i] < coveringDown;
        }

        if (above && below) {
            return true;
        }

        // A note as close or closer to the beam than begin and end, but reached in
        // the opposite direction from the overall last-first dy.
        var dy = positions[last] - positions[0];
        var closest = Math.max(beamDir * positions[last], beamDir * positions[0]);

        for (var i = 2; i < last; i++) {
            var innerDy = positions[i] - positions[i - 1];

            if (Integer.signum(innerDy) != Integer.signum(dy)
                && (beamDir * positions[i] >= closest || beamDir * positions[i - 1] >= closest)) {
                return true;
            }
        }

        var allCloser = true;

        for (var i = 1; allCloser && i < last; i++) {
            allCloser = beamDir * positions[i] > closest;
        }

        return allCloser;
    }

    private static double positionsConcaveness(int[] positions, int beamDir) {
        var last = positions.length - 1;
        double dy = positions[last] - positions[0];
        var slope = dy / last;
        var concaveness = 0.0;

        for (var i = 1; i < last; i++) {
            var lineY = slope * i + positions[0];
            concaveness += Math.max(beamDir * (positions[i] - lineY), 0.0);
        }

        concaveness /= positions.length;

        // For dy = 0 the slope is 0 anyway, so the scaling hardly matters.
        if (dy != 0.0) {
            concaveness /= Math.abs(dy);
        }

        return concaveness;
    }

    /**
     * Port of {@code shift_region_to_valid} without the collision minefield, since beams here never
     * collide with anything but staff lines.
     */
    private UnquantedPosition shiftRegionToValid(UnquantedPosition unquanted) {
        var position = unquanted.position();
        var beamDy = position.dy();
        var slope = beamDy / xSpan;

        // Intersection over stems of the half-line of feasible left-end Y values;
        // it is bounded on the side opposite the stem direction.
        var firstStem = stems.getFirst();
        var feasibleBound = firstStem.shortestYUpSs() - slope * firstStem.xSs();

        for (var stem : stems.subList(1, stemCount)) {
            var leftYBound = stem.shortestYUpSs() - slope * stem.xSs();
            feasibleBound = directionSign > 0
                ? Math.max(feasibleBound, leftYBound)
                : Math.min(feasibleBound, leftYBound);
        }

        var leftY = position.leftYUpSs();
        var violates = directionSign > 0 ? leftY < feasibleBound : leftY > feasibleBound;

        if (!violates) {
            return unquanted;
        }

        // Not the bound itself: LilyPond's point_in_interval steps
        // FEASIBLE_POINT_INSET_SS into the feasible half-line, away from the
        // noteheads (which is the +directionSign side).
        var shiftedLeftY = feasibleBound + directionSign * FEASIBLE_POINT_INSET_SS;
        return new UnquantedPosition(new BeamPosition(shiftedLeftY, shiftedLeftY + beamDy), unquanted.musicalDy());
    }

    private record Demerits(
        double initial,
        double stemLengths,
        double slopeDirection,
        double slopeMusical,
        double slopeIdeal,
        double horizontalInter,
        double forbiddenQuants
    ) {

        double total() {
            return initial
                + stemLengths
                + slopeDirection
                + slopeMusical
                + slopeIdeal
                + horizontalInter
                + forbiddenQuants;
        }

        @Override
        public String toString() {
            var format = "stemLen=" + LOG_NUMBER_FORMAT
                + " slopeDir=" + LOG_NUMBER_FORMAT
                + " slopeMus=" + LOG_NUMBER_FORMAT
                + " slopeIdeal=" + LOG_NUMBER_FORMAT
                + " horizInter=" + LOG_NUMBER_FORMAT
                + " forbidden=" + LOG_NUMBER_FORMAT
                + " initial=" + LOG_NUMBER_FORMAT;

            return String.format(
                format,
                stemLengths,
                slopeDirection,
                slopeMusical,
                slopeIdeal,
                horizontalInter,
                forbiddenQuants,
                initial
            );
        }
    }

    private record Candidate(BeamPosition position, Demerits demerits) {}

    /**
     * @return the bound on that edge's candidate Y — a lower bound for stems up, an upper bound
     *         for stems down
     */
    private double quantBound(double headYUpSs, int beamCount) {
        var widen = ScorerLiterals.QUANT_RANGE_PADDING_SS
            + (beamCount - 1) * BeamMetrics.BEAM_TRANSLATION_SS
            + BeamMetrics.BEAM_THICKNESS_SS / 2.0;
        return headYUpSs + directionSign * widen;
    }

    private boolean withinQuantRange(double y, double bound) {
        return directionSign > 0 ? y >= bound : y <= bound;
    }

    /** Without the knee and collision region widening, and without {@code grid_shift} (more than four beams only; SongScribe caps at three). */
    private static double[] quantOffsets() {
        var baseQuants = new double[] { QuantOffsets.STRADDLE_SS, QuantOffsets.SIT_SS, QuantOffsets.INTER_SS, QuantOffsets.HANG_SS };
        var offsets = new double[QuantParameters.REGION_SIZE * 2 * baseQuants.length];
        var next = 0;

        // Asymmetric on purpose: LilyPond's loop runs i < region_size.
        for (var i = -QuantParameters.REGION_SIZE; i < QuantParameters.REGION_SIZE; i++) {
            for (var quant : baseQuants) {
                offsets[next] = i + quant;
                next++;
            }
        }

        return offsets;
    }

    private Candidate chooseBestConfiguration(UnquantedPosition unquanted) {
        var offsets = quantOffsets();
        var boundLeft = quantBound(stems.getFirst().headYUpSs(), edgeBeamCountLeft);
        var boundRight = quantBound(stems.getLast().headYUpSs(), edgeBeamCountRight);

        // LilyPond truncates the unquanted position toward zero before adding the
        // quant offset; Java's (int) cast has exactly that behavior.
        var baseLeft = (int) unquanted.position().leftYUpSs();
        var baseRight = (int) unquanted.position().rightYUpSs();
        var debug = LogUtils.isTracingBeams(LOG);

        Candidate best = null;
        Candidate bestFlat = null;
        var considered = 0;

        for (var offsetLeft : offsets) {
            var leftY = baseLeft + offsetLeft;

            if (!withinQuantRange(leftY, boundLeft)) {
                continue;
            }

            for (var offsetRight : offsets) {
                var rightY = baseRight + offsetRight;

                if (!withinQuantRange(rightY, boundRight)) {
                    continue;
                }

                considered++;

                // Favors the offsets closest to the unquanted position.
                var initial = (Math.abs(offsetLeft) + Math.abs(offsetRight)) / ScorerLiterals.INITIAL_DEMERIT_SCALE;
                var position = new BeamPosition(leftY, rightY);
                var candidate = new Candidate(position, demeritsOf(position, initial, unquanted));
                var total = candidate.demerits().total();

                if (best == null || total < best.demerits().total()) {
                    best = candidate;
                }

                if (debug
                    && Math.abs(position.dy()) < QuantParameters.BEAM_EPS
                    && (bestFlat == null || total < bestFlat.demerits().total())) {
                    bestFlat = candidate;
                }
            }
        }

        // The unquanted position meets the stem-length bound at both edges, which lies farther
        // from each head than that edge's quant bound, and the offsets reach past it, so some
        // candidate is always in range.
        if (best == null) {
            throw RuntimeError.exit("No beam quant in range: stems=" + stemCount + " xSpan=" + xSpan);
        }

        logChoice(considered, best, bestFlat);
        return best;
    }

    private static double shrinkExtraWeight(double x) {
        return Math.abs(x) * (x < 0.0 ? ScorerLiterals.SHRINK_EXTRA_WEIGHT_FACTOR : 1.0);
    }

    private static double fractionalPart(double x) {
        return x - Math.floor(x);
    }

    private Demerits demeritsOf(BeamPosition position, double initial, UnquantedPosition unquanted) {
        return new Demerits(
            initial,
            scoreStemLengths(position),
            scoreSlopeDirection(position, unquanted),
            scoreSlopeMusical(position, unquanted),
            scoreSlopeIdeal(position, unquanted),
            scoreHorizontalInterQuants(position),
            scoreForbiddenQuants(position)
        );
    }

    /**
     * Port of {@code score_stem_lengths}, minus the knee branches.
     */
    private double scoreStemLengths(BeamPosition position) {
        var leftY = position.leftYUpSs();
        var rightY = position.rightYUpSs();
        var total = 0.0;

        // LilyPond's base_lengths_ term is absent: it is always 0 because every SongScribe stem ends
        // at the outer beam. French beaming shortens inner stems only when drawing, and LilyPond
        // likewise leaves it out of quanting.
        for (var stem : stems) {
            var stemX = stem.xSs();
            var currentY = rightY * stemX / xSpan + leftY * (xSpan - stemX) / xSpan;

            total += QuantParameters.STEM_LENGTH_LIMIT_PENALTY * Math.max(0.0, directionSign * (stem.shortestYUpSs() - currentY));
            total += QuantParameters.STEM_LENGTH_DEMERIT_FACTOR * shrinkExtraWeight(directionSign * (currentY - stem.idealYUpSs()));
        }

        return total / stemCount;
    }

    /** A flat beam is a defensible choice when the damped slope was near zero anyway. */
    private double scoreSlopeDirection(BeamPosition position, UnquantedPosition unquanted) {
        var dy = position.dy();
        var dampedDy = unquanted.position().dy();

        if (Math.signum(dampedDy) == Math.signum(dy)) {
            return 0.0;
        }

        if (dy == 0.0 && Math.abs(dampedDy / xSpan) <= QuantParameters.ROUND_TO_ZERO_SLOPE) {
            return QuantParameters.HINT_DIRECTION_PENALTY;
        }

        return QuantParameters.DAMPING_DIRECTION_PENALTY;
    }

    private double scoreSlopeMusical(BeamPosition position, UnquantedPosition unquanted) {
        return QuantParameters.MUSICAL_DIRECTION_FACTOR
            * Math.max(0.0, Math.abs(position.dy()) - Math.abs(unquanted.musicalDy()));
    }

    private double scoreSlopeIdeal(BeamPosition position, UnquantedPosition unquanted) {
        var deviation = Math.abs(unquanted.position().dy()) - Math.abs(position.dy());
        return shrinkExtraWeight(deviation) * QuantParameters.IDEAL_SLOPE_FACTOR;
    }

    /** For a horizontal beam inside the staff, an inter quant is worse than the generic forbidden-quant case. */
    private double scoreHorizontalInterQuants(BeamPosition position) {
        var leftY = position.leftYUpSs();

        if (position.dy() != 0.0 || Math.abs(leftY) >= Staff.STAFF_HALF_SS) {
            return 0.0;
        }

        var yshift = leftY - QuantOffsets.INTER_SS;
        var rounded = Math.round(yshift);

        if (Math.abs(rounded - yshift) < ScorerLiterals.HORIZONTAL_INTER_QUANT_TOLERANCE_SS) {
            return QuantParameters.HORIZONTAL_INTER_QUANT_PENALTY;
        }

        return 0.0;
    }

    private double scoreForbiddenQuants(BeamPosition position) {
        var leftY = position.leftYUpSs();
        var rightY = position.rightYUpSs();
        var dy = position.dy();
        var demerits = staffLinesInBeamGaps(leftY, edgeBeamCountLeft)
            + staffLinesInBeamGaps(rightY, edgeBeamCountRight);

        if (Math.max(edgeBeamCountLeft, edgeBeamCountRight) >= 2) {
            demerits += badSecondaryQuant(leftY, edgeBeamCountLeft, dy)
                + badSecondaryQuant(rightY, edgeBeamCountRight, dy);
        }

        return demerits;
    }

    private double staffLinesInBeamGaps(double edgeY, int edgeBeamCount) {
        var demerits = 0.0;

        for (var j = 1; j <= edgeBeamCount; j++) {
            var gap1 = edgeY - directionSign * ((j - 1) * BeamMetrics.BEAM_TRANSLATION_SS
                + BeamMetrics.BEAM_THICKNESS_SS / 2.0
                - EngravingConstants.STAFF_LINE_THICKNESS_SS / ScorerLiterals.FORBIDDEN_QUANT_FUDGE_FACTOR);
            var gap2 = edgeY - directionSign * (j * BeamMetrics.BEAM_TRANSLATION_SS
                - BeamMetrics.BEAM_THICKNESS_SS / 2.0
                + EngravingConstants.STAFF_LINE_THICKNESS_SS / ScorerLiterals.FORBIDDEN_QUANT_FUDGE_FACTOR);
            var gapBottom = Math.min(gap1, gap2);
            var gapTop = Math.max(gap1, gap2);
            var gapLength = gapTop - gapBottom;

            for (var k = -Staff.STAFF_HALF_SS; k <= Staff.STAFF_HALF_SS + QuantParameters.BEAM_EPS; k += Staff.LINE_SPACING_SS) {
                if (k < gapBottom || k > gapTop) {
                    continue;
                }

                var distance = Math.min(Math.abs(gapTop - k), Math.abs(gapBottom - k));
                demerits += extraDemerit * (ScorerLiterals.FORBIDDEN_QUANT_FIXED_DEMERIT
                    + (1.0 - ScorerLiterals.FORBIDDEN_QUANT_FIXED_DEMERIT) * (distance / gapLength) * 2.0);
            }
        }

        return demerits;
    }

    private double badSecondaryQuant(double edgeY, int edgeBeamCount, double dy) {
        var fraction = fractionalPart(edgeY);
        var wrongWay = directionSign > 0 ? dy <= QuantParameters.BEAM_EPS : dy >= QuantParameters.BEAM_EPS;
        var badQuant = directionSign > 0 ? QuantOffsets.SIT_SS : QuantOffsets.HANG_SS;
        var demerits = 0.0;

        if (edgeBeamCount >= 2
            && Math.abs(edgeY - directionSign * BeamMetrics.BEAM_TRANSLATION_SS) < Staff.STAFF_HALF_SS + QuantOffsets.INTER_SS
            && wrongWay
            && Math.abs(fraction - badQuant) < QuantParameters.BEAM_EPS) {
            demerits += extraDemerit;
        }

        if (edgeBeamCount >= 3
            && Math.abs(edgeY - 2.0 * directionSign * BeamMetrics.BEAM_TRANSLATION_SS) < Staff.STAFF_HALF_SS + QuantOffsets.INTER_SS
            && wrongWay
            && Math.abs(fraction - QuantOffsets.STRADDLE_SS) < QuantParameters.BEAM_EPS) {
            demerits += extraDemerit;
        }

        return demerits;
    }

    /**
     * @param stems     the beam group's stems in element order, at least two, with X strictly
     *                  increasing. Layout guarantees this for every beam, whatever horizontal
     *                  offsets its members store; a group that breaks this has no defined beam
     * @param direction the group's stem direction
     * @return the beam, measured at its ends rather than at its stems
     */
    static SolvedBeam solve(List<StemInput> stems, Direction direction) {
        return new BeamScoring(stems, direction).solve();
    }

    private SolvedBeam solve() {
        logInputs();

        var position = chooseBestConfiguration(computeUnquantedPosition()).position();
        return new SolvedBeam(leftEndXSs, position.leftYUpSs(), position.dy() / xSpan);
    }

    private void logInputs() {
        if (!LogUtils.isTracingBeams(LOG)) {
            return;
        }

        LOG.debug(
            "beam group: stems={} dir={} forcedFraction={} maxBeamCount={} xSpan={}",
            stemCount,
            directionSign > 0 ? "up" : "down",
            formatted(forcedFraction),
            maxBeamCount,
            formatted(xSpan)
        );

        for (var i = 0; i < stemCount; i++) {
            var stem = stems.get(i);
            LOG.debug(
                "  stem[{}] x={} headPos={} headY={} ideal={} shortest={}",
                i,
                formatted(stem.xSs()),
                stem.headHalfPosYUp(),
                formatted(stem.headYUpSs()),
                formatted(stem.idealYUpSs()),
                formatted(stem.shortestYUpSs())
            );
        }
    }

    /**
     * @param bestFlat null if none was in range
     */
    private void logChoice(int considered, Candidate best, @Nullable Candidate bestFlat) {
        if (!LogUtils.isTracingBeams(LOG)) {
            return;
        }

        LOG.debug("  candidates={}", considered);
        logCandidate("winner", best);

        if (bestFlat == null) {
            LOG.debug("  best flat: none in range");
        } else if (bestFlat != best) {
            logCandidate("best flat", bestFlat);
        }
    }

    private void logCandidate(String label, Candidate candidate) {
        var position = candidate.position();
        var demerits = candidate.demerits();
        LOG.debug(
            "  {}: left={} right={} dy={} demerits={} [{}]",
            label,
            formatted(position.leftYUpSs()),
            formatted(position.rightYUpSs()),
            formatted(position.dy()),
            formatted(demerits.total()),
            demerits
        );
    }
}
