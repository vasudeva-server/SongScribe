/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.dom;

import java.util.function.Function;

import songscribe.util.LengthUnit;

/**
 * The four margins of a page, each from the edge of the paper.
 *
 * <p>The margins can be ones that no page may have, even negative, because a file can state such
 * margins. {@link MarginLimits} judges them. Each margin is finite.
 *
 * @param left  the inner margin when the margins are mirrored
 * @param right the outer margin when the margins are mirrored
 */
public record PageMargins(Ss top, Ss bottom, Ss left, Ss right) {

    private static final double PRINTABLE_MARGIN_INCHES = 0.25;

    private static final double LEAST_BOTTOM_MILLIMETERS = 16;

    private static final double DEFAULT_TOP_INCHES = 0.5;

    private static final double DEFAULT_BOTTOM_INCHES = 0.75;

    private static final double DEFAULT_SIDE_INCHES = 0.5;

    /**
     * The least distance of any ink, that in the margins included, from each edge of the paper. A
     * printer cannot reach the edge of the paper, and cuts what stands there with no warning.
     */
    public static final Ss PRINTABLE_MARGIN = DocumentScale.inchesToSs(PRINTABLE_MARGIN_INCHES);

    /**
     * The room at the bottom of a page for the footer with a page number in its built-in font, and for a
     * quarter of an inch between the footer and the content. With a page number in the greatest size of
     * its role, the footer stays below the content, but it can use up that space.
     *
     * <p>It is the same for every song, although a song states the font of its page numbers, because a
     * change of a font must not make a margin illegal.
     */
    public static final Ss LEAST_BOTTOM_MARGIN =
        DocumentScale.inchesToSs(LEAST_BOTTOM_MILLIMETERS / LengthUnit.MILLIMETERS_PER_INCH);

    /** The margins of a new song. */
    public static final PageMargins DEFAULT = new PageMargins(
        DocumentScale.inchesToSs(DEFAULT_TOP_INCHES),
        DocumentScale.inchesToSs(DEFAULT_BOTTOM_INCHES),
        DocumentScale.inchesToSs(DEFAULT_SIDE_INCHES),
        DocumentScale.inchesToSs(DEFAULT_SIDE_INCHES));

    public PageMargins {
        requireFinite(top);
        requireFinite(bottom);
        requireFinite(left);
        requireFinite(right);
    }

    private static void requireFinite(Ss margin) {
        if (!Double.isFinite(margin.value())) {
            throw new IllegalArgumentException("A margin is finite, not " + margin.value() + " staff spaces");
        }
    }

    /**
     * The margins that center a line on the paper, with the default top and bottom margin.
     *
     * @return left and right are below the least value, or negative, when the line is too wide for the
     *     paper. {@link #widthLeftOn} gives {@code lineWidth} within the rounding of a sum, so the two
     *     can be unequal.
     */
    public static PageMargins centering(PaperSize paper, LineWidth lineWidth) {
        var side = new Ss((paper.width().value() - lineWidth.width().value()) / 2);
        return new PageMargins(DEFAULT.top, DEFAULT.bottom, side, side);
    }

    public static PageMargins of(Function<MarginPosition, Ss> marginAt) {
        return new PageMargins(
            marginAt.apply(MarginPosition.TOP),
            marginAt.apply(MarginPosition.BOTTOM),
            marginAt.apply(MarginPosition.LEFT),
            marginAt.apply(MarginPosition.RIGHT));
    }

    public Ss at(MarginPosition position) {
        return switch (position) {
            case TOP -> top;
            case BOTTOM -> bottom;
            case LEFT -> left;
            case RIGHT -> right;
        };
    }

    public PageMargins with(MarginPosition replaced, Ss margin) {
        return of(position -> position == replaced ? margin : at(position));
    }

    public PageMargins withSidesExchanged() {
        return new PageMargins(top, bottom, right, left);
    }

    /**
     * @return zero or negative when the margins leave nothing
     */
    public Ss widthLeftOn(PaperSize paper) {
        return new Ss(paper.width().value() - (left.value() + right.value()));
    }

    /**
     * @return zero or negative when the margins leave nothing
     */
    public Ss heightLeftOn(PaperSize paper) {
        return new Ss(paper.height().value() - (top.value() + bottom.value()));
    }
}
