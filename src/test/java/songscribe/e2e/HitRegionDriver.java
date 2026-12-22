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

package songscribe.e2e;

import java.awt.Point;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.dom.Script;
import songscribe.hit.HitTarget;

import static java.util.Objects.requireNonNull;

/**
 * Drives the marks of a line through their hit regions: finds the region of an attachment, an
 * articulation, a slide, a tie, a lyric or a song mark, and selects the mark with a click. A song mark, such as the
 * song's tempo, has its region on {@link ScoreDriver#FIRST_LINE}.
 */
final class HitRegionDriver {

    /** The grid spacing of the search for a region to click: one narrower than this can be missed. */
    private static final double PROBE_STEP_SS = 0.25;

    private final AppDriver app;
    private final ScoreDriver score;

    HitRegionDriver(ScoreDriver score) {
        app = score.app();
        this.score = score;
    }

    HitTarget.Attachment attachmentTarget(ElementLocation location, AttachmentKind<?> kind) {
        return AppDriver.readOnEventThread(() -> new HitTarget.Attachment(score.song().elementAt(location), kind));
    }

    HitTarget.Articulation articulationTarget(ElementLocation noteLocation, ArticulationType type) {
        return AppDriver.readOnEventThread(() -> new HitTarget.Articulation((NoteElement) score.song().elementAt(noteLocation), type));
    }

    HitTarget.Slide slideTarget(ElementLocation noteLocation) {
        return AppDriver.readOnEventThread(() ->
            (HitTarget.Slide) HitTarget.ofSlide((NoteElement) score.song().elementAt(noteLocation)));
    }

    HitTarget.Lyric lyricTarget(ElementLocation noteLocation, Script script) {
        return AppDriver.readOnEventThread(() -> new HitTarget.Lyric(score.song().elementAt(noteLocation), script));
    }

    /** @param anchorLocation a tied note */
    HitTarget.Tie tieTarget(ElementLocation anchorLocation) {
        return AppDriver.readOnEventThread(() -> {
            var anchor = (NoteElement) score.song().elementAt(anchorLocation);

            return new HitTarget.Tie(requireNonNull(anchor.tie(), "the note is not tied"));
        });
    }

    <T extends HitTarget.Selectable> T selectDecoration(int lineIndex, T target) {
        score.enterSelectMode();
        app.clickAt(screenPointOf(lineIndex, target));

        return target;
    }

    /** A point the target answers to a click, found by asking the registry as a click does. */
    Point screenPointOf(int lineIndex, HitTarget target) {
        return AppDriver.readOnEventThread(() -> {
            var hits = hitPointsSsOnEventThread(lineIndex, target);
            var centerXSs = hits.stream().mapToDouble(hit -> hit.x).average().orElseThrow();
            var centerYSs = hits.stream().mapToDouble(hit -> hit.y).average().orElseThrow();
            var clickPoint = hits.stream()
                .min(Comparator.comparingDouble(hit -> hit.distanceSq(centerXSs, centerYSs)))
                .orElseThrow();

            return score.layoutCenterOnScreen(
                score.lineComponentOf(lineIndex), new Rectangle2D.Double(clickPoint.x, clickPoint.y, 0, 0));
        });
    }

    /** The selected target, or {@code null} when nothing is selected or the selection is a run of notes. */
    HitTarget.@Nullable Selectable selectedTarget() {
        return GuiActionRunner.execute(() -> score.scoreView().getSelectionCoordinator().getSelectedTarget());
    }

    /**
     * The points of a grid over the line component at which the registry answers {@code target}.
     * A part of the target's region that a region of higher priority covers is not a hit, which is
     * also true of a click.
     *
     * <p>It reads a live line component, so call it on the event thread.
     */
    private List<Point2D.Double> hitPointsSsOnEventThread(int lineIndex, HitTarget target) {
        var lineComponent = score.lineComponentOf(lineIndex);
        var registry = lineComponent.requireLayoutResult().getHitRegistry();
        var pixelsPerSs = lineComponent.getViewPixelsPerStaffSpace();
        var widthSs = lineComponent.getWidth() / pixelsPerSs;
        var topSs = -lineComponent.getMiddleLineYSs();
        var bottomSs = lineComponent.getHeight() / pixelsPerSs + topSs;
        var hits = new ArrayList<Point2D.Double>();

        for (var ySs = topSs; ySs <= bottomSs; ySs += PROBE_STEP_SS) {
            for (var xSs = 0.0; xSs <= widthSs; xSs += PROBE_STEP_SS) {
                var pointSs = new Point2D.Double(xSs, ySs);

                if (target.equals(registry.hitTest(pointSs))) {
                    hits.add(pointSs);
                }
            }
        }

        if (hits.isEmpty()) {
            throw new AssertionError("a click on the line reaches no region for " + target);
        }

        return hits;
    }
}
