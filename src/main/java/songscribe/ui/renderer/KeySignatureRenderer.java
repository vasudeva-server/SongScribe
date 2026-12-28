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

import java.awt.Graphics2D;
import java.awt.geom.Point2D;

import songscribe.dom.Key;
import songscribe.dom.KeyChangeElement;
import songscribe.layout.CautionaryKeySignature;
import songscribe.util.GraphicsState;

/**
 * Renders the key signature runs of a staff line: the header's, a mid-line key change, and the
 * cautionary key change at the end of a line.
 */
public final class KeySignatureRenderer {

    private KeySignatureRenderer() {
    }

    /**
     * The element's column and its hit target are sized from
     * {@link KeyChangeElement#drawnRun()}, so drawing anything else moves the ink off both.
     */
    public static void renderMidLine(
        LineInvariants invariants,
        ElementFrame frame,
        KeyChangeElement element,
        Graphics2D g2
    ) {
        drawRun(invariants, element.drawnRun(), frame.resolveElementXSs(element, invariants), g2);
    }

    /**
     * Painted in the element color: a cautionary signature is not an element of the line, so no
     * paint loop colors it for selection or playback.
     */
    public static void renderCautionary(
        LineInvariants invariants,
        CautionaryKeySignature.Placement placement,
        Graphics2D g2
    ) {
        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.ELEMENT_COLOR);

            if (placement instanceof CautionaryKeySignature.Placement.WithBarLine withBarLine) {
                BarRenderer.drawSingleBarLine(
                    g2, new Point2D.Double(withBarLine.barLineXSs(), invariants.middleLine().ySs()));
            }

            drawRun(invariants, placement.run(), placement.accidentalsXSs(), g2);
        }
    }

    static void drawRun(
        LineInvariants invariants,
        Key.AccidentalRun run,
        double leftXSs,
        Graphics2D g2
    ) {
        for (var accidental : run.accidentals()) {
            var originSs = new Point2D.Double(
                leftXSs + accidental.xSs(),
                invariants.staffPositionToComponentYSs(accidental.staffPosition()));
            ScaledGlyph.atDesignSize(accidental.glyph()).draw(g2, originSs);
        }
    }
}
