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
        @Nullable PreviewShift previewShift
    ) {
        var elementCount = invariants.line().effectiveElementCount();

        for (var i = 0; i < elementCount; i++) {
            renderSlide(g2, i, invariants, previewShift);
        }
    }

    private void renderSlide(
        Graphics2D g2,
        int elementIndex,
        LineInvariants invariants,
        @Nullable PreviewShift previewShift
    ) {
        if (!(invariants.line().getElement(elementIndex) instanceof NoteElement note)) {
            return;
        }

        var slideLayout = slideLayout(note, elementIndex, invariants, previewShift);

        if (slideLayout == null) {
            return;
        }

        var color = determineSlideColor(note, elementIndex, invariants);

        switch (slideLayout) {
            case SlideLayout.Fall fall -> drawFallGlyph(g2, fall, invariants, color);
            case SlideLayout.Glissando glissando -> drawGlissando(g2, glissando, invariants, color);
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
        var highlights = invariants.highlights();
        var color = highlights.getElementColor(noteIndex);

        if (color != null) {
            return color;
        }

        var slideColor = highlights.colorFor(HitTarget.ofSlide(note));

        if (slideColor != null) {
            return slideColor;
        }

        if (note.hasGlissando() && highlights.isElementSelected(noteIndex + 1)) {
            return LineHighlights.colorOf(ColorPriority.SELECTED);
        }

        return ScoreColors.ELEMENT_COLOR;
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
        var target = invariants.line().pitchedNoteAfter(sourceIndex);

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
        var source = invariants.line().noteAt(sourceIndex);
        var glissando = noteAnchors(source, sourceIndex, invariants).glissandoTo(target);

        if (glissando != null) {
            drawGlissando(g2, glissando, invariants, g2.getColor());
        }
    }

    /**
     * @return null when the note has no slide, or when its glissando is too short to draw or leads to
     *     no note
     */
    private static @Nullable SlideLayout slideLayout(
        NoteElement note, int noteIndex, LineInvariants invariants, @Nullable PreviewShift previewShift
    ) {
        var layoutResult = invariants.layoutResult();

        if (previewShift == null) {
            return layoutResult.getSlideLayout(note);
        }

        var line = invariants.line();

        // The preview can insert between the two notes of a glissando, so each end takes its own shift.
        return SlideLayout.of(
            line,
            noteIndex,
            index -> layoutResult.getElementXSs(line.getElement(index))
                + PreviewShift.shiftSsAt(previewShift, index));
    }

    private static SlideLayout.NoteAnchors noteAnchors(
        NoteElement note, int noteIndex, LineInvariants invariants
    ) {
        return SlideLayout.NoteAnchors.of(
            note,
            invariants.layoutResult().getElementXSs(note),
            Beaming.of(invariants.line(), noteIndex)
        );
    }

    /**
     * @param g2 Graphics context (staff-space coordinate system)
     */
    private void drawGlissando(
        Graphics2D g2,
        SlideLayout.Glissando glissando,
        LineInvariants invariants,
        Color color
    ) {
        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(color);
            var line = new Line2D.Double(
                glissando.startXSs(),
                invariants.layoutYToComponentYSs(glissando.startYSs()),
                glissando.endXSs(),
                invariants.layoutYToComponentYSs(glissando.endYSs()));
            GraphicUtils.drawRoundedLine(g2, line, GLISSANDO_STROKE_WIDTH_SS);
        }
    }

    /**
     * @param g2 Graphics context (staff-space coordinate system)
     */
    private void drawFallGlyph(
        Graphics2D g2,
        SlideLayout.Fall fall,
        LineInvariants invariants,
        Color color
    ) {
        var originYSs = invariants.layoutYToComponentYSs(fall.originYSs());

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(color);
            ScaledGlyph.atDesignSize(SlideLayout.Fall.GLYPH)
                .draw(g2, new Point2D.Double(fall.originXSs(), originYSs));
        }
    }

}
