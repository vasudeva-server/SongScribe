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

import songscribe.dom.MetronomeAttachment;
import songscribe.layout.DecorationLayout.Typeset;
import songscribe.layout.MetronomeContent;
import songscribe.util.GraphicsState;

/**
 * Draws the metronome-style markings: tempo changes and beat changes. Each is selectable on its
 * own, so each takes its own color.
 */
public final class MetronomeRenderer {

    private MetronomeRenderer() {
    }

    public static void render(
        LineInvariants invariants,
        ElementFrame.InLine frame,
        PlacedAttachment<? extends MetronomeAttachment, Typeset<MetronomeContent>> placed,
        Graphics2D g2
    ) {
        try (var _ = GraphicsState.save(g2)) {
            frame.setPartColor(invariants, placed.hitTarget(), g2);
            DecorationContentRenderer.draw(invariants, placed.layout(), g2);
        }
    }
}
