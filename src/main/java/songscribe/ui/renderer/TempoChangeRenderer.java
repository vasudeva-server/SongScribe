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

import songscribe.dom.TempoChangeAttachment;
import songscribe.layout.LayoutResult.DecorationLayout.Typeset;
import songscribe.layout.MetronomeContent;

public final class TempoChangeRenderer extends MetronomeRenderer {

    private static final TempoChangeRenderer INSTANCE = new TempoChangeRenderer();

    private TempoChangeRenderer() {
    }

    public static TempoChangeRenderer getInstance() {
        return INSTANCE;
    }

    /**
     * Every mark this renderer draws is attached to a note and is therefore a selectable hit
     * target; the song's own tempo ({@link SongTempoMarkRenderer}) is a hit target that opens the
     * tempo dialog on a double-click but cannot be selected.
     */
    public void render(
        LineInvariants invariants,
        ElementFrame.InLine frame,
        PlacedAttachment<TempoChangeAttachment, Typeset<MetronomeContent>> placed,
        Graphics2D g2
    ) {
        renderAttachment(invariants, frame, placed, g2);
    }
}
