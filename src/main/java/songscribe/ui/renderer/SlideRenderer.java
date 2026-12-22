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

package songscribe.ui.renderer;

import java.awt.Color;
import java.awt.Graphics2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.engraving.EngravingConstants;
import songscribe.hit.HitTarget;
import songscribe.layout.Beaming;
import songscribe.layout.SlideLayout;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

import static songscribe.util.GraphicsState.Property.COLOR;

/**
 * Draws the {@link Slide} of a note where its {@link SlideLayout} stands, and the glissando that a
 * preview shows before the song holds it.
 */
public final class SlideRenderer {

    private static final double NO_SHIFT_SS = 0.0;

    /** The glissando stroke width as a multiple of the LilyPond base thickness. */
    private static final double GLISSANDO_MULTIPLIER = 1.75;

    private static final double GLISSANDO_SS = EngravingConstants.LILYPOND_BASE_THICKNESS_SS * GLISSANDO_MULTIPLIER;

    private static final SlideRenderer INSTANCE = new SlideRenderer();

    private SlideRenderer() {
    }

    public static SlideRenderer getInstance() {
        return INSTANCE;
    }

    public void renderSlidesFromLine(
        Graphics2D g2,
        LineInvariants invariants,
        ElementFrame frame
    ) {
        var elementCount = invariants.requireCurrentLine().effectiveElementCount();

        for (var i = 0; i < elementCount; i++) {
            renderSlide(g2, i, invariants, frame);
        }
    }

    private void renderSlide(
        Graphics2D g2,
        int elementIndex,
        LineInvariants invariants,
        ElementFrame frame
    ) {
        if (!(invariants.requireCurrentLine().getElement(elementIndex) instanceof NoteElement note)) {
            return;
        }

        var slide = note.getSlide();

        if (slide == null) {
            return;
        }

        var middleLineYSs = invariants.getMiddleLineYSs();
        var color = determineSlideColor(note, elementIndex, invariants);

        switch (slide) {
            case FALL -> {
                if (invariants.getLayoutResult().getSlideLayout(note) instanceof SlideLayout.Fall fall) {
                    // The grace-note insert preview displaces the host note without relaying the
                    // line out, so the fall travels with it.
                    var shiftedFall = fall.translateXSs(previewShiftSs(elementIndex, frame));
                    drawFallGlyph(g2, shiftedFall, middleLineYSs, color);
                }
            }

            case GLISSANDO -> {
                var glissando = glissandoLayout(note, elementIndex, invariants, frame);

                if (glissando != null) {
                    drawGlissando(g2, glissando, middleLineYSs, color);
                }
            }
        }
    }

    /**
     * A connecting glissando belongs to both its notes, so selecting either colors it. A fall has
     * no target note and never picks up the following element's selection.
     */
    private Color determineSlideColor(
        NoteElement note,
        int noteIndex,
        LineInvariants invariants
    ) {
        var color = invariants.getElementColor(noteIndex);

        if (!LineInvariants.isDefaultColor(color)) {
            return color;
        }

        var slideColor = invariants.colorFor(HitTarget.ofSlide(note));

        if (!LineInvariants.isDefaultColor(slideColor)) {
            return slideColor;
        }

        if (note.hasGlissando() && invariants.isElementSelected(noteIndex + 1)) {
            return invariants.getSelectionColor();
        }

        return Color.BLACK;
    }

    /**
     * Draws a glissando that the song does not hold, from a note of the line to the pitched note
     * after it, at the same pitch included.
     *
     * @param g2          Graphics context (staff-space coordinate system)
     * @param sourceIndex the index of a note
     */
    public void renderPreviewGlissando(
        Graphics2D g2,
        int sourceIndex,
        LineInvariants invariants
    ) {
        var target = invariants.requireCurrentLine().pitchedNoteAfter(sourceIndex);

        if (target != null) {
            renderPreviewGlissandoToPreviewElement(
                g2, sourceIndex, noteAnchors(target, sourceIndex + 1, invariants, NO_SHIFT_SS), invariants);
        }
    }

