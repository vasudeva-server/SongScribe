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
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.Beam;
import songscribe.dom.Direction;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.engraving.BeamMetrics;
import songscribe.engraving.StemMetrics;
import songscribe.layout.stacking.VerticalStackingCalculator;
import songscribe.util.LogUtils;

/**
 * Orchestrates the complete layout pipeline for a staff line, producing a {@link LayoutResult}.
 * <p>
 * Layout always produces a result. There is no failure mode: every line can be placed, because
 * the collision floors are always a placement, even when they do not fit.
 */
public class LayoutEngine {

    private static final Logger LOG = LoggerFactory.getLogger(LayoutEngine.class);

    // Not the drawn beam thickness (that is BeamMetrics.BEAM_THICKNESS_SS) — only
    // the base the raster-thickening factor scales.
    static final double BEAM_DEPTH_SS = 0.4;

    // The raster-thickening factor's bounds: an angled beam's depth grows by 3.3% to 8.8%.
    private static final double MIN_BEAM_THICKENING_FACTOR = 1.033;
    private static final double MAX_BEAM_THICKENING_FACTOR = 1.088;

    private static final double MIN_STEM_SS = StemMetrics.STEM_LENGTH_SS;

    private static final String STEM_LOG_FORMAT = "%.3f";

    private final LyricMeasurement lyricMeasurement;

    private final ElementColumnBuilder columnBuilder;
    private final VerticalStackingCalculator verticalCalculator = new VerticalStackingCalculator();

    public LayoutEngine(LyricMeasurement lyricMeasurement) {
        this.lyricMeasurement = lyricMeasurement;
        columnBuilder = new ElementColumnBuilder(lyricMeasurement);
    }

    /**
     * @param line              must be in its song, since its position is read from
     *                          {@link Line#isFirst()} and {@link Line#isLast()}
     * @param enteringLyricMark the previous line's {@link LayoutResult#getLyricMarkIntoNextLine()},
     *                          or {@link LyricLayoutBuilder.EnteringMark#NONE} for the first line;
     *                          a fact about the previous line's layout, not about this line, so it
     *                          stays a parameter
     */
    public LayoutResult layout(Line line, LyricLayoutBuilder.EnteringMark enteringLyricMark) {
        return holdingBeamDirections(line, () -> layoutHoldingBeamDirections(line, enteringLyricMark));
    }

    /**
     * @param line must be in its song, as for {@link #layout}
     * @return the nudges of the columns that {@link #layout} places for {@code line} with this
     *     engine's lyric measurement
     */
    HorizontalNudges horizontalNudges(Line line) {
        return holdingBeamDirections(line, () -> spaceLine(line).placement().nudges());
    }

    private static <T> T holdingBeamDirections(Line line, Supplier<T> work) {
        // Every pass of a layout asks each beamed note for its stem direction, and each answer is
        // its beam's; holding the directions computes each beam's once for the whole layout.
        try (var _ = Beam.holdDirections(line.spanRegistry().findSpans(Beam.class))) {
            return work.get();
        }
    }

    /**
     * A line whose spacing is solved and whose nudges are still to be applied.
     *
     * @param placement  the columns of its nudges stand at the X that spacing solved
     * @param cautionary {@code null} when the line draws none
     */
    private record SpacedLine(HorizontalPlacement placement, @Nullable CautionaryKeySignature cautionary) {}

    private SpacedLine spaceLine(Line line) {
        var lineColumns = columnBuilder.buildColumns(line);
        var columns = lineColumns.columns();

        // An empty line has no chain to solve and
        // falls straight through to the shared passes of the layout, which all resolve to no-ops or
        // natural zeros on empty columns. It deliberately gets no special-cased layout: the
        // extents feed inter-line spacing, so a line that invents content extents it does
        // not have spaces itself as if it held that content.
        if (columns.isEmpty()) {
            return spacedLine(lineColumns, StaffFit.WITHIN_STAFF, null, CautionaryKeySignature.from(line));
        }

        var solution = HorizontalSpacingCalculator.solveLine(columns, line);
        var pinnedElement = placeColumnsHorizontally(lineColumns, solution);

        return spacedLine(lineColumns, solution.staffFit(), pinnedElement, solution.cautionary());
    }

