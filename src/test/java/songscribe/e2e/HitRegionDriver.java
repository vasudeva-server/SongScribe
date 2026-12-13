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
import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.NoteElement;
import songscribe.hit.HitTarget;

/**
 * Drives the marks of the first line through their hit regions: finds the region of an attachment,
 * an articulation, a slide or a song mark, and selects the mark with a click.
 */
final class HitRegionDriver {

    private final AppDriver app;
    private final ScoreDriver score;

    HitRegionDriver(ScoreDriver score) {
        app = score.app();
        this.score = score;
    }

    HitTarget.Attachment attachmentTarget(int elementIndex, AttachmentKind<?> kind) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> new HitTarget.Attachment(score.song().getLine(ScoreDriver.FIRST_LINE).getElement(elementIndex), kind)));
    }

    HitTarget.Articulation articulationTarget(int noteIndex, ArticulationType type) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> new HitTarget.Articulation(
                (NoteElement) score.song().getLine(ScoreDriver.FIRST_LINE).getElement(noteIndex), type)));
    }

    HitTarget.Slide slideTarget(int noteIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> new HitTarget.Slide((NoteElement) score.song().getLine(ScoreDriver.FIRST_LINE).getElement(noteIndex))));
    }

    /** Lays out the first line and selects {@code target} with a click on its region. */
    <T extends HitTarget.Selectable> T selectDecoration(T target) {
        score.performLayout(ScoreDriver.FIRST_LINE);
        score.enterSelectMode();
        app.clickAt(screenPointOf(target));

        return target;
    }

    /** The screen point at the center of {@code target}'s region on the first line. */
    Point screenPointOf(HitTarget target) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> score.layoutCenterOnScreen(
                score.lineComponentOf(ScoreDriver.FIRST_LINE), regionBoundsSsOnEventThread(target))));
    }

    /**
     * The bounds of {@code target}'s region on the first line, in the layout's line-local,
     * midline-relative staff spaces.
     */
    Rectangle2D regionBoundsSs(HitTarget target) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> regionBoundsSsOnEventThread(target)));
    }

    HitTarget.@Nullable Selectable selectedTarget() {
        return GuiActionRunner.execute(() -> score.scoreView().getSelectionCoordinator().getSelectedTarget());
    }

    /** Call it on the event thread. */
    private Rectangle2D regionBoundsSsOnEventThread(HitTarget target) {
        var layoutResult = Objects.requireNonNull(score.lineComponentOf(ScoreDriver.FIRST_LINE).getLayoutResult());

        return layoutResult.getHitRegistry().regions().stream()
            .filter(candidate -> candidate.target().equals(target))
            .findFirst()
            .orElseThrow(() -> new AssertionError("the layout holds no region for " + target))
            .shapeSs()
            .getBounds2D();
    }
}
