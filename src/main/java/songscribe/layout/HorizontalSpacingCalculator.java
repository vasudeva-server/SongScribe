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
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.ElementType;
import songscribe.dom.Hairpin;
import songscribe.dom.Line;
import songscribe.engraving.HairpinMetrics;
import songscribe.engraving.LyricMetrics;
import songscribe.util.LogUtils;

/**
 * The horizontal solve of a line, following Gould/Ross engraving principles: spacing is
 * non-proportional (rhythmic value does not determine distance), syllable widths determine column
 * gaps, and a beam group packs tightly unless lyrics force expansion.
 */
public final class HorizontalSpacingCalculator {

    private static final Logger LOG = LoggerFactory.getLogger(HorizontalSpacingCalculator.class);

    private HorizontalSpacingCalculator() {
    }

    private static List<SprungGap> buildSprings(List<ElementColumn> columns, Line line, LineEnd lineEnd) {
        var sprungGaps = new ArrayList<>(SprungGap.inLineOrder(columns, line.getSong().getLineRest()));

        if (!sprungGaps.isEmpty()) {
            var last = sprungGaps.getLast();
            var spring = last.spring().withStrutAtLeastSs(lineEnd.lastGapFloorSs(columns));

            sprungGaps.set(sprungGaps.size() - 1, last.withSpring(spring));
        }

        return sprungGaps;
    }

    private static List<SprungGap> buildIdealSprings(List<ElementColumn> columns, Line line, LineEnd lineEnd) {
        var lifted = LyricLift.applyLyricLift(buildSprings(columns, line, lineEnd));

        return withHairpinRoom(OpticalSpacing.applyCorrections(lifted), columns, line);
    }

    private static List<Spring> springsOf(List<SprungGap> sprungGaps) {
        return sprungGaps.stream().map(SprungGap::spring).toList();
    }

    private static List<SprungGap> withHairpinRoom(
        List<SprungGap> sprungGaps, List<ElementColumn> columns, Line line) {

        var roomySprings = new ArrayList<>(springsOf(sprungGaps));
        var hairpins = line.spanRegistry().findSpans(Hairpin.class).stream()
            .sorted(Comparator.comparingInt(hairpin -> hairpin.range().begin()))
            .toList();

        for (var hairpin : hairpins) {
            var required = HairpinEndpoints.requiredRoom(hairpin, line, columns);

            // The columns of a projected line can hold a stand-in for an element of the line, or lack it.
            if (required == null) {
                continue;
            }

            SpringSpacer.raiseYieldingRoom(
                roomySprings.subList(required.leftColumnIndex(), required.rightColumnIndex()), required.distanceSs());
        }

        return IntStream.range(0, sprungGaps.size())
            .mapToObj(i -> sprungGaps.get(i).withSpring(roomySprings.get(i)))
            .toList();
    }

    /**
     * The horizontal solve for one line.
     *
     * @param springs    one spring per gap, whose natural length is the gap on a line with room to
     *                   spare. A preview must take its gaps from these: they are the ones the
     *                   committed layout solves, so a gap built from fewer corrections puts the
     *                   preview where the element does not land.
     * @param cautionary {@code null} when the line draws none
     */
    public record LineSolution(
        StaffHeader staffHeader,
        double firstXSs,
        List<Spring> springs,
        SolveOutcome outcome,
        @Nullable CautionaryKeySignature cautionary
    ) {
        public LineSolution {
            springs = List.copyOf(springs);
        }

        StaffFit staffFit() {
            return switch (outcome) {
                case SolveOutcome.Fits _ -> StaffFit.WITHIN_STAFF;
                case SolveOutcome.Overflows _ -> StaffFit.OVERFLOWS;
            };
        }

        /**
         * Where the last column stands, in place of the X that the gaps give it. A line that overflows
         * the staff is {@link LastColumnPin.Unpinned}.
         */
        public LastColumnPin pin() {
            return switch (outcome) {
                case SolveOutcome.Fits fits -> fits.pin();
                case SolveOutcome.Overflows _ -> new LastColumnPin.Unpinned();
            };
        }

        /**
         * The length of each gap as the line is placed, from origin to origin. On a line that
         * overflows the staff, each gap is on its strut.
         */
        double[] gapLengthsSs() {
            return switch (outcome) {
                case SolveOutcome.Fits fits -> fits.gapLengthsSs();
                case SolveOutcome.Overflows _ -> springs.stream().mapToDouble(Spring::strutSs).toArray();
            };
        }
    }

