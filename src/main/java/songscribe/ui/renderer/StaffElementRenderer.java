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

import songscribe.dom.BarElement;
import songscribe.dom.BreathMarkElement;
import songscribe.dom.KeyChangeElement;
import songscribe.dom.NoteElement;
import songscribe.dom.RestElement;
import songscribe.dom.StaffElement;

/**
 * Renders one element of any kind, in the color the caller set.
 * <p>
 * The insertion preview is drawn under {@link DisplayList#record}, so nothing that draws an element
 * may set a clip or use an operation that {@code record} refuses.
 */
public final class StaffElementRenderer {

    private StaffElementRenderer() {
    }

    public static void render(
        LineInvariants invariants,
        ElementFrame frame,
        StaffElement element,
        Graphics2D g2
    ) {
        switch (element) {
            case RestElement rest -> RestRenderer.render(invariants, frame, rest, g2);
            case BreathMarkElement breathMark -> renderBreathMark(invariants, frame, breathMark, g2);
            case BarElement bar -> BarRenderer.render(invariants, frame, bar, g2);
            case KeyChangeElement keyChange ->
                KeySignatureRenderer.renderMidLine(invariants, frame, keyChange, g2);
            case NoteElement note -> NoteRenderer.render(invariants, frame, note, g2);
        }
    }

    private static void renderBreathMark(
        LineInvariants invariants,
        ElementFrame frame,
        BreathMarkElement element,
        Graphics2D g2
    ) {
        var breathXSs = frame.resolveElementXSs(element, invariants);

        // The glyph and its seat both come from the element's type, and the hit rect is built
        // from that same staff position, so the drawn glyph and its clickable area cannot
        // disagree.
        var breathYSs = invariants.staffPositionToComponentYSs(element.seatSp());

        ScaledGlyph.atDesignSize(element.glyph())
            .draw(g2, new Point2D.Double(breathXSs, breathYSs));
    }
}
