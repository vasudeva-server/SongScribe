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

package songscribe.layout;

import java.awt.Font;

/**
 * A run of text in a decoration's typeset content, drawn as one string at one position.
 *
 * @param scaledFont the font already sized in staff spaces, so a renderer drawing inside the
 *                   staff-space transform sets it verbatim rather than deriving it on every paint
 */
public record TextItem(String text, Font scaledFont, double xSs, double baselineOffsetSs)
    implements TypesetItem {

    @Override
    public TextItem translateYSs(double dySs) {
        return new TextItem(text, scaledFont, xSs, baselineOffsetSs + dySs);
    }
}