    /**
     * Draws a glissando that the song does not hold, from a note of the line to a target that need
     * not be on the line.
     *
     * @param g2          Graphics context (staff-space coordinate system)
     * @param sourceIndex the index of a note
     */
    public void renderPreviewGlissandoToPreviewElement(
        Graphics2D g2,
        int sourceIndex,
        SlideLayout.NoteAnchors target,
        LineInvariants invariants
    ) {
        var source = invariants.requireCurrentLine().noteAt(sourceIndex);
        var glissando = noteAnchors(source, sourceIndex, invariants, NO_SHIFT_SS).glissandoTo(target);

        if (glissando != null) {
            drawGlissando(g2, glissando, invariants.getMiddleLineYSs(), g2.getColor());
        }
    }

    /**
     * Null when the glissando is too short to draw or has no note to lead to.
     * <p>
     * During the grace-note insert preview the endpoints are recomputed, because the preview
     * displaces elements without relaying the line out, and its insertion index can fall between a
     * glissando's two notes.
     */
    private static SlideLayout.@Nullable Glissando glissandoLayout(
        NoteElement note, int noteIndex, LineInvariants invariants, ElementFrame frame
    ) {
        if (frame.previewShift() == null) {
            return invariants.getLayoutResult().getSlideLayout(note) instanceof SlideLayout.Glissando glissando
                ? glissando
                : null;
        }

        var target = invariants.requireCurrentLine().glissandoTargetAt(noteIndex);

        if (target == null) {
            return null;
        }

        var targetIndex = noteIndex + 1;

        return noteAnchors(note, noteIndex, invariants, previewShiftSs(noteIndex, frame))
            .glissandoTo(noteAnchors(target, targetIndex, invariants, previewShiftSs(targetIndex, frame)));
    }

    private static double previewShiftSs(int index, ElementFrame frame) {
        var previewShift = frame.previewShift();
        return previewShift != null && previewShift.displaces(index)
            ? previewShift.shiftSs()
            : NO_SHIFT_SS;
    }

    private static SlideLayout.NoteAnchors noteAnchors(
        NoteElement note, int noteIndex, LineInvariants invariants, double shiftSs
    ) {
        return SlideLayout.NoteAnchors.of(
            note,
            invariants.getLayoutResult().getElementXSs(note) + shiftSs,
            Beaming.of(invariants.requireCurrentLine(), noteIndex)
        );
    }

    /**
     * @param g2           Graphics context (staff-space coordinate system)
     * @param middleLineYSs the line's middle-staff-line Y in component space
     */
    private void drawGlissando(
        Graphics2D g2,
        SlideLayout.Glissando glissando,
        double middleLineYSs,
        Color color
    ) {
        try (var _ = GraphicsState.save(g2, COLOR)) {
            g2.setColor(color);
            GraphicUtils.drawRoundedLine(g2,
                glissando.startXSs(),
                RenderingUtils.layoutYToComponentYSs(glissando.startYSs(), middleLineYSs),
                glissando.endXSs(),
                RenderingUtils.layoutYToComponentYSs(glissando.endYSs(), middleLineYSs),
                GLISSANDO_SS);
        }
    }

    /**
     * @param g2            Graphics context (staff-space coordinate system)
     * @param middleLineYSs the line's middle-staff-line Y in component space
     */
    private void drawFallGlyph(
        Graphics2D g2,
        SlideLayout.Fall fall,
        double middleLineYSs,
        Color color
    ) {
        var originYSs = RenderingUtils.layoutYToComponentYSs(fall.originYSs(), middleLineYSs);

        try (var _ = GraphicsState.save(g2, COLOR)) {
            g2.setColor(color);
            RenderingUtils.drawBravuraGlyph(g2, SlideLayout.Fall.GLYPH, fall.originXSs(), originYSs, true);
        }
    }

}
