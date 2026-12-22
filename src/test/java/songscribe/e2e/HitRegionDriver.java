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
import java.awt.geom.Rectangle2D;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.hit.HitTarget;

/**
 * Drives the marks of a line through their hit regions: finds the region of an attachment, an
 * articulation, a slide or a song mark, and selects the mark with a click. A song mark, such as the
 * song's tempo, has its region on {@link ScoreDriver#FIRST_LINE}.
 */
final class HitRegionDriver {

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

    <T extends HitTarget.Selectable> T selectDecoration(int lineIndex, T target) {
        score.enterSelectMode();
        app.clickAt(screenPointOf(lineIndex, target));

        return target;
    }

    Point screenPointOf(int lineIndex, HitTarget target) {
        return AppDriver.readOnEventThread(() -> score.layoutCenterOnScreen(
                score.lineComponentOf(lineIndex), regionBoundsSsOnEventThread(lineIndex, target)));
    }

    /**
     * The bounds are in the layout's line-local, midline-relative staff spaces.
     */
    Rectangle2D regionBoundsSs(int lineIndex, HitTarget target) {
        return AppDriver.readOnEventThread(() -> regionBoundsSsOnEventThread(lineIndex, target));
    }

    /** The selected target, or {@code null} when nothing is selected or the selection is a run of notes. */
    HitTarget.@Nullable Selectable selectedTarget() {
        return GuiActionRunner.execute(() -> score.scoreView().getSelectionCoordinator().getSelectedTarget());
    }

    /** It reads a live line component, so call it on the event thread. */
    private Rectangle2D regionBoundsSsOnEventThread(int lineIndex, HitTarget target) {
        var layoutResult = score.lineComponentOf(lineIndex).requireLayoutResult();

        return layoutResult.getHitRegistry().regions().stream()
            .filter(candidate -> candidate.target().equals(target))
            .findFirst()
            .orElseThrow(() -> new AssertionError("the layout holds no region for " + target))
            .shapeSs()
            .getBounds2D();
    }
}
