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
import java.util.Comparator;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.Hairpin;
import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.Line;
import songscribe.dom.LineRest;
import songscribe.dom.StaffElement;
import songscribe.engraving.EngravingConstants;
import songscribe.engraving.HairpinMetrics;
import songscribe.util.LogUtils;

/**
 * Calculates horizontal X positions for note columns following Gould/Ross engraving principles:
 * spacing is non-proportional (rhythmic value does not determine distance), syllable widths
 * determine column gaps, and a beam group packs tightly unless lyrics force expansion.
 */
public final class HorizontalSpacingCalculator {

    private static final Logger LOG = LoggerFactory.getLogger(HorizontalSpacingCalculator.class);

    /**
     * The single minimum gap between adjacent note columns, applied wherever a gap can be squeezed.
     * Measured to the leftmost glyph, so a note shifts right only when its accidental would come
     * closer than this to the previous element. Lyric spacing may require more.
     */
    public static final double MIN_COLUMN_GAP_SS = 1.0;  // 8px
    /**
     * Ideal gap between a grace note and its host note: independent of the song's line rest and of
     * the line's syllables, and the one gap the lyric lift never widens.
     */
    private static final double GRACE_HOST_REST_SS = 2.0;  // 16px
    /** How far a compressed line may tighten a grace→host gap below {@link #GRACE_HOST_REST_SS}. */
    private static final double GRACE_HOST_COMPRESSION_ALLOWANCE_SS = 0.5;  // 4px
    /**
     * Reducing factor applied to the line rest for a gap internal to a beam group whose two notes
     * are both shorter than an eighth note. A pair touching an eighth note (or longer) packs at
     * the full line rest. Beam groups still widen if lyrics require it.
     */
    public static final double BEAM_GROUP_INTERNAL_REST_FACTOR = 0.8;

    private static final int NO_COLUMN = -1;

    private HorizontalSpacingCalculator() {
    }

    /**
     * The result is an origin-to-origin delta that guarantees a constant amount of clear space
     * between the two columns' facing ink, whatever either holds — see {@link GapKind#minimumInkGapSs}.
     * It is the closest spacing ever places two adjacent columns.
     *
     * <p>Ahead of a mid-line {@link KeyChangeElement} the floor is the key-signature padding,
     * which is also that gap's rest. Behind it the ordinary floor applies, so the last accidental
     * clears the following note's leftmost ink by {@link #MIN_COLUMN_GAP_SS}. The key signature's
     * contribution is its <em>drawn</em> width, so a wider change pushes the note further.
     */
    static double calculateMinimumColumnSpacingSs(
        ElementColumn prevColumn,
        ElementColumn currColumn) {

        return rightExtentFacingSs(prevColumn, currColumn)
            + GapKind.from(prevColumn, currColumn).minimumInkGapSs()
            + Math.abs(currColumn.getLeftExtentSs());
    }

    /**
     * What kind of gap sits between two adjacent columns, and everything that kind decides: how far
     * the pair rests, how close their ink may come, whether the gap takes lyric lift, and how it
     * compresses. Classified once, so a new kind cannot be added to three of the answers and missed
     * in the fourth; the switches are exhaustive.
     */
    private enum GapKind {

        /** A fixed absolute gap taking no lyric lift; it still compresses, bounded by {@link #graceCompressionFloorSs}. */
        GRACE_TO_HOST,

        /**
         * A barline and the mid-line key signature behind it, one typeset unit: the accidentals
         * stand a fixed padding behind their barline, which is this gap's floor as well as its
         * rest, so the gap is frozen.
         */
        BARLINE_TO_KEY_SIGNATURE,

        /** Internal to one beam group, both notes shorter than an eighth; keeps its reduction as its solver weight. */
        TIGHT_BEAM,

        /** Every other pair: a full line rest, freely compressible, taking its share of the lift. */
        NORMAL;

