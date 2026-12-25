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
import java.awt.geom.Line2D;
import java.awt.geom.Point2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.engraving.EngravingConstants;
import songscribe.hit.HitTarget;
import songscribe.layout.Beaming;
import songscribe.layout.SlideLayout;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

/**
 * Draws the {@link Slide} of a note, and the glissando that a preview shows before the song holds it.
 */
public final class SlideRenderer {

    private static final double GLISSANDO_STROKE_MULTIPLIER = 1.75;

    private static final double GLISSANDO_STROKE_WIDTH_SS =
        EngravingConstants.LILYPOND_BASE_THICKNESS_SS * GLISSANDO_STROKE_MULTIPLIER;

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

        var slideLayout = slideLayout(note, elementIndex, invariants, frame);

        if (slideLayout == null) {
            return;
        }

        var middleLineYSs = invariants.getMiddleLineYSs();
        var color = determineSlideColor(note, elementIndex, invariants);

        switch (slideLayout) {
            case SlideLayout.Fall fall -> drawFallGlyph(g2, fall, middleLineYSs, color);
            case SlideLayout.Glissando glissando -> drawGlissando(g2, glissando, middleLineYSs, color);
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
            return ScoreColors.getSelectionColor();
        }

        return Color.BLACK;
    }

    /**
     * Unlike a glissando of the song, this one is drawn also between two notes that sound the same
     * pitch. It takes the current color of {@code g2}.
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
            renderPreviewGlissandoTo(
                g2, sourceIndex, noteAnchors(target, sourceIndex + 1, invariants), invariants);
        }
    }

    /**
     * The glissando takes the current color of {@code g2}.
     *
     * @param g2         Graphics context (staff-space coordinate system)
     * @param sourceIndex the index of a note
     */
    public void renderPreviewGlissandoTo(
        Graphics2D g2,
        int sourceIndex,
        SlideLayout.NoteAnchors target,
        LineInvariants invariants
    ) {
        var source = invariants.requireCurrentLine().noteAt(sourceIndex);
        var glissando = noteAnchors(source, sourceIndex, invariants).glissandoTo(target);

        if (glissando != null) {
            drawGlissando(g2, glissando, invariants.getMiddleLineYSs(), g2.getColor());
        }
    }

    /**
     * @return null when the note has no slide, or when its glissando is too short to draw or leads to
     *     no note
     */
    private static @Nullable SlideLayout slideLayout(
        NoteElement note, int noteIndex, LineInvariants invariants, ElementFrame frame
    ) {
        var layoutResult = invariants.getLayoutResult();
        var previewShift = frame.previewShift();

        if (previewShift == null) {
            return layoutResult.getSlideLayout(note);
        }

        var line = invariants.requireCurrentLine();

        // The preview can insert between the two notes of a glissando, so each end takes its own shift.
        return SlideLayout.of(
            line,
            noteIndex,
            index -> layoutResult.getElementXSs(line.getElement(index)) + previewShiftSs(index, previewShift));
    }

    /**
     * The grace-note insert preview displaces elements without relaying the line out, so what the
     * layout stores for a displaced element is stale by this shift.
     */
    private static double previewShiftSs(int index, ElementFrame.PreviewShift previewShift) {
        return previewShift.displaces(index) ? previewShift.shiftSs() : 0;
    }

    private static SlideLayout.NoteAnchors noteAnchors(
        NoteElement note, int noteIndex, LineInvariants invariants
    ) {
        return SlideLayout.NoteAnchors.of(
            note,
            invariants.getLayoutResult().getElementXSs(note),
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
        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(color);
            var line = new Line2D.Double(
                glissando.startXSs(),
                RenderingUtils.layoutYToComponentYSs(glissando.startYSs(), middleLineYSs),
                glissando.endXSs(),
                RenderingUtils.layoutYToComponentYSs(glissando.endYSs(), middleLineYSs));
            GraphicUtils.drawRoundedLine(g2, line, GLISSANDO_STROKE_WIDTH_SS);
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

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(color);
            RenderingUtils.drawBravuraGlyph(
                g2, SlideLayout.Fall.GLYPH, new Point2D.Double(fall.originXSs(), originYSs));
        }
    }

}
