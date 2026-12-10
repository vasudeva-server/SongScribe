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
import java.util.List;

import songscribe.layout.AnnotationContent;
import songscribe.layout.AttributionContent;
import songscribe.layout.DecorationContent;
import songscribe.layout.MetronomeContent;
import songscribe.layout.TextItem;
import songscribe.layout.TypesetItem;
import songscribe.util.GraphicsState;

import static songscribe.util.GraphicsState.Property.COLOR;
import static songscribe.util.GraphicsState.Property.FONT;

/**
 * The one place a {@link DecorationContent} is told apart from its siblings, so no renderer
 * casts. The switch has no {@code default} arm, so a new kind of content fails to compile here
 * rather than silently drawing nothing.
 */
final class DecorationContentRenderer {

    private DecorationContentRenderer() {
    }

    static void draw(
        Graphics2D g2,
        DecorationContent content,
        double xSs,
        double ySs,
        Color color) {

        switch (content) {
            case MetronomeContent metronome ->
                MetronomeRenderer.drawContent(g2, metronome, xSs, ySs, color);
            case AttributionContent attribution ->
                drawLines(g2, attribution.lines(), xSs, ySs, color);
            case AnnotationContent annotation ->
                drawLines(g2, annotation.lines(), xSs, ySs, color);
        }
    }

    /**
     * Draws every line in {@code color}, then restores the color and font of {@code g2}.
     *
     * @param xSs the content's left edge
     * @param ySs the content's top edge
     */
    static void drawLines(
        Graphics2D g2,
        List<TextItem> lines,
        double xSs,
        double ySs,
        Color color) {

        try (var _ = GraphicsState.save(g2, COLOR, FONT)) {
            g2.setColor(color);

            for (var line : lines) {
                drawText(g2, line, xSs, ySs);
            }
        }
    }

    /**
     * Sets the item's font on {@code g2} and leaves it set.
     *
     * @param xSs the content's left edge
     * @param ySs the content's top edge
     */
    static void drawText(Graphics2D g2, TextItem item, double xSs, double ySs) {
        g2.setFont(item.scaledFont());
        drawAt(g2, item.text(), item, xSs, ySs);
    }

    /**
     * @param xSs the content's left edge
     * @param ySs the content's top edge
     */
    static void drawAt(Graphics2D g2, String text, TypesetItem item, double xSs, double ySs) {
        g2.drawString(text, (float) (xSs + item.xSs()), (float) (ySs + item.baselineOffsetSs()));
    }
}