        /**
         * A key change's position invariant guarantees a barline or repeat in front of it,
         * so the pair is named by {@code curr} alone.
         */
        static GapKind from(ElementColumn prev, ElementColumn curr) {
            if (prev.isGraceNote()) {
                return GRACE_TO_HOST;
            }

            if (curr.isKeyChange()) {
                return BARLINE_TO_KEY_SIGNATURE;
            }

            if (isTightBeamGap(prev, curr)) {
                return TIGHT_BEAM;
            }

            return NORMAL;
        }

        /** Excludes the left column's ink. */
        double restSs(LineRest lineRest) {
            return switch (this) {
                case GRACE_TO_HOST -> GRACE_HOST_REST_SS;
                case BARLINE_TO_KEY_SIGNATURE -> EngravingConstants.KEY_SIGNATURE_PADDING_SS;
                case TIGHT_BEAM -> BEAM_GROUP_INTERNAL_REST_FACTOR * lineRest.valueSs();
                case NORMAL -> lineRest.valueSs();
            };
        }

        double minimumInkGapSs() {
            return switch (this) {
                case BARLINE_TO_KEY_SIGNATURE -> EngravingConstants.KEY_SIGNATURE_PADDING_SS;
                case GRACE_TO_HOST, TIGHT_BEAM, NORMAL -> MIN_COLUMN_GAP_SS;
            };
        }

        boolean isLiftExempt() {
            return switch (this) {
                case GRACE_TO_HOST, BARLINE_TO_KEY_SIGNATURE -> true;
                case TIGHT_BEAM, NORMAL -> false;
            };
        }

        /** Also the factor the lyric lift scales its share by. */
        double weight() {
            return switch (this) {
                case TIGHT_BEAM -> BEAM_GROUP_INTERNAL_REST_FACTOR;
                case GRACE_TO_HOST, BARLINE_TO_KEY_SIGNATURE, NORMAL -> Spring.NORMAL_WEIGHT;
            };
        }
    }

    /**
     * How far {@code prev}'s ink reaches right of its origin as {@code curr} meets it — the single
     * source of truth for the left-hand ink of every gap, so the ideal rest, the collision strut,
     * the glissando reservation and the grace–host lyric union never disagree.
     *
     * <p>For a grace note this is {@link ElementColumn#getRightExtentFacingSs} against
     * {@code curr}'s <em>left-facing</em> band, so a flag hanging well above the host is not
     * charged. Every other column is charged its full {@link ElementColumn#getRightExtentSs()};
     * generalising the discount wants LilyPond's skyline machinery rather than a one-glyph special
     * case.
     */
    private static double rightExtentFacingSs(ElementColumn prev, ElementColumn curr) {
        if (!prev.isGraceNote()) {
            return prev.getRightExtentSs();
        }

        return prev.getRightExtentFacingSs(curr.leftFacingBand());
    }

    /**
     * The smallest distance allowed between the origins of two adjacent columns, their syllables
     * included. It counts no hairpin between them, and no other column: when {@code prev} hosts a
     * paired grace note, the syllable of that grace note is not counted.
     */
    static double calculateMinimumPairDistanceSs(ElementColumn prev, ElementColumn curr) {
        return strutLengthSs(ColumnGap.at(List.of(prev, curr), 0));
    }

    private static double strutLengthSs(ColumnGap gap) {
        var prev = gap.prev();
        var curr = gap.curr();

        return Math.max(
            calculateMinimumColumnSpacingSs(prev, curr),
            Math.max(
                lyricGapRequirementSs(gap),
                Math.max(
                    glissandoReservationFloorSs(prev, curr),
                    graceCompressionFloorSs(prev, curr))));
    }

    private static Spring buildSpring(ColumnGap gap, Line line) {
        var prev = gap.prev();
        var curr = gap.curr();
        var gapKind = GapKind.from(prev, curr);
        var leftInkSs = leftInkSs(prev, curr);
        var restSs = leftInkSs + gapKind.restSs(line.getSong().getLineRest());

        // The gap's glyph-ink component becomes the spring's level offset, so the whitespace-aware
        // solver levels the visual gap (rest minus ink) rather than the origin-to-origin delta. The
        // weight matches the reducing factor applied to the line rest in the base rest, so
        // levelOffset + weight × lineRest reproduces the base rest exactly — whitespace levelling is
        // a strict generalisation of the rest model, not a second spacing scheme.
        return Spring.of(restSs, strutLengthSs(gap), gapKind.weight(), gapKind.isLiftExempt(), leftInkSs);
    }

