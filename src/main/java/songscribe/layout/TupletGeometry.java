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

import java.awt.Font;
import java.util.List;

import songscribe.dom.NoteElement;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.engraving.Staff;
import songscribe.engraving.StemMetrics;
import songscribe.engraving.TupletMetrics;
import songscribe.font.LocalFonts;
import songscribe.font.TextMeasurement;

/**
 * Layout geometry for {@link Tuplet} brackets. {@code Tuplet} is a DOM type and may not depend on
 * {@code songscribe.layout} or hold a font, so everything that needs {@link LocalFonts} or
 * {@link TextMeasurement} lives here.
 */
public final class TupletGeometry {

    private static final float TUPLET_FONT_SIZE_SS = 1.65f;

    public static final Font TUPLET_FONT = LocalFonts.load("C059-Italic.otf", TUPLET_FONT_SIZE_SS);

    public static final double TUPLET_NUMBER_INK_HEIGHT_SS =
        TextMeasurement.inkHeight(TextMeasurement.requireVisualBounds("3", TUPLET_FONT));

    /**
     * A zero-width collision region reserves nothing, so a span whose elements have not been
     * separated yet still claims one staff space.
     */
    private static final double MIN_SPAN_WIDTH_SS = 1.0;

    private TupletGeometry() {}

    public enum Style {
        BRACKETED,
        NUMBER_ONLY;

        public static Style from(Tuplet tuplet) {
            return tuplet.isNumberOnly() ? NUMBER_ONLY : BRACKETED;
        }

        public double heightSs() {
            return switch (this) {
                case BRACKETED -> bracketLineOffsetSs() + TupletMetrics.BRACKET_ARM_INK_DEPTH_SS;
                case NUMBER_ONLY -> TUPLET_NUMBER_INK_HEIGHT_SS;
            };
        }

        /**
         * Places the bracket line {@link TupletMetrics#BRACKET_PADDING_SS} above the worst note
         * tip for either style.
         */
        public double marginSs() {
            return switch (this) {
                case BRACKETED -> TupletMetrics.BRACKET_PADDING_SS - TupletMetrics.BRACKET_ARM_INK_DEPTH_SS;
                case NUMBER_ONLY -> TupletMetrics.BRACKET_PADDING_SS - bracketLineOffsetSs();
            };
        }
    }

    /**
     * Measured by {@link TextMeasurement} rather than in the paint-time font render context, so
     * it is available when hit regions are built at layout time.
     */
    public static double numberInkWidthSs(TupletGrade grade) {
        return TextMeasurement.requireVisualBounds(String.valueOf(grade.number()), TUPLET_FONT).getWidth();
    }

    public static double bracketLineOffsetSs() {
        return TUPLET_NUMBER_INK_HEIGHT_SS / 2.0;
    }

    /** The horizontal geometry of one tuplet's bracket on its line. */
    public static final class BracketExtent {

        private final Footprint run;
        private final Footprint arms;

        private BracketExtent(Footprint run, Footprint arms) {
            this.run = run;
            this.arms = arms;
        }

        /**
         * @param elementRun from the X of the anchor element to the X of the end element
         */
        public static BracketExtent of(Footprint elementRun, LineColumns.SpanColumns columns) {
            var run = new Footprint(elementRun.xSs(), Math.max(MIN_SPAN_WIDTH_SS, elementRun.widthSs()));
            var leftArmXSs = run.xSs() + boundEdgeOffsetSs(columns.anchorColumn(), SpanEnd.LEFT)
                - TupletMetrics.ARM_EXTENSION_SS;
            var rightArmXSs = run.rightXSs() + boundEdgeOffsetSs(columns.endColumn(), SpanEnd.RIGHT)
                + TupletMetrics.ARM_EXTENSION_SS;

            return new BracketExtent(run, Footprint.spanning(leftArmXSs, rightArmXSs));
        }

        /** The anchor-to-end run the slope is expressed over. */
        public Footprint run() {
            return run;
        }

        /** From the path of the left arm to the path of the right arm. */
        public Footprint arms() {
            return arms;
        }

        /**
         * The sloped line over the run that the bracket must stay above, with no margin.
         *
         * @param obstacles the spanned columns that are not rests, in line order; holds at least one
         *                  column whose element is a {@link NoteElement}
         */
        public Chord clearanceChord(List<ColumnObstacle> obstacles) {
            var dySs = slopeDySs(obstacles);
            var leftYSs = clearanceLeftYSs(obstacles, dySs);

            return new Chord(run.xSs(), run.rightXSs(), leftYSs, leftYSs + dySs);
        }

        /**
         * Layout Y is up-negative while the staff position increases downward. The slope is kept
         * only when the tip rise and the staff rise agree in sign; a disagreement (or a flat staff
         * or contour) collapses it to 0.
         */
        private double slopeDySs(List<ColumnObstacle> obstacles) {
            var noteObstacles = obstacles.stream()
                .filter(obstacle -> obstacle.column().getElement() instanceof NoteElement)
                .toList();
            var leftEnd = noteObstacles.getFirst();
            var rightEnd = noteObstacles.getLast();

            // Step 1: contour slope = outer-tip rise spread over LilyPond's head/stem-edge run
            // (x0 = left endpoint's left edge, x1 = right endpoint's right edge). This run is wider
            // than the note-center span, so the slope is proportionally shallower than the raw tips.
            // Each outer endpoint is already floored to the staff-top ceiling, mirroring LilyPond's
            // rv.unite(staff) / lv.unite(staff): an endpoint whose own tip sits inside the staff
            // contributes the staff edge, not its tip.
            var tipRise = rightEnd.topYSs() - leftEnd.topYSs();
            var edgeRunSs = boundEdgeXSs(rightEnd.column(), SpanEnd.RIGHT)
                - boundEdgeXSs(leftEnd.column(), SpanEnd.LEFT);
            var slope = tipRise / edgeRunSs;

            // Step 2: contour veto (chord-free). A valid ascending/descending contour has tipRise and
            // staffRise pointing the same way; if they disagree — or either is flat — force flat.
            var staffRise = rightEnd.column().getElement().seatSp().value()
                - leftEnd.column().getElement().seatSp().value();

            if (Math.signum(tipRise) != Math.signum((double) staffRise)) {
                slope = 0.0;
            }

            // Step 3: slope clamp.
            if (Math.abs(slope) > TupletMetrics.MAX_SLOPE_FACTOR) {
                slope = Math.copySign(TupletMetrics.MAX_SLOPE_FACTOR, slope);
            }

            return slope * run.widthSs();
        }

