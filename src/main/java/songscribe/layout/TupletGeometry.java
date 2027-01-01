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
import java.awt.Shape;
import java.awt.font.GlyphVector;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.Arrays;
import java.util.List;

import songscribe.dom.NoteElement;
import songscribe.dom.Tuplet;
import songscribe.dom.TupletGrade;
import songscribe.dom.UserOffset;
import songscribe.engraving.Staff;
import songscribe.engraving.StemMetrics;
import songscribe.engraving.TupletMetrics;
import songscribe.font.InkBounds;
import songscribe.font.LocalFonts;
import songscribe.font.TextMeasurement;

/**
 * Layout geometry for {@link Tuplet} brackets. {@code Tuplet} is a DOM type and may not depend on
 * {@code songscribe.layout}, so its geometry lives here.
 */
public final class TupletGeometry {

    private static final float TUPLET_FONT_SIZE_SS = 1.65f;

    private static final Font TUPLET_FONT = LocalFonts.load("C059-Italic.otf", TUPLET_FONT_SIZE_SS);

    private static final double GREATEST_NUMBER_INK_HEIGHT_SS = Arrays.stream(TupletGrade.values())
        .mapToDouble(grade -> NumberShape.of(grade).inkSs().height())
        .max()
        .orElseThrow();

    /**
     * The least width of a bracket's run. A tuplet of one element has a run of no width, over which
     * a bracket has no slope and reserves no room.
     */
    public static final double MIN_RUN_WIDTH_SS = 1.0;

    /**
     * How much further the gap for the number reaches right of the bracket's middle than left of it,
     * because the number is italic.
     */
    private static final double TUPLET_GAP_ITALIC_CORRECTION_SS = 0.1;

    private TupletGeometry() {}

    /** The number of a tuplet as shaped. */
    private record NumberShape(GlyphVector glyphs, InkBounds inkSs) {

        static NumberShape of(TupletGrade grade) {
            var text = String.valueOf(grade.number());

            return new NumberShape(
                TextMeasurement.glyphVector(text, TUPLET_FONT),
                TextMeasurement.inkBounds(text, TUPLET_FONT));
        }
    }

    /** How a tuplet is marked: by a bracket broken for its number, or by the number alone. */
    public enum Style {
        BRACKETED,
        NUMBER_ONLY;

        public static Style from(Tuplet tuplet) {
            return tuplet.isNumberOnly() ? NUMBER_ONLY : BRACKETED;
        }

        /**
         * The box is the same height for every {@link TupletGrade}, and the ink of the number of
         * every tuplet lies inside it, measured at the X of the number's center. The box of a
         * bracketed tuplet ends {@link TupletMetrics#BRACKET_ARM_INK_DEPTH_SS} below the path of the
         * bracket line, where the ink of the bracket ends.
         *
         * @return the height of the mark's box
         */
        public double heightSs() {
            return switch (this) {
                case BRACKETED -> bracketLineOffsetSs() + TupletMetrics.BRACKET_ARM_INK_DEPTH_SS;
                case NUMBER_ONLY -> GREATEST_NUMBER_INK_HEIGHT_SS;
            };
        }

        /**
         * The bracket line stands {@link TupletMetrics#BRACKET_PADDING_SS} above the line that the
         * mark clears, for either style, so the number of a number-only tuplet sits where that of a
         * bracketed one does.
         *
         * @return the gap from the bottom of the mark's box to the line that the mark clears
         */
        public double marginSs() {
            return switch (this) {
                case BRACKETED -> TupletMetrics.BRACKET_PADDING_SS - TupletMetrics.BRACKET_ARM_INK_DEPTH_SS;
                case NUMBER_ONLY -> TupletMetrics.BRACKET_PADDING_SS - bracketLineOffsetSs();
            };
        }
    }