    /**
     * Allows {@link #GRACE_HOST_COMPRESSION_ALLOWANCE_SS} of give, so a fixed grace gap cannot turn
     * an otherwise-fittable line infeasible. Measured from the <em>uncorrected</em> ideal
     * distance, since {@link OpticalSpacing} shifts rests without touching struts.
     */
    private static double graceCompressionFloorSs(ElementColumn prev, ElementColumn curr) {
        if (!prev.isGraceNote()) {
            return 0;
        }

        return idealGraceHostDistanceSs(prev, curr) - GRACE_HOST_COMPRESSION_ALLOWANCE_SS;
    }

    /** From origin to origin, before any optical correction. */
    private static double idealGraceHostDistanceSs(ElementColumn grace, ElementColumn host) {
        return rightExtentFacingSs(grace, host) + GRACE_HOST_REST_SS;
    }

    /**
     * From origin to origin on a line with room to spare, which is the farthest apart that a solve
     * leaves a paired grace note and its host. A hairpin never widens the gap.
     */
    static double naturalGraceHostDistanceSs(ElementColumn grace, ElementColumn host) {
        return Math.max(
            calculateMinimumPairDistanceSs(grace, host),
            idealGraceHostDistanceSs(grace, host) + OpticalSpacing.correctionSs(grace, host));
    }

    /**
     * @param columns These need not be the line's own elements in the line's own order — an
     *                insertion preview splices a not-yet-added column in — so any line-scoped
     *                floor must key off the pair's elements rather than off their position in
     *                this list.
     * @param cautionary {@code null} when the line draws none
     */
    private static List<Spring> buildSprings(
        List<ElementColumn> columns, Line line, @Nullable CautionaryKeySignature cautionary) {

        var springs = new ArrayList<Spring>();

        for (var i = 0; i < columns.size() - 1; i++) {
            springs.add(buildSpring(ColumnGap.at(columns, i), line));
        }

        if (!springs.isEmpty() && cautionary instanceof CautionaryKeySignature.BehindBarLine) {
            var lastGapIndex = springs.size() - 1;
            var floorSs = LyricPlace.endingAt(columns, lastGapIndex).minDistanceToCautionaryBarLineSs();

            springs.set(lastGapIndex, springs.getLast().withStrutAtLeastSs(floorSs));
        }

        return springs;
    }

    private static List<Spring> buildLiftedSprings(
        List<ElementColumn> columns, Line line, @Nullable CautionaryKeySignature cautionary) {

        return LyricLift.applyLyricLift(buildSprings(columns, line, cautionary), columns);
    }

    /**
     * A preview must take its gaps from these springs: they are the ones the committed layout
     * solves, so a gap built from fewer corrections puts the preview where the element does not
     * land.
     *
     * @param columns    as for a solve; a column of an element that is not on {@code line} is allowed
     * @param cautionary the {@link LineSolution#cautionary} of the line that {@code columns} measure
     * @return one spring per gap, whose natural length is the gap on a line with room to spare
     */
    static List<Spring> buildIdealSprings(
        List<ElementColumn> columns, Line line, @Nullable CautionaryKeySignature cautionary) {

        var corrected = OpticalSpacing.applyCorrections(buildLiftedSprings(columns, line, cautionary), columns);

        return withHairpinRoom(corrected, columns, line);
    }

