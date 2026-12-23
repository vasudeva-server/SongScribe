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
import songscribe.layout.LayoutResult.DecorationLayout.Typeset;
import songscribe.layout.MetronomeContent;

public abstract class MetronomeRenderer {

    protected void renderAttachment(
        LineInvariants invariants,
        ElementFrame frame,
        PlacedAttachment<? extends MetronomeAttachment, Typeset<MetronomeContent>> placed,
        Graphics2D g2
    ) {
        var decorationLayout = placed.layout();
        var ySs = RenderingUtils.layoutYToComponentYSs(decorationLayout.ySs(), invariants);

        // A metronome marking is selectable in its own right, so its selection is folded into
        // the color resolved from the owner note rather than applied over it: an unselected
        // marking still follows its note through playback, hover and range selection.
        var color = RenderingUtils.decorationColor(
            placed.hitTarget(), placed.element(), invariants, frame);

        DecorationContentRenderer.draw(
            g2, decorationLayout.content(), decorationLayout.xSs(), ySs, color);
    }
}