    /**
     * @return how far the path of the bracket line lies below the top of the mark's box
     */
    private static double bracketLineOffsetSs() {
        return GREATEST_NUMBER_INK_HEIGHT_SS / 2.0;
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
         * The path of the left arm stands {@link TupletMetrics#ARM_EXTENSION_SS} left of the anchor
         * element's bound edge, and that of the right arm the same distance right of the end
         * element's. The bound edge at the left is the left edge of an up-stem, and otherwise the
         * left edge of the note head. At the right it is the right edge of the note head. A rest is
         * bounded by the two edges of its glyph. The anchor element's edge is taken at the left end
         * of the returned {@link #run}, and the end element's at its right end, so a widened run
         * moves the right arm out with it.
         *
         * @return an extent that no user offset moves, whose {@link #run} reaches from the X of the
         *         anchor column to the X of the end column, but is never narrower than
         *         {@value TupletGeometry#MIN_RUN_WIDTH_SS} staff spaces
         */
        public static BracketExtent of(LineColumns.SpanColumns columns) {
            var anchorXSs = columns.anchorColumn().getXSs();
            var run = new Footprint(
                anchorXSs, Math.max(MIN_RUN_WIDTH_SS, columns.endColumn().getXSs() - anchorXSs));
            var leftArmXSs = run.xSs() + boundEdgeOffsetSs(columns.anchorColumn(), SpanEnd.LEFT)
                - TupletMetrics.ARM_EXTENSION_SS;
            var rightArmXSs = run.rightXSs() + boundEdgeOffsetSs(columns.endColumn(), SpanEnd.RIGHT)
                + TupletMetrics.ARM_EXTENSION_SS;

            return new BracketExtent(run, Footprint.spanning(leftArmXSs, rightArmXSs));
        }

        /**
         * @return the horizontal run that the slope of the bracket is expressed over
         */
        public Footprint run() {
            return run;
        }

        /** From the path of the left arm to the path of the right arm. */
        public Footprint arms() {
            return arms;
        }

        /**
         * From the left edge of the left arm's stroke to the right edge of the right arm's stroke,
         * each {@link TupletMetrics#BRACKET_STROKE_SS} wide.
         */
        public Footprint inkFootprint() {
            return arms.expandedBy(TupletMetrics.BRACKET_STROKE_SS / 2);
        }

        public BracketExtent shiftedBy(double dxSs) {
            return new BracketExtent(run.shiftedBy(dxSs), arms.shiftedBy(dxSs));
        }

        /**
         * The line that the bracket must stay above, with no margin, from the left end of
         * {@link #run} to its right end.
         * <p>
         * Its slope is that of the contour from the first note to the last: the rise between the
         * tops of their two obstacles, over the distance from the left bound edge of the first to
         * the right bound edge of the last, as {@link #of} defines a bound edge. The line is level
         * when those tops and the two note heads on the staff do not move in the same direction,
         * including when either pair is level. It is never steeper than
         * {@value TupletMetrics#MAX_SLOPE_FACTOR}.
         * <p>
         * The line lies as low as it can with none of these above it: the top of each obstacle at
         * its column's X, the top of each script at the script's center X, and the tops of the first
         * and last obstacles at the X of the left and right arm.
         *
         * @param obstacles the spanned columns that are not rests, in line order; holds at least one
         *                  column whose element is a {@link NoteElement}
         * @invariant at least one of the tops listed above lies on the line
         */
        public Chord clearanceChord(List<ColumnObstacle> obstacles) {
            var dySs = slopeDySs(obstacles);
            var leftYSs = clearanceLeftYSs(obstacles, dySs);

            return new Chord(run.xSs(), run.rightXSs(), leftYSs, leftYSs + dySs);
        }

        private double slopeDySs(List<ColumnObstacle> obstacles) {
            var noteObstacles = obstacles.stream()
                .filter(obstacle -> obstacle.column().getElement() instanceof NoteElement)
                .toList();
            var leftEnd = noteObstacles.getFirst();
            var rightEnd = noteObstacles.getLast();

            // The tops are raised to the staff as by LilyPond's rv.unite(staff) and lv.unite(staff).
            var tipRise = rightEnd.topYSs() - leftEnd.topYSs();
            var edgeRunSs = boundEdgeXSs(rightEnd.column(), SpanEnd.RIGHT)
                - boundEdgeXSs(leftEnd.column(), SpanEnd.LEFT);
            var slope = tipRise / edgeRunSs;

            // Layout Y and a staff position both grow downward, so the two rises have the same sign
            // when the tops and the heads move in the same direction.
            var staffRise = rightEnd.column().getElement().seatSp().value()
                - leftEnd.column().getElement().seatSp().value();

            if (Math.signum(tipRise) != Math.signum((double) staffRise)) {
                slope = 0.0;
            }

            if (Math.abs(slope) > TupletMetrics.MAX_SLOPE_FACTOR) {
                slope = Math.copySign(TupletMetrics.MAX_SLOPE_FACTOR, slope);
            }

            return slope * run.widthSs();
        }

        private double clearanceLeftYSs(List<ColumnObstacle> obstacles, double dySs) {
            var anchorXSs = run.xSs();
            var slope = dySs / run.widthSs();
            var leftYSs = Double.POSITIVE_INFINITY;

            for (var obstacle : obstacles) {
                leftYSs = Math.min(leftYSs, obstacle.topYSs() - slope * (obstacle.column().getXSs() - anchorXSs));

                // The X of a script is LilyPond's script_x.center().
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

        private static double boundEdgeOffsetSs(ElementColumn column, SpanEnd end) {
            var headRightSs = column.getNoteheadWidthSs();

            // LilyPond's get_x_bound_item bounds a note by its up-stem, and any other note by its
            // head. The right edge of an up-stem is also the right edge of the head.
            if (end == SpanEnd.RIGHT) {
                return headRightSs;
            }

            var isUpStem = column.getElement() instanceof NoteElement note && note.isStemUp();

            return isUpStem ? headRightSs - StemMetrics.thicknessSs() : 0.0;
        }
    }

    /**
     * What one spanned column that is not a rest presents to a tuplet bracket.
     *
     * @param topYSs  the top of the column without its scripts, so that no script is projected from
     *                an arm edge; a top below the staff-top ceiling, which lies
     *                {@link TupletMetrics#STAFF_PADDING_SS} above the top line of the staff, is
     *                raised to it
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
     * A laid-out tuplet's mark in layout space: its number and, unless the number stands alone, its
     * bracket.
     */
    public static final class PlacedMark implements DecorationLayout {

        private final BracketExtent extent;
        private final NumberShape number;
        private final Style style;
        private final double topYSs;
        private final double riseSs;

        private PlacedMark(
            BracketExtent extent, NumberShape number, Style style, double topYSs, double riseSs
        ) {
            this.extent = extent;
            this.number = number;
            this.style = style;
            this.topYSs = topYSs;
            this.riseSs = riseSs;
        }

        public static PlacedMark clearing(
            BracketExtent extent, Tuplet tuplet, List<ColumnObstacle> obstacles) {

            var style = Style.from(tuplet);
            var clearance = extent.clearanceChord(obstacles);

            return new PlacedMark(
                extent,
                NumberShape.of(tuplet.getGrade()),
                style,
                clearance.yStartSs() - style.marginSs() - style.heightSs(),
                clearance.yEndSs() - clearance.yStartSs());
        }

        public Style style() {
            return style;
        }

        /** The left end of the run that the slope is expressed over. */
        @Override
        public double xSs() {
            return extent.run().xSs();
        }

        /** The top of the box at {@link #xSs}. */
        @Override
        public double ySs() {
            return topYSs;
        }

        @Override
        public double widthSs() {
            return extent.run().widthSs();
        }

        @Override
        public double heightSs() {
            return style.heightSs();
        }

        /** The horizontal room that the mark takes, which a mark stacked over it clears. */
        public Footprint reservedFootprint() {
            return switch (style) {
                case BRACKETED -> extent.inkFootprint();
                case NUMBER_ONLY -> extent.run();
            };
        }

        /** Over the whole of {@link #reservedFootprint}. */
        @Override
        public List<Chord> topEdge() {
            var reserved = reservedFootprint();
            var leftXSs = reserved.xSs();
            var rightXSs = reserved.rightXSs();

            return List.of(new Chord(leftXSs, rightXSs, boxTopYAtSs(leftXSs), boxTopYAtSs(rightXSs)));
        }

        /** Over the whole of {@link #reservedFootprint}. */
        @Override
        public double lowestYSs() {
            var reserved = reservedFootprint();

            return Math.max(boxTopYAtSs(reserved.xSs()), boxTopYAtSs(reserved.rightXSs())) + heightSs();
        }

        @Override
        public PlacedMark shiftedBy(UserOffset offset) {
            return new PlacedMark(
                extent.shiftedBy(offset.xSs().value()), number, style, topYSs + offset.ySs().value(), riseSs);
        }

        /** The vertical values stay, the rise over the whole run included. */
        public PlacedMark movedTo(BracketExtent movedExtent) {
            return new PlacedMark(movedExtent, number, style, topYSs, riseSs);
        }

        /** @return the glyphs of the number, which the caller does not change */
        public GlyphVector numberGlyphs() {
            return number.glyphs();
        }

        /** @return a new rectangle, the box of the number's ink where it is drawn */
        public Rectangle2D numberInkSs() {
            var inkSs = number.inkSs();
            var originSs = numberOriginSs();

            return new Rectangle2D.Double(
                originSs.getX() + inkSs.leftBearing(),
                originSs.getY() - inkSs.aboveBaseline(),
                inkSs.width(),
                inkSs.height());
        }

        /**
         * In a bracket, the ink of the number is centered in the gap. A number with no bracket has
         * its origin half the width of its ink left of the center, so ink that does not start at the
         * origin stands off center by that distance.
         *
         * @return the glyph origin of {@link #numberGlyphs}
         */
        public Point2D numberOriginSs() {
            var inkSs = number.inkSs();
            var centerXSs = numberCenterXSs();
            var halfInkWidthSs = inkSs.width() / 2;

            var originXSs = switch (style) {
                case BRACKETED -> centerXSs - halfInkWidthSs - inkSs.leftBearing();
                // Do not center the ink here.
                case NUMBER_ONLY -> centerXSs - halfInkWidthSs;
            };
            var inkCenterAboveBaselineSs = inkSs.aboveBaseline() - inkSs.height() / 2;

            // The line is sloped, so it is evaluated at the center of the number. The Y of its left
            // end drops the number onto an ascending beam.
            return new Point2D.Double(originXSs, bracketLineYAtSs(centerXSs) + inkCenterAboveBaselineSs);
        }

        /**
         * @return the polylines of the two arms' paths, the left one first, each with its arm and its
         *         half of the bracket line, which the gap for the number separates; empty for a
         *         number with no bracket. The ink of the number lies between the inner ends of the two
         *         paths, at least {@link TupletMetrics#NUMBER_GAP_SS} from each.
         */
        public List<Point2D[]> armPathsSs() {
            if (style == Style.NUMBER_ONLY) {
                return List.of();
            }

            var halfGapSs = number.glyphs().getLogicalBounds().getWidth() / 2.0 + TupletMetrics.NUMBER_GAP_SS;
            var centerXSs = numberCenterXSs();
            var gapLeftXSs = centerXSs - halfGapSs;
            var gapRightXSs = centerXSs + halfGapSs;
            var leftArmXSs = leftArmXSs();
            var rightArmXSs = rightArmXSs();

            return List.of(
                new Point2D[]{
                    new Point2D.Double(leftArmXSs, armInkBottomYAtSs(leftArmXSs)),
                    new Point2D.Double(leftArmXSs, bracketLineYAtSs(leftArmXSs)),
                    new Point2D.Double(gapLeftXSs, bracketLineYAtSs(gapLeftXSs))
                },
                new Point2D[]{
                    new Point2D.Double(gapRightXSs, bracketLineYAtSs(gapRightXSs)),
                    new Point2D.Double(rightArmXSs, bracketLineYAtSs(rightArmXSs)),
                    new Point2D.Double(rightArmXSs, armInkBottomYAtSs(rightArmXSs))
                });
        }

        /**
         * A tilted bracket takes in no empty corners, and the whole tuplet is one shape.
         *
         * @return the outline of the tuplet's ink: the box of the number's ink and, for a bracket,
         *         the area under the bracket line
         * @invariant every point inside {@link #numberInkSs} is inside the outline
         */
        public Shape inkOutlineSs() {
            var numberBoxSs = numberInkSs();

            if (style == Style.NUMBER_ONLY) {
                return numberBoxSs;
            }

            var leftArmXSs = leftArmXSs();
            var rightArmXSs = rightArmXSs();
            var halfStrokeSs = TupletMetrics.BRACKET_STROKE_SS / 2;
            var inkFootprint = extent.inkFootprint();
            var leftInkXSs = inkFootprint.xSs();
            var rightInkXSs = inkFootprint.rightXSs();

            // Wound left to right along the top and back along the bottom, the direction the
            // appended number rect is wound in. The two subpaths overlap where the number hangs below
            // the bracket line, and opposite windings would cancel each other out there under the
            // non-zero rule, punching a hole through the middle of the tuplet.
            var outlineSs = new Path2D.Double();
            outlineSs.moveTo(leftInkXSs, bracketLineYAtSs(leftArmXSs) - halfStrokeSs);
            outlineSs.lineTo(rightInkXSs, bracketLineYAtSs(rightArmXSs) - halfStrokeSs);
            outlineSs.lineTo(rightInkXSs, armInkBottomYAtSs(rightArmXSs));
            outlineSs.lineTo(leftInkXSs, armInkBottomYAtSs(leftArmXSs));
            outlineSs.closePath();
            outlineSs.append(numberBoxSs, false);

            return outlineSs;
        }

        private double leftArmXSs() {
            return extent.arms().xSs();
        }

        private double rightArmXSs() {
            return extent.arms().rightXSs();
        }

        private double numberCenterXSs() {
            var middleXSs = (leftArmXSs() + rightArmXSs()) / 2;

            return switch (style) {
                case BRACKETED -> middleXSs + TUPLET_GAP_ITALIC_CORRECTION_SS / 2;
                case NUMBER_ONLY -> middleXSs;
            };
        }

        /** The slope holds past both ends of the run, so an X outside it extrapolates the slope. */
        public double boxTopYAtSs(double xSs) {
            return topYSs + riseSs / widthSs() * (xSs - xSs());
        }

        /** For a number with no bracket, the line where the bracket line of a bracketed tuplet runs. */
        private double bracketLineYAtSs(double xSs) {
            return boxTopYAtSs(xSs) + bracketLineOffsetSs();
        }

        /** @param xSs the X of the path of an arm */
        private double armInkBottomYAtSs(double xSs) {
            return bracketLineYAtSs(xSs) + TupletMetrics.BRACKET_ARM_INK_DEPTH_SS;
        }
    }
}
