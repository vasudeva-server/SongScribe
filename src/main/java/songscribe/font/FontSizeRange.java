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

/**
 * The sizes that a font of a document can have in one role, both ends included.
 *
 * @param least not greater than {@code greatest}
 */
public record FontSizeRange(FontSize least, FontSize greatest) {

    /** The last size, in points, up to which every whole size is offered. */
    public static final int LAST_SMALL_SIZE = 14;

    /** The last size, in points, up to which the offered sizes are {@value #MEDIUM_STEP} apart. */
    public static final int LAST_MEDIUM_SIZE = 28;

    public static final int MEDIUM_STEP = 2;

    public static final int LARGE_STEP = 4;

    /**
     * The sizes that a list of this range offers. Between the ends of the range, they are:
     *
     * <ul>
     *   <li>each whole size up to {@value #LAST_SMALL_SIZE};
     *   <li>above that, each multiple of {@value #MEDIUM_STEP} up to {@value #LAST_MEDIUM_SIZE};
     *   <li>above that, each multiple of {@value #LARGE_STEP}.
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

        return points < LAST_MEDIUM_SIZE ? MEDIUM_STEP : LARGE_STEP;
    }
}
