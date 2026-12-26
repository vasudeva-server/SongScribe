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

package songscribe.dom;

import songscribe.engraving.StaffPosition;

/**
 * A key change written into the middle of a line: one {@link Key}, taking effect at this
 * element's position and holding until the next key change or the end of the song.
 *
 * <p><b>Position invariant.</b> A key change element is never the element at index 0 of a
 * line, and is always immediately preceded by an element whose {@link ElementType#isBarLine()}
 * or {@link ElementType#isRepeat()} is true. A key change belongs at the head of a measure,
 * and every path that can create one keeps it there.
 */
public final class KeyChangeElement extends StructuralElement {

    private Key key;

    public KeyChangeElement(Key key) {
        super(ElementType.KEY_CHANGE);
        this.key = key;
    }

    @Override
    public KeyChangeElement clone() {
        var copy = new KeyChangeElement(key);
        copy.copyStateFrom(this);

        return copy;
    }

    /**
     * Copies the key this element establishes, so an in-place restore undoes a key edit.
     *
     * @param source the key change whose key to take; always a {@code KeyChangeElement},
     *               because a copy names an element of the same class
     */
    @Override
    protected void copySubtypeStateFrom(StaffElement source) {
        key = ((KeyChangeElement) source).key;
    }

    public Key getKey() {
        return key;
    }

    /**
     * The element must be on a line. The answer follows the key in effect before the element on that
     * line.
     */
    public Key.AccidentalRun drawnRun() {
        var line = requireParentLine();

        return key.signatureRunFrom(line.keyBefore(line.getElementIndex(this)));
    }

    /**
     * The element must be on a line. The answer follows the key in effect before the element on that
     * line.
     */
    @Override
    public double getGlyphWidthSs() {
        return drawnRun().widthSs();
    }

    /**
     * Everything that follows from a key change is the caller's to drive through the mutation the
     * edit belongs to, not a side effect of this setter.
     */
    void setKey(Key key) {
        this.key = key;
    }

    @Override
    public StaffPosition seatSp() {
        return StaffPosition.MIDDLE_LINE;
    }
}