    private static List<Spring> withHairpinRoom(List<Spring> springs, List<ElementColumn> columns, Line line) {
        var roomySprings = new ArrayList<>(springs);
        var hairpins = line.spanRegistry().findSpans(Hairpin.class).stream()
            .sorted(Comparator.comparingInt(hairpin -> hairpin.range().begin()))
            .toList();

        for (var hairpin : hairpins) {
            var required = HairpinEndpoints.requiredRoom(hairpin, line);
            var leftIndex = columnIndexOf(columns, required.leftElement());
            var rightIndex = columnIndexOf(columns, required.rightElement());

            // The columns of a projected line can hold a stand-in for an element of the line, or lack it.
            if (leftIndex == NO_COLUMN || rightIndex == NO_COLUMN) {
                continue;
            }

            raiseYieldingRoom(roomySprings.subList(leftIndex, rightIndex), required.distanceSs());
        }

        return roomySprings;
    }

    private static int columnIndexOf(List<ElementColumn> columns, StaffElement element) {
        for (var i = 0; i < columns.size(); i++) {
            if (columns.get(i).getElement() == element) {
                return i;
            }
        }

        return NO_COLUMN;
    }

    /**
     * Changes nothing when the springs already hold {@code distanceSs} at their narrowest with room.
     *
     * @param springs    replaced in place; at least one is not {@link Spring#liftExempt}
     * @param distanceSs from the first column of {@code springs} to the last
     */
    private static void raiseYieldingRoom(List<Spring> springs, double distanceSs) {
        if (SpringSpacer.sumSs(springs, Spring::floorWithRoomSs) >= distanceSs) {
            return;
        }

        var naturalSumSs = SpringSpacer.sumSs(springs, Spring::naturalLengthSs);
        var roomsSs = naturalSumSs >= distanceSs
            ? SpringSpacer.solve(springs, distanceSs).gapLengthsSs()
            : widenedLengthsSs(springs, distanceSs - naturalSumSs);

        if (roomsSs == null) {
            throw new IllegalStateException("the gaps of a hairpin do not fit in more than their narrowest lengths");
        }

        for (var i = 0; i < springs.size(); i++) {
            springs.set(i, springs.get(i).withYieldingRoomAtLeastSs(roomsSs[i]));
        }
    }

    /**
     * A paired grace note's gap takes no share, because {@link #naturalGraceHostDistanceSs} promises
     * the farthest that the pair stands apart.
     */
    private static double[] widenedLengthsSs(List<Spring> springs, double missingSs) {
        var sharedWeight = springs.stream()
            .filter(spring -> !spring.liftExempt())
            .mapToDouble(Spring::weight)
            .sum();

        return springs.stream()
            .mapToDouble(spring -> {
                var shareSs = spring.liftExempt() ? 0.0 : missingSs * spring.weight() / sharedWeight;

                return spring.naturalLengthSs() + shareSs;
            })
            .toArray();
    }

    /**
     * The horizontal solve for one line.
     *
     * @param cautionary             {@code null} when the line draws none
     * @param barBeforeCautionaryXSs the X of the last column when it is a bar that the cautionary
     *                               stands behind, in place of the X that the gaps give it;
     *                               {@code null} when the line ends in no such bar, or overflows the
     *                               staff, and the last column then keeps the X that the gaps give it
     */
    public record LineSolution(
        double firstXSs,
        List<Spring> springs,
        SpringSolveResult result,
        @Nullable CautionaryKeySignature cautionary,
        @Nullable Double barBeforeCautionaryXSs
    ) {
        public LineSolution {
            springs = List.copyOf(springs);
        }

        StaffFit staffFit() {
            return result.isInfeasible() ? StaffFit.OVERFLOWS : StaffFit.WITHIN_STAFF;
        }
    }

    /**
     * The first-note gap ends at the first column's leftmost ink, its accidentals included, so a
     * note with an accidental has the same visible gap as a bare note. A first syllable starts no
     * farther left than {@link StaffHeader#firstSyllableLimitXSs}, and moves the column right only
     * when the gap alone does not give that clearance. So removing an accidental or a syllable never
     * moves the first note right. The "?" of a missing lyric asks for no clearance.
     *
     * @param columns the line's columns from its first one on, never empty; when the first is a paired
     *                grace note, its host is among them
     */
    public static double calculateAnchorXSs(List<ElementColumn> columns, Line line) {
        return calculateAnchorXSs(columns, line.getRunningKey());
    }