        /**
         * The vertical arms extend beyond the outer columns, so the anchor and end notehead tips are
         * folded a second time from the arm X positions. Scripts are folded only at their own center
         * X, never from the arm edge.
         */
        private double clearanceLeftYSs(List<ColumnObstacle> obstacles, double dySs) {
            var anchorXSs = run.xSs();
            var slope = dySs / run.widthSs();
            var leftYSs = Double.POSITIVE_INFINITY;

            for (var obstacle : obstacles) {
                // The notehead/stem/beam tip folds at the column's own X (its note-column bounds).
                leftYSs = Math.min(leftYSs, obstacle.topYSs() - slope * (obstacle.column().getXSs() - anchorXSs));

                // Each script folds at its own center X, mirroring LilyPond's script_x.center().
                for (var script : obstacle.scripts()) {
                    leftYSs = Math.min(leftYSs, script.topYSs() - slope * (script.centerXSs() - anchorXSs));
                }
            }

            leftYSs = Math.min(leftYSs, obstacles.getFirst().topYSs() - slope * (arms.xSs() - anchorXSs));
            leftYSs = Math.min(leftYSs, obstacles.getLast().topYSs() - slope * (arms.rightXSs() - anchorXSs));

            return leftYSs;
        }

        private static double boundEdgeXSs(ElementColumn column, SpanEnd end) {
            return column.getXSs() + boundEdgeOffsetSs(column, end);
        }

        /**
         * Mirrors LilyPond's {@code get_x_bound_item}: an up-stem is bounded by its stem edge, any
         * other column by its note-head outer edge; ledger lines, dots, accidentals and flags are
         * excluded.
         *
         * @return the offset of the edge from the column's X
         */
        private static double boundEdgeOffsetSs(ElementColumn column, SpanEnd end) {
            var headRightSs = column.getNoteheadWidthSs();

            // Right endpoint contributes its RIGHT edge. An up-stem's right edge coincides with the
            // head's right edge, so the stem-bound and head-bound cases both resolve to the head's.
            if (end == SpanEnd.RIGHT) {
                return headRightSs;
            }

            // Left endpoint contributes its LEFT edge. An up-stem is bounded by the stem, whose left
            // edge sits one stem thickness inside the head's right edge; any other column (down-stem
            // or stemless) by the head's outer (left) edge.
            var isUpStem = column.getElement() instanceof NoteElement note && note.isStemUp();

            return isUpStem ? headRightSs - StemMetrics.thicknessSs() : 0.0;
        }
    }

    /**
     * What one spanned column that is not a rest presents to a tuplet bracket.
     *
     * @param topYSs  the top of the column without its scripts, so that no script is projected from
     *                an arm edge; a top below the staff-top ceiling is raised to it
     * @param scripts the scripts of the column that the bracket clears
     */
    public record ColumnObstacle(ElementColumn column, double topYSs, List<ScriptObstacle> scripts) {

        private static final double STAFF_TOP_CEILING_Y_SS = -Staff.STAFF_HALF_SS - TupletMetrics.STAFF_PADDING_SS;

        public ColumnObstacle {
            topYSs = Math.min(topYSs, STAFF_TOP_CEILING_Y_SS);
            scripts = List.copyOf(scripts);
        }
    }

    /** A script that a tuplet bracket clears: its top, and the X of its center. */
    public record ScriptObstacle(double topYSs, double centerXSs) {}

    /**
     * A laid-out tuplet's bracket frame in layout space. The renderer and the hit region both read
     * the bracket from here.
     */
    public static final class BracketFrame {

        private final BracketExtent extent;
        private final LayoutResult.DecorationLayout.Sloped layout;

        private BracketFrame(BracketExtent extent, LayoutResult.DecorationLayout.Sloped layout) {
            this.extent = extent;
            this.layout = layout;
        }

        public static BracketFrame from(
            Tuplet tuplet, LayoutResult.DecorationLayout.Sloped layout, LayoutResult layoutResult
        ) {
            var columns = new LineColumns.SpanColumns(
                layoutResult.requireElementColumn(tuplet.getAnchorElement()),
                layoutResult.requireElementColumn(tuplet.getEndElement()));
            var extent = BracketExtent.of(new Footprint(layout.xSs(), layout.widthSs()), columns);

            return new BracketFrame(extent, layout);
        }

        public double leftEdgeXSs() {
            return extent.arms().xSs();
        }

        public double rightEdgeXSs() {
            return extent.arms().rightXSs();
        }

        public double centerXSs() {
            return (leftEdgeXSs() + rightEdgeXSs()) / 2;
        }

        public double boxTopYAtSs(double xSs) {
            return layout.topYAtSs(xSs);
        }

        public double bracketLineYAtSs(double xSs) {
            return boxTopYAtSs(xSs) + bracketLineOffsetSs();
        }
    }
}