    private static SpacedLine spacedLine(
        LineColumns lineColumns,
        StaffFit staffFit,
        @Nullable StaffElement pinnedElement,
        @Nullable CautionaryKeySignature cautionary) {

        var tieLimits = LineCrossingLimits.forTies(
            new StaffHeader(lineColumns.line().getRunningKey()),
            lineColumns,
            placeCautionary(cautionary, lineColumns, staffFit));

        return new SpacedLine(
            new HorizontalPlacement(HorizontalNudges.of(lineColumns, tieLimits), staffFit, pinnedElement),
            cautionary);
    }

    private static CautionaryKeySignature.@Nullable Placement placeCautionary(
        @Nullable CautionaryKeySignature cautionary, LineColumns lineColumns, StaffFit staffFit) {
        return cautionary == null ? null : cautionary.placeIn(lineColumns, staffFit);
    }

    private LayoutResult layoutHoldingBeamDirections(
        Line line, LyricLayoutBuilder.EnteringMark enteringLyricMark) {
        var spaced = spaceLine(line);
        var placement = spaced.placement();
        var nudges = placement.nudges();

        // The notator's horizontal nudges land on the solved columns, before anything below reads a
        // column's X.
        nudges.apply();

        var lineColumns = nudges.lineColumns();
        var staffHeader = new StaffHeader(line.getRunningKey());
        var cautionaryPlacement = placeCautionary(spaced.cautionary(), lineColumns, placement.staffFit());
        var tieLimits = LineCrossingLimits.forTies(staffHeader, lineColumns, cautionaryPlacement);
        var lyricLimits = LineCrossingLimits.forLyrics(staffHeader, lineColumns, cautionaryPlacement);

        var builder = LayoutResult.builder(staffHeader, cautionaryPlacement, lyricMeasurement, placement);

        calculateBeams(builder);
        calculateUnbeamedStems(builder);
        calculateTies(builder, tieLimits);
        calculateSlides(builder);

        // Vertical stacking reads the stem layouts the two stem passes above wrote.
        verticalCalculator.calculate(builder);

        buildLyricLayout(builder, new LyricLayoutBuilder.LineEdges(enteringLyricMark, lyricLimits));

        return buildLayoutResult(builder);
    }

    private void buildLyricLayout(LayoutResult.Builder builder, LyricLayoutBuilder.LineEdges edges) {
        var lyricResult = LyricLayoutBuilder.build(
            builder.lineColumns().columns(),
            lyricMeasurement.metrics().widths(),
            edges);

        for (var entry : lyricResult.boxes().entrySet()) {
            for (var box : entry.getValue()) {
                builder.addLyricBox(entry.getKey(), box);
            }
        }

        for (var entry : lyricResult.placeholders().entrySet()) {
            builder.addLyricPlaceholder(entry.getKey(), entry.getValue());
        }

        for (var connector : lyricResult.connectors()) {
            builder.addLyricConnector(connector);
        }

        builder.setLyricMarkIntoNextLine(lyricResult.markIntoNextLine());
    }

    /**
     * @param lineColumns hold at least one column
     * @param solution    the solve of {@code lineColumns}
     * @return the {@link HorizontalPlacement#pinnedElement}
     */
    private static @Nullable StaffElement placeColumnsHorizontally(
        LineColumns lineColumns, HorizontalSpacingCalculator.LineSolution solution) {

        var columns = lineColumns.columns();
        var line = lineColumns.line();
        var staffFit = solution.staffFit();

        columns.getFirst().setSpacedXSs(solution.firstXSs());

        // An infeasible solve carries no lengths — the struts it could not fit are the placement.
        var gapLengthsSs = switch (staffFit) {
            case WITHIN_STAFF -> solution.result().gapLengthsSs();
            case OVERFLOWS -> strutLengthsSs(solution.springs());
        };

        if (gapLengthsSs == null) {
            throw new IllegalStateException("solve succeeded but gapLengthsSs is null");
        }

        for (var i = 1; i < columns.size(); i++) {
            columns.get(i).setSpacedXSs(columns.get(i - 1).getSpacedXSs() + gapLengthsSs[i - 1]);
        }

        var lastColumn = columns.getLast();
        var lastElement = lastColumn.getElement();

        // Layout is the sole writer of the terminal's x position.
        //
        // An overflowing line is skipped: the chain above already placed the terminal on its
        // collision floor out past the staff, which is as far left as it may legally sit, so there
        // is no room to snap into and pulling it back toward the margin would land it on top of the
        // content it follows. Skipping is not merely the same answer by another route — the snap
        // recomputes the floor without the pair's outer neighbors, which understates it when the
        // column before the terminal hosts a grace note carrying a syllable.
        if (staffFit == StaffFit.WITHIN_STAFF
            && line.isLast()
            && lastElement.getType().terminalType() != null) {

            positionTerminalFlushRight(columns, line.getSong());

            return lastElement;
        }

        var barBeforeCautionaryXSs = solution.barBeforeCautionaryXSs();

        if (barBeforeCautionaryXSs != null) {
            // The solve kept the room of the cautionary clear, so this moves the bar only to the
            // right, and never onto the content in front of it.
            lastColumn.setSpacedXSs(barBeforeCautionaryXSs);

            return lastElement;
        }

        return null;
    }