    /**
     * @param columns   as for {@link #calculateAnchorXSs(List, Line)}
     * @param headerKey need not be the running key of the line
     */
    public static double calculateAnchorXSs(List<ElementColumn> columns, Key headerKey) {
        var header = new StaffHeader(headerKey);
        var firstLyric = LyricPlace.startingAt(columns, 0);
        var inkClearedXSs = header.firstInkXSs() - columns.getFirst().getLeftExtentSs();
        var syllableClearedXSs = header.firstSyllableLimitXSs()
            + (firstLyric.isLyricMissing() ? 0 : firstLyric.leftReachSs());

        return Math.max(inkClearedXSs, syllableClearedXSs);
    }

    /**
     * The score clips everything past the end of the staff, so a syllable ends before it. The
     * connector that the syllable opens into the next line ends before the barline of a cautionary, or
     * before the end of the staff when there is none. The "?" of a missing lyric asks for no room there.
     *
     * @param columns    never empty
     * @param cautionary {@code null} when the line draws none
     */
    private static double trailingReservationSs(
        List<ElementColumn> columns, Line line, @Nullable CautionaryKeySignature cautionary) {

        var glyphReservationSs = glyphTrailingReservationSs(columns.getLast(), line, cautionary);
        var lastLyric = LyricPlace.endingAt(columns, columns.size() - 1);

        if (lastLyric.isLyricMissing()) {
            return glyphReservationSs;
        }

        var lyricRightReachSs = lastLyric.rightReachSs();

        if (lyricRightReachSs <= 0) {
            return glyphReservationSs;
        }

        var reservationSs = Math.max(glyphReservationSs, lyricRightReachSs + lastLyric.gapToLineExitSs());

        return cautionary instanceof CautionaryKeySignature.WithOwnBarLine withOwnBarLine
            ? Math.max(
                reservationSs,
                lastLyric.minDistanceToCautionaryBarLineSs() + withOwnBarLine.barLineToStaffEndSs())
            : reservationSs;
    }

    private static double glyphTrailingReservationSs(
        ElementColumn lastColumn, Line line, @Nullable CautionaryKeySignature cautionary) {

        if (cautionary != null) {
            return lastColumn.getRightExtentSs() + cautionary.reservationSs();
        }

        // The song's own terminal-identity test, not a bare type check: a barline that merely looks
        // like a terminal — one ending a non-last line, or a projected clone that is not the line's
        // element — is not pinned flush-right, so it still owes the trailing rest.
        var trailingGapSs = lastColumn.getElement().isSongTerminal()
            ? 0.0
            : line.getSong().getLineRest().valueSs();

        return lastColumn.getRightExtentSs() + trailingGapSs;
    }

    /**
     * A solve that fits keeps every syllable inside the line width of the line's song, and a syllable
     * that opens a hyphen into the next line at least one hyphen's width inside it, and one that opens
     * a melisma into the next line at least the melisma's minimum length inside it, because the
     * score clips everything past the end of the staff. On a line that ends in a
     * {@link CautionaryKeySignature}, that hyphen or melisma has its room in front of the barline before
     * the accidentals.
     *
     * <p>A solve that fits gives each hairpin of {@code line} the room for a wedge of
     * {@link HairpinMetrics#MINIMUM_LENGTH_SS}. When the line has no such room with every other gap at
     * its narrowest, the wedges get shorter, and only as much as the line needs. A hairpin is never the
     * reason that a line does not fit.
     *
     * @param columns never empty
     */
    public static LineSolution solveLine(List<ElementColumn> columns, Line line) {
        return solveLine(columns, line, LineKeys.from(line));
    }

