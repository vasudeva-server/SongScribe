/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package songscribe.dom;

/**
 * A bar a song may end with: a final barline, or a repeat back.
 */
public enum TerminalType {
    FINAL_DOUBLE_BARLINE(ElementType.FINAL_DOUBLE_BARLINE),
    REPEAT_RIGHT(ElementType.REPEAT_RIGHT);

    private final ElementType elementType;

    TerminalType(ElementType elementType) {
        this.elementType = elementType;
    }

    public ElementType elementType() {
        return elementType;
    }

    StaffElement newElement() {
        return elementType.newInstance();
    }

    /**
     * Keeps what {@code displaced} carries that a barline of this type can hold, such as an
     * annotation.
     */
    StaffElement elementReplacing(StaffElement displaced) {
        return StaffElement.convertedFrom(elementType, displaced);
    }
}
