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

import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.layout.DecorationLayouts;
import songscribe.layout.stacking.NoteAttachedStacker;

/** What one element that is being drawn is to its line. */
public sealed interface ElementFrame permits ElementFrame.InLine, ElementFrame.Preview {

    /**
     * Every renderer that draws an element at a horizontal position asks this. No device-pixel
     * snapping.
     */
    double resolveElementXSs(StaffElement element, LineInvariants invariants);

    /**
     * Every renderer of a decoration of a note that can be a preview asks this, so a previewed note's
     * decorations stack where the committed note's would.
     */
    DecorationLayouts decorationLayoutsFor(NoteElement note, LineInvariants invariants);

    /** An element of the line, at {@code elementIndex}. */
    record InLine(int elementIndex) implements ElementFrame {

        @Override
        public double resolveElementXSs(StaffElement element, LineInvariants invariants) {
            return invariants.layoutResult().getElementXSs(element);
        }

        @Override
        public DecorationLayouts decorationLayoutsFor(NoteElement note, LineInvariants invariants) {
            return invariants.layoutResult().decorationLayouts();
        }
    }

    /** The insertion preview, which is not in the line. It is drawn at the origin of X. */
    record Preview() implements ElementFrame {

        @Override
        public double resolveElementXSs(StaffElement element, LineInvariants invariants) {
            return 0;
        }

        @Override
        public DecorationLayouts decorationLayoutsFor(NoteElement note, LineInvariants invariants) {
            return NoteAttachedStacker.computePreviewDecorationLayouts(note, 0);
        }
    }
}