    /**
     * @param columns never empty
     * @param keys    need not be the keys that the song holds. The result is then that of
     *                {@link #solveLine(List, Line)} on a line that holds them.
     */
    public static LineSolution solveLine(List<ElementColumn> columns, Line line, LineKeys keys) {
        var song = line.getSong();
        var lineWidthSs = song.getLineWidthSs().value();
        var lastColumn = columns.getLast();
        var cautionary = CautionaryKeySignature.from(keys, lastColumn.getElement(), song.getLineRest());
        var springs = buildIdealSprings(columns, line, cautionary);
        var firstXSs = calculateAnchorXSs(columns, keys.headerKey());
        var reservationSs = trailingReservationSs(columns, line, cautionary);
        // The reservation includes the last glyph's right extent, so that its right edge, not its
        // origin, is at or before the margin.
        var availableSpanSs = lineWidthSs - firstXSs - reservationSs;
        var result = SpringSpacer.solve(springs, availableSpanSs);

        var barBeforeCautionaryXSs =
            cautionary instanceof CautionaryKeySignature.BehindBarLine behindBarLine && !result.isInfeasible()
                ? behindBarLine.barXSs(lastColumn, lineWidthSs)
                : null;
        var solution = new LineSolution(firstXSs, springs, result, cautionary, barBeforeCautionaryXSs);

        if (LogUtils.isTracingSpacing(LOG)) {
            var liftedSprings = buildLiftedSprings(columns, line, cautionary);
            logLineSolve(new SolveLog(columns, line, liftedSprings, solution, availableSpanSs));
        }

        return solution;
    }

    private record SolveLog(
        List<ElementColumn> columns,
        Line line,
        List<Spring> liftedSprings,
        LineSolution solution,
        double availableSpanSs
    ) {}

    private static void logLineSolve(SolveLog solveLog) {
        var columns = solveLog.columns();
        var availableSpanSs = solveLog.availableSpanSs();
        var corrected = solveLog.solution().springs();
        var solvedSs = solveLog.solution().result().gapLengthsSs();
        var naturalSpanSs = SpringSpacer.sumSs(corrected, Spring::naturalLengthSs);

        String verdict;

        if (solvedSs == null) {
            verdict = "INFEASIBLE";
        } else if (naturalSpanSs <= availableSpanSs) {
            verdict = "uncompressed";
        } else {
            verdict = "compressed";
        }

        var sb = new StringBuilder();
        sb.append(String.format(
            "solveLine[line %d]: available=%.2f natural=%.2f -> %s",
            solveLog.line().index(), availableSpanSs, naturalSpanSs, verdict));

        for (var i = 0; i < corrected.size(); i++) {
            var before = solveLog.liftedSprings().get(i);
            var after = corrected.get(i);
            var prev = columns.get(i);
            var curr = columns.get(i + 1);
            var placedSs = solvedSs == null ? null : solvedSs[i];
            sb.append(String.format(
                "%n  gap %2d %-34s -> %-34s rest=%5.2f corr=%+5.2f off=%5.2f strut=%5.2f room=%5.2f natural=%5.2f solved=%s white=%s%s",
                i,
                describeForLog(prev),
                describeForLog(curr),
                before.restSs(),
                after.restSs() - before.restSs(),
                after.levelOffsetSs(),
                after.strutSs(),
                after.yieldingRoomSs(),
                after.naturalLengthSs(),
                placedSs == null ? "    -" : String.format("%5.2f", placedSs),
                placedSs == null ? "    -" : String.format("%5.2f", whitespaceSs(placedSs, prev, curr)),
                after.liftExempt() ? " (no lift)" : ""));
            appendCorrectionBreakdown(sb, prev, curr);
        }

        LOG.debug("{}", sb);
    }

    private static double whitespaceSs(double placedSs, ElementColumn prev, ElementColumn curr) {
        return placedSs - rightExtentFacingSs(prev, curr) + curr.getLeftExtentSs();
    }