    /** Whether a line fits the staff, with what only a line that fits has. */
    public sealed interface SolveOutcome {

        /** @param gapLengthsSs from origin to origin, in line order */
        record Fits(double[] gapLengthsSs, LastColumnPin pin) implements SolveOutcome {}

        /** The struts alone are longer than the staff. */
        record Overflows() implements SolveOutcome {}
    }

    /**
     * Whether the last column of a line stands at the end of the staff, whatever the gap before it,
     * and where. Each X is that of the column's origin.
     */
    public sealed interface LastColumnPin {

        /** The bar that a cautionary stands behind. */
        record BarBeforeCautionary(double xSs) implements LastColumnPin {}

        /** The terminal of the song's last line. */
        record SongTerminal(double xSs) implements LastColumnPin {}

        /** The gaps place the last column. */
        record Unpinned() implements LastColumnPin {}
    }

    /** What the last column of a line is to the end of the staff, before the line is solved. */
    private sealed interface LineEnd {

        static LineEnd of(Line line, ElementColumn lastColumn, @Nullable CautionaryKeySignature cautionary) {
            if (cautionary != null) {
                return switch (cautionary) {
                    case CautionaryKeySignature.BehindBarLine behindBarLine -> new BarBeforeCautionary(behindBarLine);
                    case CautionaryKeySignature.WithOwnBarLine withOwnBarLine ->
                        new CautionaryWithOwnBarLine(withOwnBarLine);
                };
            }

            var type = lastColumn.getElement().getType();

            if (line.isLast() && type.terminalType() != null) {
                return new SongTerminalEnd(type);
            }

            return new OpenEnd();
        }

        /** For a line that fits. */
        LastColumnPin pin(ElementColumn lastColumn, double lineWidthSs);

        /** The room that the line keeps clear past the ink of its last column. */
        double pastLastGlyphSs(Line line);

        /** The room that a last lyric needs from the origin of the last column to the end of the staff. */
        default double lyricReservationSs(LyricPlace lastLyric) {
            return lastLyric.roomToStaffEndSs();
        }

        /**
         * The least length of the gap in front of the last column, or 0 for none.
         *
         * @param columns at least two
         */
        default double lastGapFloorSs(List<ElementColumn> columns) {
            return 0;
        }

        /**
         * The room from the origin of the last column to the end of the staff. The score clips
         * everything past the end of the staff, so a syllable ends before it. The connector that the
         * syllable opens into the next line ends before the barline of a cautionary, or before the end
         * of the staff when there is none. The "?" of a missing lyric asks for no room there.
         *
         * @param columns never empty
         */
        default double reservationSs(List<ElementColumn> columns, Line line) {
            var glyphReservationSs = columns.getLast().getRightExtentSs() + pastLastGlyphSs(line);
            var lastLyric = LyricPlace.endingAt(columns, columns.size() - 1);

            return Math.max(glyphReservationSs, lyricReservationSs(lastLyric));
        }

        record BarBeforeCautionary(CautionaryKeySignature.BehindBarLine cautionary) implements LineEnd {
            @Override
            public LastColumnPin pin(ElementColumn lastColumn, double lineWidthSs) {
                // The solve keeps the room of the cautionary clear, so this moves the bar only to
                // the right, and never onto the content in front of it.
                return new LastColumnPin.BarBeforeCautionary(cautionary.barXSs(lastColumn, lineWidthSs));
            }

