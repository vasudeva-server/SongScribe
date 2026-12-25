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
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.message.MessageCenter;
import songscribe.message.notification.ZoomDidChangeNotification;
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.component.ScoreView;

/**
 * Stateless orchestrator for changing a score's zoom level.
 * <p>
 * All mutators are EDT-only by contract; no locking.
 */
public final class ZoomController {

    /** Discrete zoom stops, in ascending order. */
    public static final List<ZoomPercent> ZOOM_LEVEL_PERCENTS = List.of(
        ZoomPercent.MIN,
        new ZoomPercent(100),
        new ZoomPercent(150),
        new ZoomPercent(200),
        new ZoomPercent(250),
        new ZoomPercent(300),
        new ZoomPercent(350),
        new ZoomPercent(400),
        ZoomPercent.MAX
    );

    public static final ZoomPercent DEFAULT_ZOOM_PERCENT = new ZoomPercent(100);

    private static final double WHEEL_ZOOM_FACTOR_PER_NOTCH = 0.05;

    private ZoomController() {}

    public static ZoomPercent getZoomPercent(ScoreView scoreView) {
        return scoreView.getViewScale().getZoomPercent();
    }

    public static void zoomIn(ScoreView scoreView) {
        applyZoom(scoreView, nextLevelAbove(getZoomPercent(scoreView)), null);
    }

    public static void zoomOut(ScoreView scoreView) {
        applyZoom(scoreView, nextLevelBelow(getZoomPercent(scoreView)), null);
    }

    public static void resetZoom(ScoreView scoreView) {
        applyZoom(scoreView, DEFAULT_ZOOM_PERCENT, null);
    }

    public static void setZoomPercent(ScoreView scoreView, ZoomPercent percent) {
        applyZoom(scoreView, percent, null);
    }

    /**
     * {@code viewAnchorPoint} is in {@code scoreView}'s local coordinate space.
     */
    public static void zoomByWheel(ScoreView scoreView, double preciseWheelRotation, Point viewAnchorPoint) {
        var currentPercent = getZoomPercent(scoreView).value();
        var scaleFactor = 1 - preciseWheelRotation * WHEEL_ZOOM_FACTOR_PER_NOTCH;
        var newPercent = (int) Math.round(currentPercent * scaleFactor);

        // A slow trackpad pinch delivers small rotations whose multiplicative change
        // rounds back to the current percent; nudge by one step in the gesture
        // direction so the gesture is never dead — and symmetric between in and out,
        // which half-up rounding alone is not.
        if (newPercent == currentPercent) {
            newPercent -= (int) Math.signum(preciseWheelRotation);
        }

        applyZoom(scoreView, ZoomPercent.nearest(newPercent), viewAnchorPoint);
    }

    /**
     * {@code viewAnchorPoint} is in {@code scoreView}'s local coordinate space; null anchors at
     * the viewport's horizontal center and top edge.
     */
    public static void zoomByMagnification(
        ScoreView scoreView,
        double magnification,
        @Nullable Point viewAnchorPoint
    ) {
        var newPercent = (int) Math.round(getZoomPercent(scoreView).value() * (1 + magnification));
        applyZoom(scoreView, ZoomPercent.nearest(newPercent), viewAnchorPoint);
    }

    static ZoomPercent nextLevelAbove(ZoomPercent percent) {
        for (var levelPercent : ZOOM_LEVEL_PERCENTS) {
            if (levelPercent.value() > percent.value()) {
                return levelPercent;
            }
        }

        return percent;
    }

    static ZoomPercent nextLevelBelow(ZoomPercent percent) {
        for (var levelPercent : ZOOM_LEVEL_PERCENTS.reversed()) {
            if (levelPercent.value() < percent.value()) {
                return levelPercent;
            }
        }

        return percent;
    }

    private static void applyZoom(ScoreView scoreView, ZoomPercent newZoomPercent, @Nullable Point viewAnchorPoint) {
        if (newZoomPercent.equals(getZoomPercent(scoreView))) {
            return;
        }

        MessageCenter.post(new ZoomDidChangeNotification(newZoomPercent, viewAnchorPoint));
    }
}