    private static double[] strutLengthsSs(List<Spring> springs) {
        var lengthsSs = new double[springs.size()];

        for (var i = 0; i < springs.size(); i++) {
            lengthsSs[i] = springs.get(i).strutSs();
        }

        return lengthsSs;
    }

    /**
     * @param columns those of the last line, where the terminal is the last element; only that
     *                column is snapped flush-right, so interior {@code REPEAT_RIGHT}s stay in place
     */
    private static void positionTerminalFlushRight(List<ElementColumn> columns, Song song) {
        var lastColumn = columns.getLast();
        var flushRightXSs = lastColumn.getElement().getType().flushRightXSs(song.getLineWidthSs().value());

        // Snapping to the margin moves the terminal independently of the solved chain, so on a
        // line whose content already reaches the margin it could land on top of — or left of —
        // the preceding column.
        if (columns.size() > 1) {
            var prevColumn = columns.get(columns.size() - 2);
            var leftmostXSs = prevColumn.getSpacedXSs()
                + HorizontalSpacingCalculator.calculateMinimumPairDistanceSs(prevColumn, lastColumn);
            flushRightXSs = Math.max(flushRightXSs, leftmostXSs);
        }

        lastColumn.setSpacedXSs(flushRightXSs);
    }

    /**
     * The hit registry is the last thing layout computes, because it reads every other layout map.
     * It is attached to the same built result, since {@code build()} deep-copies every layout map
     * and calling it twice per line would double that work.
     */
    private LayoutResult buildLayoutResult(LayoutResult.Builder builder) {
        var geometry = builder.build();

        return geometry.withHitRegistry(
            HitRegionBuilder.build(builder.lineColumns().line(), geometry));
    }

