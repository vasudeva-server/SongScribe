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

import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.engraving.EngravingConstants;
import songscribe.hit.HitTarget;
import songscribe.layout.Beaming;
import songscribe.layout.LayoutResult;
import songscribe.layout.SlideGeometry;
import songscribe.layout.SlideLayout;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

import static songscribe.util.GraphicsState.Property.COLOR;

/**
 * Draws the two {@link Slide} kinds attached to a note. Geometry is computed at layout time by
 * {@link SlideGeometry}; only the preview renders, which draw a slide for a note that does not own
 * one yet, compute it through {@link SlideGeometry} directly.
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
        var line = invariants.requireCurrentLine();

        for (var i = 0; i < line.effectiveElementCount(); i++) {
            if (line.getElement(i) instanceof NoteElement note && note.getSlide() != null) {
                renderSlide(g2, line, note, i, invariants, frame);
            }
        }
    }

    public void renderSlide(
        Graphics2D g2,
        Line line,
        NoteElement note,
        int noteIndex,
        LineInvariants invariants,
        ElementFrame frame
    ) {
        var slide = note.getSlide();

        if (slide == null) {
            return;
        }

        var layoutResult = invariants.getLayoutResult();
        var middleLineYSs = invariants.getMiddleLineYSs();
        var color = determineSlideColor(note, noteIndex, invariants);

        switch (slide) {
            // A fall is a standalone trailing glyph with no target note, so it never looks at
            // the following element — which would crash on a non-renderable type such as a
            // barline at the line end.
            case FALL -> {
                if (layoutResult.getSlideLayout(note) instanceof SlideLayout.Fall fall) {
                    // The grace-note insert preview displaces the host note without relaying the
                    // line out, so the fall travels with it.
                    var shiftedFall = fall.translateXSs(previewShiftSs(noteIndex, frame));
                    drawFallGlyph(g2, shiftedFall, middleLineYSs, color);
                }
            }

            case GLISSANDO -> {
                // The layout already withholds geometry for a glissando between two notes at
                // one pitch, but the grace-note insert preview below recomputes endpoints
                // rather than reading the layout, so the check is needed here to cover that
                // branch too.
                if (!line.isSamePitchAsFollower(noteIndex)) {
                    var glissando = glissandoLayout(note, noteIndex, line, layoutResult, frame);

                    if (glissando != null) {
                        drawGlissando(g2, glissando, middleLineYSs, color);
                    }
                }
            }
        }
    }

    /**
     * A connecting glissando belongs to both its notes, so selecting either colors it. A fall has
     * no target note and never picks up the following element's selection.
     */
    Color determineSlideColor(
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
     * @param g2 Graphics context (staff-space coordinate system)
     */
    public void renderPreviewGlissando(
        Graphics2D g2,
        int sourceIndex,
        LineInvariants invariants
    ) {
        var line = invariants.requireCurrentLine();

        if (!line.hasIndex(sourceIndex)) {
            return;
        }

        if (!(line.getElement(sourceIndex) instanceof NoteElement source)) {
            return;
        }

        var layoutResult = invariants.getLayoutResult();
        var sourceAnchors = noteAnchors(source, sourceIndex, line, layoutResult, NO_SHIFT_SS);
        var targetAnchors = targetAnchors(sourceIndex, line, layoutResult, NO_SHIFT_SS);

        drawGlissandoIfDrawable(g2, sourceAnchors, targetAnchors, invariants.getMiddleLineYSs());
    }

    /**
     * The host note exists only as the ghost the user is positioning, so its geometry cannot be
     * looked up the way {@link #renderPreviewGlissando}'s target is. Everything else is the
     * committed glissando's geometry.
     *
     * @param g2                Graphics context (staff-space coordinate system)
     */
    public void renderPreviewGlissandoToPreviewElement(
        Graphics2D g2,
        int sourceIndex,
        Line line,
        NoteElement previewElement,
        double previewElementXSs,
        LineInvariants invariants
    ) {
        if (!line.hasIndex(sourceIndex)
            || !(line.getElement(sourceIndex) instanceof NoteElement source)) {
            return;
        }

        var sourceAnchors = noteAnchors(source, sourceIndex, line, invariants.getLayoutResult(), NO_SHIFT_SS);

        // A preview element is not on the line, so no beam can span it.
        var targetAnchors = SlideGeometry.noteAnchorsAt(previewElement, previewElementXSs, Beaming.UNBEAMED);

        drawGlissandoIfDrawable(g2, sourceAnchors, targetAnchors, invariants.getMiddleLineYSs());
    }

    /**
     * Null when the glissando is too short to draw or has no following note.
     * <p>
     * During the grace-note insert preview the endpoints are recomputed, because the preview
     * displaces elements without relaying the line out, and its insertion index can fall between a
     * glissando's two notes.
     */
    private static SlideLayout.@Nullable Glissando glissandoLayout(
        NoteElement note, int noteIndex, Line line, LayoutResult layoutResult, ElementFrame frame
    ) {
        if (frame.previewShift() == null) {
            return layoutResult.getSlideLayout(note) instanceof SlideLayout.Glissando glissando
                ? glissando
                : null;
        }

        return SlideGeometry.computeGlissando(
            noteAnchors(note, noteIndex, line, layoutResult, previewShiftSs(noteIndex, frame)),
            targetAnchors(noteIndex, line, layoutResult, previewShiftSs(noteIndex + 1, frame))
        );
    }

    private static double previewShiftSs(int index, ElementFrame frame) {
        var previewShift = frame.previewShift();
        return previewShift != null && previewShift.displaces(index)
            ? previewShift.shiftSs()
            : NO_SHIFT_SS;
    }

    private static SlideGeometry.NoteAnchors noteAnchors(
        NoteElement element, int elementIndex, Line line, LayoutResult layoutResult, double shiftSs
    ) {
        return SlideGeometry.noteAnchorsAt(
            element,
            layoutResult.getElementXSs(element) + shiftSs,
            Beaming.of(line, elementIndex)
        );
    }

    /**
     * Null when there is nothing to connect to. A non-note follower counts as no follower, as in
     * the layout pass.
     */
    private static SlideGeometry.@Nullable NoteAnchors targetAnchors(
        int sourceIndex, Line line, LayoutResult layoutResult, double shiftSs
    ) {
        var targetIndex = sourceIndex + 1;

        if (targetIndex >= line.elementCount()) {
            return null;
        }

        if (!(line.getElement(targetIndex) instanceof NoteElement target)) {
            return null;
        }

        return noteAnchors(target, targetIndex, line, layoutResult, shiftSs);
    }

    private void drawGlissandoIfDrawable(
        Graphics2D g2,
        SlideGeometry.NoteAnchors source,
        SlideGeometry.@Nullable NoteAnchors target,
        double middleLineYSs
    ) {
        var glissando = SlideGeometry.computeGlissando(source, target);

        if (glissando != null) {
            drawGlissando(g2, glissando, middleLineYSs, g2.getColor());
        }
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
