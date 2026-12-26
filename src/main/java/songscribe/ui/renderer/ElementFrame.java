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

import org.jspecify.annotations.Nullable;

import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.hit.HitTarget;
import songscribe.layout.DecorationLayouts;
import songscribe.layout.LayoutResult;
import songscribe.layout.stacking.NoteAttachedStacker;

/** What one element that is being drawn is to its line. */
public sealed interface ElementFrame permits ElementFrame.InLine, ElementFrame.Preview {

    /** @return the X of the element in staff spaces */
    double resolveElementXSs(StaffElement element, LineInvariants invariants);

    /**
     * @return layouts that hold the decorations of {@code note}. Those of a previewed note stack where
     *     the committed note's would.
     */
    DecorationLayouts decorationLayoutsFor(NoteElement note, LineInvariants invariants);

    /**
     * @param note its type satisfies {@link songscribe.dom.ElementType#isNoteWithStem()}
     * @return that of an unbeamed note for a preview, which no beam joins
     */
    LayoutResult.StemLayout stemLayoutOf(NoteElement note, LineInvariants invariants);

    /** @return the layout of the beam that joins the element, or {@code null} when none does */
    LayoutResult.@Nullable BeamLayout joiningBeamLayout(LineInvariants invariants);

    /**
     * Sets on {@code g2} the color to draw {@code part} of the element in. A preview leaves the color
     * that the caller set.
     */
    void setPartColor(LineInvariants invariants, HitTarget part, Graphics2D g2);

    /** An element of the line, at {@code elementIndex}. */
    record InLine(int elementIndex) implements ElementFrame {

        public StaffElement element(LineInvariants invariants) {
            return invariants.line().getElement(elementIndex);
        }

        @Override
        public double resolveElementXSs(StaffElement element, LineInvariants invariants) {
            return invariants.layoutResult().getElementXSs(element);
        }

        @Override
        public DecorationLayouts decorationLayoutsFor(NoteElement note, LineInvariants invariants) {
            return invariants.layoutResult().decorationLayouts();
        }

        @Override
        public LayoutResult.StemLayout stemLayoutOf(NoteElement note, LineInvariants invariants) {
            return invariants.layoutResult().requireStemLayout(note);
        }

        @Override
        public LayoutResult.@Nullable BeamLayout joiningBeamLayout(LineInvariants invariants) {
            var beam = invariants.line().spanRegistry().findBeamJoining(elementIndex);

            return beam == null ? null : invariants.layoutResult().requireBeamLayout(beam);
        }

        @Override
        public void setPartColor(LineInvariants invariants, HitTarget part, Graphics2D g2) {
            g2.setColor(invariants.highlights().decorationColor(part, elementIndex));
        }
    }

    /**
     * The insertion preview, which is not in the line. It is drawn at the origin of X.
     * <p>
     * Code that can be given this value draws under {@link DisplayList#record}, so it may not set a
     * clip or use an operation that {@code record} refuses.
     */
    record Preview() implements ElementFrame {

        @Override
        public double resolveElementXSs(StaffElement element, LineInvariants invariants) {
            return 0;
        }

        @Override
        public DecorationLayouts decorationLayoutsFor(NoteElement note, LineInvariants invariants) {
            return NoteAttachedStacker.computePreviewDecorationLayouts(note);
        }

        @Override
        public LayoutResult.StemLayout stemLayoutOf(NoteElement note, LineInvariants invariants) {
            return LayoutResult.StemLayout.unbeamed(note);
        }

        @Override
        public LayoutResult.@Nullable BeamLayout joiningBeamLayout(LineInvariants invariants) {
            return null;
        }

        @Override
        public void setPartColor(LineInvariants invariants, HitTarget part, Graphics2D g2) {
        }
    }
}