            @Override
            public double pastLastGlyphSs(Line line) {
                return cautionary.reservationSs();
            }

            @Override
            public double lastGapFloorSs(List<ElementColumn> columns) {
                var lastGapIndex = columns.size() - 2;

                return LyricPlace.endingAt(columns, lastGapIndex)
                    .minDistanceToCautionaryBarLineSs(LyricPlace.PairDistance.SPACED);
            }
        }

        record CautionaryWithOwnBarLine(CautionaryKeySignature.WithOwnBarLine cautionary) implements LineEnd {
            @Override
            public LastColumnPin pin(ElementColumn lastColumn, double lineWidthSs) {
                return new LastColumnPin.Unpinned();
            }

            @Override
            public double pastLastGlyphSs(Line line) {
                return cautionary.reservationSs();
            }

            @Override
            public double lyricReservationSs(LyricPlace lastLyric) {
                var toBarLineSs = lastLyric.minDistanceToCautionaryBarLineSs(LyricPlace.PairDistance.SPACED);

                return Math.max(
                    LineEnd.super.lyricReservationSs(lastLyric),
                    toBarLineSs + cautionary.barLineToStaffEndSs());
            }
        }

        record SongTerminalEnd(ElementType type) implements LineEnd {
            @Override
            public LastColumnPin pin(ElementColumn lastColumn, double lineWidthSs) {
                return new LastColumnPin.SongTerminal(type.flushRightXSs(lineWidthSs));
            }

            @Override
            public double pastLastGlyphSs(Line line) {
                return 0;
            }
        }

        record OpenEnd() implements LineEnd {
            @Override
            public LastColumnPin pin(ElementColumn lastColumn, double lineWidthSs) {
                return new LastColumnPin.Unpinned();
            }

            @Override
            public double pastLastGlyphSs(Line line) {
                return line.getSong().getLineRest().valueSs();
            }
        }
    }

