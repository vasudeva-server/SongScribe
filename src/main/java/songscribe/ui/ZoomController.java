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

import java.awt.Point;

import org.jspecify.annotations.Nullable;

import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.component.ScoreView;

/**
 * Stateless orchestrator for changing a score's zoom level.
 * <p>
 * All mutators are EDT-only.
 */
public final class ZoomController {

    public static final ZoomPercent DEFAULT_ZOOM_PERCENT = ZoomPercent.NATURAL;

    private static final double WHEEL_ZOOM_FACTOR_PER_NOTCH = 0.05;

    private ZoomController() {}

    public static void zoomIn(ScoreView scoreView) {
        zoomToStop(scoreView, ZoomStop.above(scoreView.zoomPercent().get()));
    }

    public static void zoomOut(ScoreView scoreView) {
        zoomToStop(scoreView, ZoomStop.below(scoreView.zoomPercent().get()));
    }

    public static void resetZoom(ScoreView scoreView) {
        scoreView.zoomTo(DEFAULT_ZOOM_PERCENT, null);
    }

    public static void setZoomPercent(ScoreView scoreView, ZoomPercent percent) {
        scoreView.zoomTo(percent, null);
    }

    /**
     * A negative {@code preciseWheelRotation} zooms in, and a positive one zooms out. Each
     * rotation other than zero changes the zoom, except at the limit in its direction. The point
     * of the score at {@code viewAnchorPoint}, which is in {@code scoreView}'s coordinates,
     * stays in place, as far as the edges of the page permit.
     */
    public static void zoomByWheel(ScoreView scoreView, double preciseWheelRotation, Point viewAnchorPoint) {
        var scaleFactor = 1 - preciseWheelRotation * WHEEL_ZOOM_FACTOR_PER_NOTCH;
        scoreView.zoomTo(scoreView.zoomPercent().get().scaledByAtLeastOnePercent(scaleFactor), viewAnchorPoint);
    }

    /**
     * A positive {@code magnification} zooms in, and a negative one zooms out. A magnification
     * that rounds to the present whole percent changes nothing. The point of the score at
     * {@code viewAnchorPoint}, which is in {@code scoreView}'s coordinates, stays in place, as
     * far as the edges of the page permit; null means that there is no pointer.
     */
    public static void zoomByMagnification(
        ScoreView scoreView,
        double magnification,
        @Nullable Point viewAnchorPoint
    ) {
        scoreView.zoomTo(scoreView.zoomPercent().get().scaledBy(1 + magnification), viewAnchorPoint);
    }

    private static void zoomToStop(ScoreView scoreView, @Nullable ZoomStop stop) {
        if (stop != null) {
            scoreView.zoomTo(stop.getPercent(), null);
        }
    }
}
