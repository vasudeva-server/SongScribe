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

package songscribe.ui;

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.ui.ViewScale.ZoomPercent;

/**
 * A zoom that the user can choose directly, or step to with Zoom In and Zoom Out. The constants are
 * in ascending order of percent.
 */
public enum ZoomStop {
    LOWEST(ZoomPercent.MIN),
    NATURAL(ZoomPercent.NATURAL),
    PERCENT_150(new ZoomPercent(150)),
    PERCENT_200(new ZoomPercent(200)),
    PERCENT_250(new ZoomPercent(250)),
    PERCENT_300(new ZoomPercent(300)),
    PERCENT_350(new ZoomPercent(350)),
    PERCENT_400(new ZoomPercent(400)),
    HIGHEST(ZoomPercent.MAX);

    private static final List<ZoomStop> ASCENDING = List.of(values());

    private final ZoomPercent percent;

    ZoomStop(ZoomPercent percent) {
        this.percent = percent;
    }

    public ZoomPercent getPercent() {
        return percent;
    }

    /**
     * The nearest stop strictly above {@code percent}, which need not be a stop, or null when there
     * is none.
     */
    public static @Nullable ZoomStop above(ZoomPercent percent) {
        for (var stop : ASCENDING) {
            if (stop.percent.compareTo(percent) > 0) {
                return stop;
            }
        }

        return null;
    }

    /**
     * The nearest stop strictly below {@code percent}, which need not be a stop, or null when there
     * is none.
     */
    public static @Nullable ZoomStop below(ZoomPercent percent) {
        for (var stop : ASCENDING.reversed()) {
            if (stop.percent.compareTo(percent) < 0) {
                return stop;
            }
        }

        return null;
    }
}
