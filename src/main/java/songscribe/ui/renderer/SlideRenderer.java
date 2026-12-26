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

import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.engraving.SlideMetrics;
import songscribe.hit.HitTarget;
import songscribe.layout.Beaming;
import songscribe.layout.SlideLayout;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

/**
 * Draws the {@link Slide} of a note, and the glissando that a preview shows before the song holds it.
 */
public final class SlideRenderer {

    private SlideRenderer() {
    }

    /**
     * Each slide takes its own color, not the one that is set on {@code g2}.
     */
    public static void render(LineInvariants invariants, Graphics2D g2) {
        var elementCount = invariants.line().effectiveElementCount();

        for (var i = 0; i < elementCount; i++) {
            renderSlide(invariants, i, g2);
        }
    }

    private static void renderSlide(LineInvariants invariants, int elementIndex, Graphics2D g2) {
        if (!(invariants.line().getElement(elementIndex) instanceof NoteElement note)) {
            return;
        }

        var slideLayout = invariants.layoutResult().getSlideLayout(note);

        if (slideLayout == null) {
            return;
        }

        var color = determineSlideColor(invariants, note, elementIndex);

        switch (slideLayout) {
            case SlideLayout.Fall fall -> drawFallGlyph(invariants, fall, color, g2);
            case SlideLayout.Glissando glissando -> drawGlissando(invariants, glissando, color, g2);
        }
    }

    /**
     * A connecting glissando belongs to both its notes, so selecting either colors it. A fall has
     * no target note and never picks up the following element's selection.
     */
    private static Color determineSlideColor(
        LineInvariants invariants,
        NoteElement note,
        int noteIndex
    ) {
        var highlights = invariants.highlights();
        var color = highlights.elementHighlight(noteIndex);

        if (color != null) {
            return color;
        }

        var slideColor = highlights.highlightFor(HitTarget.ofSlide(note));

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
     * @param sourceIndex the index of a note
     */
    public static void renderPreviewGlissando(
        LineInvariants invariants,
        int sourceIndex,
        Graphics2D g2
    ) {
        var target = invariants.line().pitchedNoteAfter(sourceIndex);

        if (target != null) {
            renderPreviewGlissandoTo(
                invariants, sourceIndex, noteAnchors(invariants, target, sourceIndex + 1), g2);
        }
    }

    /**
     * The glissando takes the current color of {@code g2}.
     *
     * @param sourceIndex the index of a note
     */
    public static void renderPreviewGlissandoTo(
        LineInvariants invariants,
        int sourceIndex,
        SlideLayout.NoteAnchors target,
        Graphics2D g2
    ) {
        var source = invariants.line().noteAt(sourceIndex);
        var glissando = noteAnchors(invariants, source, sourceIndex).glissandoTo(target);

        if (glissando != null) {
            drawGlissando(invariants, glissando, g2.getColor(), g2);
        }
    }

    private static SlideLayout.NoteAnchors noteAnchors(
        LineInvariants invariants, NoteElement note, int noteIndex
    ) {
        return SlideLayout.NoteAnchors.of(
            note,
            invariants.layoutResult().getElementXSs(note),
            Beaming.of(invariants.line(), noteIndex)
        );
    }

    private static void drawGlissando(
        LineInvariants invariants,
        SlideLayout.Glissando glissando,
        Color color,
        Graphics2D g2
    ) {
        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(color);
            var line = new Line2D.Double(
                glissando.startXSs(),
                invariants.layoutYToComponentYSs(glissando.startYSs()),
                glissando.endXSs(),
                invariants.layoutYToComponentYSs(glissando.endYSs()));
            GraphicUtils.drawRoundedLine(g2, line, SlideMetrics.GLISSANDO_STROKE_SS);
        }
    }

    private static void drawFallGlyph(
        LineInvariants invariants,
        SlideLayout.Fall fall,
        Color color,
        Graphics2D g2
    ) {
        var originYSs = invariants.layoutYToComponentYSs(fall.originYSs());

        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(color);
            ScaledGlyph.atDesignSize(SlideLayout.Fall.GLYPH)
                .draw(g2, new Point2D.Double(fall.originXSs(), originYSs));
        }
    }

}