    private void calculateBeams(LayoutResult.Builder builder) {
        var lineColumns = builder.lineColumns();
        var beams = lineColumns.line().spanRegistry().findSpans(Beam.class);

        for (var beam : beams) {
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
                    StemGeometry.stemCenterXSs(element, lineColumns.require(element).getXSs(), stemDirection),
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

            var solvedBeam = BeamScoring.solve(stemInputs, stemDirection);

            // Beam geometry in SongScribe layout space (Y-down positive).  startYSs is
            // the beam's outer edge at its left end; slope is Y-down per X.
            var startYSs = -solvedBeam.leftYUpSs() + stemDirection.ySign() * BeamMetrics.BEAM_THICKNESS_SS / 2.0;
            var slope = -solvedBeam.slopeYUp();

            // Beam thickening: angled beams appear thinner due to raster aliasing.
            // Compensate by increasing BEAM_DEPTH proportionally to 1/cos(angle),
            // clamped to the thickening factor's bounds.
            var angle = Math.atan(slope);
            var factor = Math.clamp(
                1.0 / Math.cos(angle), MIN_BEAM_THICKENING_FACTOR, MAX_BEAM_THICKENING_FACTOR);
            var thickeningSs = BEAM_DEPTH_SS * (factor - 1.0);
            var beamLine = new LayoutResult.BeamLine(solvedBeam.leftEndXSs(), startYSs, slope);

            var stemLayouts = new HashMap<StaffElement, LayoutResult.StemLayout>();

            // Only members run to the beam: a grace note's stem stops at its own length, so
            // it is left to calculateUnbeamedStems rather than measured here.
            for (var i = 0; i < memberCount; i++) {
                var member = members.get(i);
                var element = member.note();
                var geometry = computeBeamElementGeometry(element, lineColumns, stemDirection, beamLine);

                var elementYSs = geometry.elementYSs();
                var beamYSs = geometry.beamYSs();
                var stemLenSs = geometry.stemLenSs();

                var topYSs = stemDirection.isUp() ? beamYSs : elementYSs;
                var bottomYSs = stemDirection.isUp() ? elementYSs : beamYSs;

                // How far back French beaming pulls the drawn stem. Resolved here rather
                // than in StaffElementRenderer so the per-paint path stays a field read.
                var frenchShorteningLevels = member.frenchShortening();

                if (LogUtils.isTracingBeams(LOG)) {
                    LOG.debug(
                        "  stem [{}] {} sp={} dir={} elementY={} beamY={} stemLen={} "
                            + "(natural={}) french={}",
                        i,
                        element.getType(),
                        element.getStaffPosition(),
                        element.direction(),
                        String.format(STEM_LOG_FORMAT, elementYSs),
                        String.format(STEM_LOG_FORMAT, beamYSs),
                        String.format(STEM_LOG_FORMAT, stemLenSs),
                        String.format(STEM_LOG_FORMAT, MIN_STEM_SS),
                        frenchShorteningLevels);
                }

                stemLayouts.put(element, new LayoutResult.StemLayout(topYSs, bottomYSs, frenchShorteningLevels));
            }

            var beamLayout = new LayoutResult.BeamLayout(beamLine, stemDirection, thickeningSs, stemLayouts);
            builder.putBeamLayout(beam, beamLayout);
        }
    }

    private BeamElementGeometry computeBeamElementGeometry(
        NoteElement element, LineColumns lineColumns,
        Direction stemDirection, LayoutResult.BeamLine beamLine) {
        var elementYSs = element.getStaffPosition().toSs();
        var noteXSs = lineColumns.require(element).getXSs();
        var beamYSs = beamLine.yAtSs(StemGeometry.stemCenterXSs(element, noteXSs, stemDirection));
        var stemLenSs = stemDirection.isUp() ? (elementYSs - beamYSs) : (beamYSs - elementYSs);
        return new BeamElementGeometry(elementYSs, beamYSs, stemLenSs);
    }

    /** A grace note inside a beam's span belongs here too: its column is never beamed. */
    private void calculateUnbeamedStems(LayoutResult.Builder builder) {
        for (var col : builder.lineColumns().columns()) {
            if (!(col.getElement() instanceof NoteElement element)
                || col.beaming() == Beaming.BEAMED
                || !element.getType().isNoteWithStem()) {
                continue;
            }

            var elementYSs = element.getStaffPosition().toSs();
            var tipYSs = elementYSs + StemGeometry.unbeamedStemTipYSs(element);

            var topYSs = Math.min(elementYSs, tipYSs);
            var bottomYSs = Math.max(elementYSs, tipYSs);

            builder.putStemLayout(element, new LayoutResult.StemLayout(topYSs, bottomYSs, 0));
        }
    }

    private void calculateTies(LayoutResult.Builder builder, LineCrossingLimits crossingLimits) {
        var lineColumns = builder.lineColumns();

        for (var placement : lineColumns.line().ownedTies()) {
            var tieLayout = TieLayout.of(placement, lineColumns, crossingLimits);

            if (tieLayout != null) {
                builder.addTieLayout(tieLayout);
            }
        }
    }

    private void calculateSlides(LayoutResult.Builder builder) {
        var lineColumns = builder.lineColumns();
        var line = lineColumns.line();

        // The auto-maintained terminal barline can own no slide, so the effective count is enough.
        var elementCount = line.effectiveElementCount();

        for (var i = 0; i < elementCount; i++) {
            if (!(line.getElement(i) instanceof NoteElement note)) {
                continue;
            }

            var slideLayout = SlideLayout.of(
                line, i, index -> lineColumns.require(line.getElement(index)).getXSs());

            if (slideLayout != null) {
                builder.putSlideLayout(note, slideLayout);
            }
        }
    }

    private record BeamElementGeometry(
        double elementYSs,
        double beamYSs,
        double stemLenSs) {}
}
