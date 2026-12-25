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
import java.util.function.Supplier;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.Beam;
import songscribe.dom.Direction;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.engraving.BeamMetrics;
import songscribe.engraving.StemMetrics;
import songscribe.layout.stacking.DisplacedDecorations;
import songscribe.layout.stacking.VerticalStackingCalculator;
import songscribe.util.LogUtils;

/**
 * Lays out one staff line. Layout always gives a result, also for a line whose content does not fit
 * the staff.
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
     *                          or {@link LyricLayoutBuilder.EnteringMark#NONE} for the first line
     */
    public LayoutResult layout(Line line, LyricLayoutBuilder.EnteringMark enteringLyricMark) {
        return holdingBeamDirections(line, () -> layoutHoldingBeamDirections(line, enteringLyricMark));
    }

    /**
     * What {@link #layout} gives for the same line and the same entering mark.
     *
     * @param nudges               the nudges of the columns
     * @param lyricMarkIntoNextLine the next line's entering mark
     */
    record NudgedLine(HorizontalNudges nudges, LyricLayoutBuilder.EnteringMark lyricMarkIntoNextLine) {}

    /**
     * @param line              must be in its song, as for {@link #layout}
     * @param enteringLyricMark as for {@link #layout}
     */
    NudgedLine horizontalNudges(Line line, LyricLayoutBuilder.EnteringMark enteringLyricMark) {
        return holdingBeamDirections(line, () -> {
            var placed = placeHorizontally(line, enteringLyricMark);
            var lyricLayout = buildLyricLayout(placed.placement(), lyricMeasurement, enteringLyricMark);

            return new NudgedLine(placed.nudges(), lyricLayout.markIntoNextLine());
        });
    }

    /**
     * The layout of a line with some of its elements moved, for a preview.
     *
     * @param committed         a result of {@link #layout}, whose line holds the elements that it laid out
     * @param enteringLyricMark the mark that {@code committed} was laid out with
     * @invariant each element stands {@link ColumnDisplacement#shiftSsAt} of its index right of its X in
     *     {@code committed}
     * @invariant the heights are those of {@code committed}, and each mark has the Y, the rise and the
     *     height that it has there
     * @invariant the horizontal extent of each mark is what the rule of that mark gives for the displaced
     *     columns
     */
    public static LayoutResult displaced(
        LayoutResult committed, ColumnDisplacement displacement, LyricLayoutBuilder.EnteringMark enteringLyricMark) {

        return holdingBeamDirections(
            committed.lineColumns().line(),
            () -> displacedHoldingBeamDirections(committed, displacement, enteringLyricMark));
    }

    private static LayoutResult displacedHoldingBeamDirections(
        LayoutResult committed, ColumnDisplacement displacement, LyricLayoutBuilder.EnteringMark enteringLyricMark) {

        var builder = LayoutResult.builder(
            committed.lyricMeasurement(), committed.placement().displacedBy(displacement));

        moveBeams(committed, builder);

        return layOutMarks(builder, enteringLyricMark, () -> {
            DisplacedDecorations.place(committed, displacement, builder);
            builder.copyHeightsFrom(committed);
        });
    }

    /** A second scoring could tilt a beam in another way, so each keeps the Y of its two ends. */
    private static void moveBeams(LayoutResult committed, LayoutResult.Builder builder) {
        var lineColumns = builder.lineColumns();

        for (var beam : lineColumns.line().spanRegistry().findSpans(Beam.class)) {
            var committedLayout = committed.requireBeamLayout(beam);
            var direction = committedLayout.direction();
            var committedLine = committedLayout.line();
            var ends = BeamEnds.of(beam);
            var committedFootprint = ends.inkFootprint(direction, committed);
            var footprint = ends.inkFootprint(direction, lineColumns);

            var leftYSs = committedLine.yAtSs(committedFootprint.xSs());
            var riseSs = committedLine.yAtSs(committedFootprint.rightXSs()) - leftYSs;
            var beamLine = new LayoutResult.BeamLine(footprint.xSs(), leftYSs, riseSs / footprint.widthSs());

            builder.putBeamLayout(beam, beamLayoutOn(beamLine, beam, committedLayout.thickeningSs(), lineColumns));
        }
    }

    private static <T> T holdingBeamDirections(Line line, Supplier<T> work) {
        // Every pass of a layout asks each beamed note for its stem direction, and each answer is
        // its beam's; holding the directions computes each beam's once for the whole layout.
        try (var _ = Beam.holdDirections(line.spanRegistry().findSpans(Beam.class))) {
            return work.get();
        }
    }

    private HorizontalPlacement.Placed placeHorizontally(
        Line line, LyricLayoutBuilder.EnteringMark enteringLyricMark) {

        return HorizontalPlacement.of(
            columnBuilder.buildColumns(line), lyricMeasurement.metrics().widths(), enteringLyricMark);
    }

    private LayoutResult layoutHoldingBeamDirections(
        Line line, LyricLayoutBuilder.EnteringMark enteringLyricMark) {
        // The columns stand at their final X, so everything below can read them.
        var builder = LayoutResult.builder(
            lyricMeasurement, placeHorizontally(line, enteringLyricMark).placement());

        calculateBeams(builder);

        return layOutMarks(builder, enteringLyricMark, () -> verticalCalculator.calculate(builder));
    }

    /**
     * @param builder          holds the beam layouts
     * @param placeDecorations writes the stacked decorations and the heights of the line; it can read the
     *                         stems, the ties and the slides
     */
    private static LayoutResult layOutMarks(
        LayoutResult.Builder builder, LyricLayoutBuilder.EnteringMark enteringLyricMark, Runnable placeDecorations) {

        var placement = builder.placement();
        var tieLimits = LineCrossingLimits.forTies(
            placement.staffHeader(), placement.lineColumns(), placement.cautionaryPlacement());

        calculateUnbeamedStems(builder);
        calculateTies(builder, tieLimits);
        calculateSlides(builder);
        placeDecorations.run();

        return buildLayoutResult(
            builder, buildLyricLayout(placement, builder.lyricMeasurement(), enteringLyricMark));
    }

    private static LyricLayoutBuilder.Result buildLyricLayout(
        HorizontalPlacement placement,
        LyricMeasurement lyricMeasurement,
        LyricLayoutBuilder.EnteringMark enteringLyricMark) {

        var lineColumns = placement.lineColumns();
        var lyricLimits = LineCrossingLimits.forLyrics(
            placement.staffHeader(), lineColumns, placement.cautionaryPlacement());

        return LyricLayoutBuilder.build(
            lineColumns.columns(),
            lyricMeasurement.metrics().widths(),
            new LyricLayoutBuilder.LineEdges(enteringLyricMark, lyricLimits));
    }

    private static LayoutResult buildLayoutResult(
        LayoutResult.Builder builder, LyricLayoutBuilder.Result lyricLayout) {

        // The hit registry reads every other layout map, so it comes last. It is attached to the same
        // built result, because build() copies every map.
        var geometry = builder.build(lyricLayout);

        return geometry.withHitRegistry(
            HitRegionBuilder.build(builder.lineColumns().line(), geometry));
    }

    private static void calculateBeams(LayoutResult.Builder builder) {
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

            var solvedBeam = BeamScoring.solve(stemInputs, stemDirection);

            // Beam geometry in SongScribe layout space (Y-down positive).  startYSs is
            // the beam's outer edge at its left end; slope is Y-down per X.
            var startYSs = -solvedBeam.leftYUpSs() + stemDirection.ySign() * BeamMetrics.BEAM_THICKNESS_SS / 2.0;
            var slope = -solvedBeam.slopeYUp();

            // Beam thickening: angled beams appear thinner due to raster aliasing.
            // Compensate by increasing BEAM_DEPTH_SS proportionally to 1/cos(angle),
            // clamped to the thickening factor's bounds.
            var angle = Math.atan(slope);
            var factor = Math.clamp(
                1.0 / Math.cos(angle), MIN_BEAM_THICKENING_FACTOR, MAX_BEAM_THICKENING_FACTOR);
            var thickeningSs = BEAM_DEPTH_SS * (factor - 1.0);
            var beamLine = new LayoutResult.BeamLine(solvedBeam.leftEndXSs(), startYSs, slope);

            builder.putBeamLayout(beam, beamLayoutOn(beamLine, beam, thickeningSs, lineColumns));
        }
    }

    /**
     * @param beamLine     of {@code beam}, over {@code lineColumns}
     * @param thickeningSs as {@link LayoutResult.BeamLayout#thickeningSs}
     */
    private static LayoutResult.BeamLayout beamLayoutOn(
        LayoutResult.BeamLine beamLine, Beam beam, double thickeningSs, LineColumns lineColumns) {

        var stemDirection = beam.direction();
        var members = beam.members();
        var stemLayouts = new HashMap<StaffElement, LayoutResult.StemLayout>();

        // Only members run to the beam: a grace note's stem stops at its own length, so
        // it is left to calculateUnbeamedStems rather than measured here.
        for (var i = 0; i < members.size(); i++) {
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

        return new LayoutResult.BeamLayout(beamLine, stemDirection, thickeningSs, stemLayouts);
    }

    private static BeamElementGeometry computeBeamElementGeometry(
        NoteElement element, LineColumns lineColumns,
        Direction stemDirection, LayoutResult.BeamLine beamLine) {
        var elementYSs = element.getStaffPosition().toSs();
        var beamYSs = beamLine.yAtSs(lineColumns.stemCenterXSs(element, stemDirection));
        var stemLenSs = stemDirection.isUp() ? (elementYSs - beamYSs) : (beamYSs - elementYSs);
        return new BeamElementGeometry(elementYSs, beamYSs, stemLenSs);
    }

    /** A grace note inside a beam's span belongs here too: its column is never beamed. */
    private static void calculateUnbeamedStems(LayoutResult.Builder builder) {
        for (var col : builder.lineColumns().columns()) {
            if (!(col.getElement() instanceof NoteElement element)
                || col.beaming() == Beaming.BEAMED
                || !element.getType().isNoteWithStem()) {
                continue;
            }

            builder.putStemLayout(element, LayoutResult.StemLayout.unbeamed(element));
        }
    }

    private static void calculateTies(LayoutResult.Builder builder, LineCrossingLimits crossingLimits) {
        var lineColumns = builder.lineColumns();

        for (var placement : lineColumns.line().ownedTies()) {
            var tieLayout = TieLayout.of(placement, lineColumns, crossingLimits);

            if (tieLayout != null) {
                builder.addTieLayout(tieLayout);
            }
        }
    }

    private static void calculateSlides(LayoutResult.Builder builder) {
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
