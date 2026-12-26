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

import songscribe.layout.TieLayout;
import songscribe.util.GraphicsState;

/** Draws the ties of a staff line, including the half of a broken tie that is on it. */
public final class TieRenderer {

    private TieRenderer() {
    }

    public static void render(LineInvariants invariants, Graphics2D g2) {
        for (var tieLayout : invariants.layoutResult().tieLayouts()) {
            renderTie(invariants, tieLayout, g2);
        }
    }

    private static void renderTie(LineInvariants invariants, TieLayout layout, Graphics2D g2) {
        try (var _ = GraphicsState.save(g2)) {
            invariants.translateToLayoutSpace(g2);
            g2.setColor(invariants.highlights().tieColor(layout.placement()));

            g2.fill(layout.inkSs());
        }
    }
}