    /**
     * @param columns never empty. They need not be the elements of {@code line}: those of a projected
     *                line are allowed.
     * @invariant a solve that fits keeps every syllable inside the line width of the line's song,
     *     because the score clips everything past the end of the staff
     * @invariant a solve that fits keeps a syllable that opens a hyphen into the next line at least one
     *     hyphen's width inside the line width, and one that opens a melisma into the next line at least
     *     the melisma's minimum length inside it
     * @invariant on a line that ends in a {@link CautionaryKeySignature}, that hyphen or melisma has its
     *     room in front of the barline before the accidentals
     * @invariant a solve that fits gives each hairpin of {@code line} the room for a wedge of
     *     {@link HairpinMetrics#MINIMUM_LENGTH_SS}; when the line has no such room with every other gap
     *     at its narrowest, the wedges get shorter, and only as much as the line needs
     * @invariant a hairpin is never the reason that a line does not fit
     * @invariant on a line with room to spare, a hairpin widens no gap when its wedge has
     *     {@link HairpinMetrics#MINIMUM_LENGTH_SS} without it
     * @invariant two neighboring lyrics, a "?" beside a syllable included, keep at least the usual gap
     *     between them, also on a line that overflows the staff
     * @invariant the text of a lyric, a syllable or a "?", stays at least the usual gap between two words
     *     away from the note column of a rest directly beside it, the dots of the rest included, also on
     *     a line that overflows the staff
     * @invariant an element that is no rest and has neither a syllable nor a "?" asks only that the next
     *     syllable start the usual gap right of the element's origin. The host of a paired grace note that
     *     has a syllable is no such element, because the two notes share the syllable
     * @invariant a melisma line that the host of a paired grace note ends, where it is drawn, is at least
     *     {@link LyricMetrics#MIN_MELISMA_LENGTH_SS} long before the next syllable, also on a line that
     *     overflows the staff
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
        var lineEnd = LineEnd.of(line, lastColumn, cautionary);
        var sprungGaps = buildIdealSprings(columns, line, lineEnd);
        var springs = springsOf(sprungGaps);
        var staffHeader = new StaffHeader(keys.headerKey());
        var firstXSs = staffHeader.firstColumnXSs(columns);
        // The reservation includes the last glyph's right extent, so that its right edge, not its
        // origin, is at or before the margin.
        var availableSpanSs = lineWidthSs - firstXSs - lineEnd.reservationSs(columns, line);
        SolveOutcome outcome = switch (SpringSpacer.solve(springs, availableSpanSs)) {
            case SpringSolveResult.Solved solved ->
                new SolveOutcome.Fits(solved.gapLengthsSs(), lineEnd.pin(lastColumn, lineWidthSs));
            // A line that overflows pins nothing: its struts already place the last column past the
            // staff, and pulling it back to the margin would put it on top of the content before it.
            case SpringSolveResult.Infeasible _ -> new SolveOutcome.Overflows();
        };

        if (LogUtils.isTracingSpacing(LOG)) {
            logLineSolve(new SolveLog(line, sprungGaps, outcome, availableSpanSs));
        }

        return new LineSolution(staffHeader, firstXSs, springs, outcome, cautionary);
    }

    private record SolveLog(
        Line line,
        List<SprungGap> sprungGaps,
        SolveOutcome outcome,
        double availableSpanSs
    ) {}

    private static void logLineSolve(SolveLog solveLog) {
        var availableSpanSs = solveLog.availableSpanSs();
        var sprungGaps = solveLog.sprungGaps();
        var solvedSs = solveLog.outcome() instanceof SolveOutcome.Fits fits ? fits.gapLengthsSs() : null;
        var naturalSpanSs = SpringSpacer.sumSs(springsOf(sprungGaps), Spring::naturalLengthSs);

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

        for (var i = 0; i < sprungGaps.size(); i++) {
            var sprungGap = sprungGaps.get(i);
            var gap = sprungGap.gap();
            var spring = sprungGap.spring();
            var correctionSs = OpticalSpacing.correctionSs(gap);
            var placedSs = solvedSs == null ? null : solvedSs[i];
            sb.append(String.format(
                "%n  gap %2d %-34s -> %-34s rest=%5.2f corr=%+5.2f off=%5.2f strut=%5.2f room=%5.2f natural=%5.2f solved=%s white=%s%s",
                i,
                describeForLog(gap.prev()),
                describeForLog(gap.curr()),
                spring.restSs() - correctionSs,
                correctionSs,
                spring.levelOffsetSs(),
                spring.strutSs(),
                spring.yieldingRoomSs(),
                spring.naturalLengthSs(),
                placedSs == null ? "    -" : String.format("%5.2f", placedSs),
                placedSs == null ? "    -" : String.format("%5.2f", whitespaceSs(gap, placedSs)),
                spring.liftExempt() ? " (no lift)" : ""));
            appendCorrectionBreakdown(sb, gap);
        }

        LOG.debug("{}", sb);
    }

    private static double whitespaceSs(ColumnGap gap, double placedSs) {
        return placedSs - gap.prev().touchingDistanceToSs(gap.curr());
    }

    private static void appendCorrectionBreakdown(StringBuilder sb, ColumnGap gap) {
        var oppositeSs = OpticalSpacing.oppositeStemCorrectionSs(gap);
        var sameSs = OpticalSpacing.sameDirectionCorrectionSs(gap);
        var barlineSs = OpticalSpacing.downstemAfterBarlineCorrectionSs(gap);

        if (oppositeSs == 0.0 && sameSs == 0.0 && barlineSs == 0.0) {
            return;
        }

        sb.append(String.format(
            "%n         corr: opposite=%+.2f same=%+.2f barline=%+.2f", oppositeSs, sameSs, barlineSs));

        var prev = gap.prev();
        var curr = gap.curr();

        if (prev.stemDirection() != null && curr.stemDirection() != null) {
            sb.append(String.format(
                " (overlap=%.2f deltaPos=%+.2f)",
                OpticalSpacing.verticalOverlapSs(gap),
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
}