    private static void appendCorrectionBreakdown(StringBuilder sb, ElementColumn prev, ElementColumn curr) {
        var oppositeSs = OpticalSpacing.oppositeStemCorrectionSs(prev, curr);
        var sameSs = OpticalSpacing.sameDirectionCorrectionSs(prev, curr);
        var barlineSs = OpticalSpacing.downstemAfterBarlineCorrectionSs(prev, curr);

        if (oppositeSs == 0.0 && sameSs == 0.0 && barlineSs == 0.0) {
            return;
        }

        sb.append(String.format(
            "%n         corr: opposite=%+.2f same=%+.2f barline=%+.2f", oppositeSs, sameSs, barlineSs));

        if (prev.stemDirection() != null && curr.stemDirection() != null) {
            sb.append(String.format(
                " (overlap=%.2f deltaPos=%+.2f)",
                OpticalSpacing.verticalOverlapSs(prev, curr),
                curr.getPositionSs() - prev.getPositionSs()));
        }
    }

    private static String describeForLog(ElementColumn column) {
        var type = column.getElement().getType();
        var direction = column.stemDirection();

        if (direction == null) {
            return type.name();
        }

        var band = column.absoluteBand();

        return String.format(
            "%s(%s@%.1f %.1f..%.1f)",
            type.name(),
            direction,
            column.getPositionSs(),
            band.topSs(),
            band.bottomSs());
    }

    /**
     * The non-whitespace part of the gap's base rest, which {@link SpringSpacer} excludes from
     * whitespace levelling. Augmentation is excluded so dots and falls never push the next column
     * beyond the comfortable gap; the collision strut, which uses the full extents, keeps the
     * glyphs apart.
     */
    private static double leftInkSs(ElementColumn prev, ElementColumn curr) {
        return prev.isGraceNote()
            ? rightExtentFacingSs(prev, curr)
            : prev.getRightExtentExcludingAugmentationSs();
    }

    /**
     * This is {@link GapKind#weight()} — the same value the solver uses, so the reduction is
     * applied identically at rest and under compression. It is also the factor the lyric lift
     * scales each gap's share by.
     */
    public static double restFactorFor(ElementColumn prev, ElementColumn curr) {
        return GapKind.from(prev, curr).weight();
    }

    private static boolean isBeamInternalGap(ElementColumn prev, ElementColumn curr) {
        return prev.sharesBeamGroupWith(curr);
    }

    private static boolean isTightBeamGap(ElementColumn prev, ElementColumn curr) {
        return isBeamInternalGap(prev, curr) && bothShorterThanEighth(prev, curr);
    }

    /**
     * The least distance between the two columns that keeps their lyrics apart. A lone syllable keeps
     * its room beside a column with no lyric. Two "?" stay clear of each other with no gap, and a "?"
     * beside a column with no text requires nothing.
     */
    static double lyricGapRequirementSs(ColumnGap gap) {
        if (gap.isInsidePair()) {
            return 0;
        }

        var before = gap.lyricBefore();
        var after = gap.lyricAfter();
        var isMissingBefore = before.isLyricMissing();
        var isMissingAfter = after.isLyricMissing();

        if ((isMissingBefore && !after.hasLyricText()) || (isMissingAfter && !before.hasLyricText())) {
            return 0;
        }

        var rightReachSs = before.rightReachSs();
        var leftReachSs = after.leftReachSs();

        if (rightReachSs <= 0 && leftReachSs <= 0) {
            return 0;
        }

        if (isMissingBefore && isMissingAfter) {
            return rightReachSs + leftReachSs;
        }

        return rightReachSs + before.gapAfterSs() + leftReachSs;
    }

    private static double glissandoReservationFloorSs(ElementColumn prev, ElementColumn curr) {
        // A projected line still holds a glissando that its edit removes by leaving no pitched note
        // directly after the first note.
        if (!prev.hasGlissando() || !curr.getElement().getType().isPitchedNote()) {
            return 0;
        }

        return rightExtentFacingSs(prev, curr)
            - curr.getLeftExtentSs()
            + SlideLayout.Glissando.MIN_RESERVATION_SS;
    }

    private static boolean bothShorterThanEighth(ElementColumn prev, ElementColumn curr) {
        return prev.getElement().getType().beamCount() > 1
            && curr.getElement().getType().beamCount() > 1;
    }

}
