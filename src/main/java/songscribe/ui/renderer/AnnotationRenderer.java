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

import songscribe.dom.AnnotationAttachment;
import songscribe.dom.DocumentScale;
import songscribe.layout.AnnotationContent;
import songscribe.smufl.SMuFLGlyph;
import songscribe.ui.component.ScoreView;
import songscribe.util.GraphicsState;

import static songscribe.util.GraphicsState.Property.COLOR;
import static songscribe.util.GraphicsState.Property.FONT;

/**
 * Renders text annotations attached to notes. An annotation that a lint finding names keeps its
 * own color and gets a squiggle in {@link ScoreView#getLintColor()}, its ink top
 * {@value #SQUIGGLE_GAP_DOC_PX} document pixels below the bottom of the text's ink.
 */
public final class AnnotationRenderer {

    private static final double SQUIGGLE_SCALE = 0.5;

    private static final ScaledGlyph SQUIGGLE =
        new ScaledGlyph(SMuFLGlyph.WIGGLE_VIBRATO_MEDIUM_FASTER, SQUIGGLE_SCALE);

    private static final double SQUIGGLE_GAP_DOC_PX = 2.0;

    private static final double SQUIGGLE_GAP_SS = SQUIGGLE_GAP_DOC_PX / DocumentScale.PIXELS_PER_STAFF_SPACE;

    private static final AnnotationRenderer INSTANCE = new AnnotationRenderer();

    private AnnotationRenderer() {
    }

    public static AnnotationRenderer getInstance() {
        return INSTANCE;
    }

    public void render(
        LineInvariants invariants,
        ElementFrame frame,
        PlacedAttachment<AnnotationAttachment> placed,
        Graphics2D g2
    ) {
        var element = placed.element();
        var typeset = frame.decorationLayoutsFor(element, invariants)
            .requireTypeset(placed.attachment());
        var xSs = typeset.xSs();
        var topYSs = RenderingUtils.layoutYToComponentYSs(typeset.ySs(), invariants);

        // The annotation is selectable on its own, so its color is keyed on the attachment
        // rather than on the note it hangs off.
        var color = RenderingUtils.decorationColor(placed.hitTarget(), element, invariants, frame);

        DecorationContentRenderer.draw(g2, typeset.content(), xSs, topYSs, color);

        if (invariants.lintOn(element).annotationFlagged()) {
            try (var _ = GraphicsState.save(g2, COLOR)) {
                g2.setColor(ScoreView.getLintColor());
                GlyphRun.centeredOn(
                    SQUIGGLE,
                    new GlyphRun.Span(xSs, xSs + typeset.widthSs()),
                    topYSs + typeset.heightSs() + SQUIGGLE_GAP_SS - SQUIGGLE.inkTopYSs()
                ).draw(g2);
            }
        }
    }

    static void drawContent(
        Graphics2D g2,
        AnnotationContent content,
        double xSs,
        double ySs,
        Color color) {

        try (var _ = GraphicsState.save(g2, COLOR, FONT)) {
            g2.setColor(color);
            DecorationContentRenderer.drawText(g2, content.text(), xSs, ySs);
        }
    }
}
