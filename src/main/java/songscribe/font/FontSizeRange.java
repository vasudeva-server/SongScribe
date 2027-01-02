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
package songscribe.font;

import java.util.ArrayList;
import java.util.List;

import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;

/**
 * The sizes that a font of a document can have in one role, both ends included.
 *
 * @param least not greater than {@code greatest}; the constructor throws
 *     {@link IllegalArgumentException} for a range that is the wrong way around
 */
public record FontSizeRange(FontSize least, FontSize greatest) {

    public static final FontSizeRange ANY = new FontSizeRange(new FontSize(FontSize.MIN), new FontSize(FontSize.MAX));

    /** The last size, in points, up to which every whole size is offered. */
    public static final int LAST_SMALL_SIZE = 14;

    /** The last size, in points, up to which the offered sizes are {@value #MEDIUM_STEP} apart. */
    public static final int LAST_MEDIUM_SIZE = 28;

    /** The last size, in points, up to which the offered sizes are {@value #LARGE_STEP} apart. */
    public static final int LAST_LARGE_SIZE = 56;

    public static final int MEDIUM_STEP = 2;

    public static final int LARGE_STEP = 4;

    public static final int HUGE_STEP = 8;

    public FontSizeRange {
        if (least.points() > greatest.points()) {
            throw new IllegalArgumentException(
                "The least font size, " + least.points() + ", is greater than the greatest, " + greatest.points());
        }
    }

    /**
     * @return {@code size}
     * @throws IllegalArgumentException if {@code size} is outside this range
     */
    public FontSize require(FontSize size) {
        var points = size.points();

        if (points < least.points() || points > greatest.points()) {
            throw new IllegalArgumentException(
                "The font size is from " + least.points() + " to " + greatest.points() + " points, not " + points);
        }

        return size;
    }

    /**
     * The whole size nearest to a stated size. A half rounds up.
     *
     * @param points a size on paper, of any value
     * @invariant the result is in this range
     * @throws IllegalArgumentException if the nearest whole size is outside this range, or if
     *     {@code points} is not a number
     */
    public FontSize nearestToPoints(double points) {
        if (Double.isNaN(points)) {
            throw new IllegalArgumentException("The font size is not a number");
        }

        // A cast would wrap a size beyond the range of an int back into the range of FontSize.
        return require(new FontSize(Math.clamp(Math.round(points), Integer.MIN_VALUE, Integer.MAX_VALUE)));
    }

    /**
     * The whole size in points nearest to a size in document pixels. A half of a point rounds up.
     * The size in pixels is not rounded first.
     *
     * @param docPx a size of any value
     * @invariant the result is in this range
     * @throws IllegalArgumentException if the nearest whole size is outside this range, or if the
     *     value of {@code docPx} is not a number
     */
    public FontSize nearestTo(DocPx docPx) {
        return nearestToPoints(DocumentScale.docPxToPoints(docPx));
    }

    /**
     * The sizes that a list of this range offers. Between the ends of the range, they are:
     *
     * <ul>
     *   <li>each whole size up to {@value #LAST_SMALL_SIZE};
     *   <li>above that, each multiple of {@value #MEDIUM_STEP} up to {@value #LAST_MEDIUM_SIZE};
     *   <li>above that, each multiple of {@value #LARGE_STEP} up to {@value #LAST_LARGE_SIZE};
     *   <li>above that, each multiple of {@value #HUGE_STEP}.
     * </ul>
     *
     * @invariant the sizes are ascending, and no size is there twice
     * @invariant the first size is {@link #least()} and the last is {@link #greatest()}, also when
     *     such an end is none of the sizes above
     */
    public List<FontSize> offeredSizes() {
        var sizes = new ArrayList<FontSize>();

        for (var points = least.points(); points < greatest.points(); points = nextOfferedAfter(points)) {
            sizes.add(new FontSize(points));
        }

        sizes.add(greatest);

        return List.copyOf(sizes);
    }

    private static int nextOfferedAfter(int points) {
        var step = stepAfter(points);

        return (points / step + 1) * step;
    }

    private static int stepAfter(int points) {
        if (points < LAST_SMALL_SIZE) {
            return 1;
        }

        if (points < LAST_MEDIUM_SIZE) {
            return MEDIUM_STEP;
        }

        return points < LAST_LARGE_SIZE ? LARGE_STEP : HUGE_STEP;
    }
}
