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


/**
 * Draws the song's tempo at the right edge of the first line's staff header. The mark is inert:
 * its hit target is {@code HitTarget.SongTempo}, and a double-click on it opens the tempo dialog,
 * but it can never be selected, hovered or played back, so it always paints in
 * {@link RenderingUtils#ELEMENT_COLOR}. It draws through the same
 * {@link MetronomeRenderer#drawContent} core as every per-note tempo change.
 */
public final class SongTempoMarkRenderer {

    private static final SongTempoMarkRenderer INSTANCE = new SongTempoMarkRenderer();

    private SongTempoMarkRenderer() {
    }

    public static SongTempoMarkRenderer getInstance() {
        return INSTANCE;
    }

    public void render(LineInvariants invariants, Graphics2D g2) {
        var typeset = invariants.getLayoutResult().decorationLayouts().songTempoMark();

        if (typeset == null) {
            return;
        }

        DecorationContentRenderer.draw(
            g2,
            typeset.content(),
            typeset.xSs(),
            RenderingUtils.layoutYToComponentYSs(typeset.ySs(), invariants),
            RenderingUtils.ELEMENT_COLOR);
    }
}
