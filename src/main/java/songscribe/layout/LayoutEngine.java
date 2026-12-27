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

import java.util.function.Function;
import java.util.function.Supplier;

import songscribe.dom.Beam;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.layout.stacking.DisplacedDecorations;
import songscribe.layout.stacking.VerticalStackingCalculator;

/**
 * Lays out one staff line. Layout always gives a result, also for a line whose content does not fit
 * the staff.
 */
public class LayoutEngine {

    private final LyricMeasurement lyricMeasurement;

    private final ElementColumnBuilder columnBuilder;

    public LayoutEngine(LyricMeasurement lyricMeasurement) {
        this.lyricMeasurement = lyricMeasurement;
        columnBuilder = new ElementColumnBuilder(lyricMeasurement);
    }

    /**
     * @param line              must be in its song, because only the first line of a song has the song's
     *                          tempo mark and the credits above it, and only the last line ends with
     *                          the final barline at the end of the staff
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
            var lyricLayout = buildLyricLayout(placed.placement(), lyricMeasurement);

            return new NudgedLine(placed.nudges(), lyricLayout.markIntoNextLine());
        });
    }

    /**
     * @param committed a result of {@link #layout}, whose line holds the elements that it laid out
     * @invariant each element stands {@link ColumnDisplacement#shiftSsAt} of its index right of its X in
     *     {@code committed}
     * @invariant the heights are those of {@code committed}, and each mark has the Y, the rise and the
     *     height that it has there
     * @invariant the horizontal extent of each mark is what the rule of that mark gives for the displaced
     *     columns
     * @invariant the song's tempo mark and the credits stand where they stand in {@code committed}
     */
    public static LayoutResult displaced(LayoutResult committed, ColumnDisplacement displacement) {
        return holdingBeamDirections(
            committed.lineColumns().line(),
            () -> displacedHoldingBeamDirections(committed, displacement));
    }

    private static LayoutResult displacedHoldingBeamDirections(
        LayoutResult committed, ColumnDisplacement displacement) {

        return layOutMarks(
            committed.placement().displacedBy(displacement),
            committed.lyricMeasurement(),
            builder -> {
                moveBeams(committed, builder);
                DisplacedDecorations.place(committed, displacement, builder);

                return committed.heights();
            });
    }

    private static void moveBeams(LayoutResult committed, LayoutResult.Builder builder) {
        var lineColumns = builder.lineColumns();

        for (var beam : lineColumns.line().spanRegistry().findSpans(Beam.class)) {
            builder.putBeamLayout(beam, BeamLayout.moved(beam, committed, lineColumns));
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
        return layOutMarks(
            placeHorizontally(line, enteringLyricMark).placement(),
            lyricMeasurement,
            builder -> {
                calculateBeams(builder);

                return VerticalStackingCalculator.calculate(builder);
            });
    }

    /**
     * @param placeBeamsAndDecorations writes the beam layouts and the stacked decorations and answers the
     *                                 heights of the line; it can read the unbeamed stems, the ties and
     *                                 the slides
     */
    private static LayoutResult layOutMarks(
        HorizontalPlacement placement,
        LyricMeasurement lyricMeasurement,
        Function<LayoutResult.Builder, LayoutResult.LineHeights> placeBeamsAndDecorations) {

        var builder = LayoutResult.builder(lyricMeasurement, placement);
        var tieLimits = LineCrossingLimits.forTies(
            placement.staffHeader(), placement.lineColumns(), placement.cautionaryPlacement());

        calculateUnbeamedStems(builder);
        calculateTies(builder, tieLimits);
        calculateSlides(builder);
        var heights = placeBeamsAndDecorations.apply(builder);

        return builder.build(buildLyricLayout(placement, lyricMeasurement), heights);
    }

    private static LyricLayoutBuilder.Result buildLyricLayout(
        HorizontalPlacement placement, LyricMeasurement lyricMeasurement) {

        var lineColumns = placement.lineColumns();
        var lyricLimits = LineCrossingLimits.forLyrics(
            placement.staffHeader(), lineColumns, placement.cautionaryPlacement());

        return LyricLayoutBuilder.build(
            lineColumns.columns(),
            lyricMeasurement.metrics().widths(),
            new LyricLayoutBuilder.LineEdges(placement.enteringLyricMark(), lyricLimits));
    }

    private static void calculateBeams(LayoutResult.Builder builder) {
        var lineColumns = builder.lineColumns();
        var beams = lineColumns.line().spanRegistry().findSpans(Beam.class);

        for (var beam : beams) {
            builder.putBeamLayout(beam, BeamLayout.scored(beam, lineColumns));
        }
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

            var slideLayout = SlideLayout.of(lineColumns, i);

            if (slideLayout != null) {
                builder.putSlideLayout(note, slideLayout);
            }
        }
    }
}
