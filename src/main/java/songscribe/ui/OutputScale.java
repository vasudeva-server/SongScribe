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

package songscribe.ui;

import java.awt.Font;

import songscribe.dom.Ss;

/**
 * The scale at which a document is drawn on one output, such as the screen or paper.
 * <p>
 * An output pixel is the unit of that output's coordinates when no staff-space transform is in
 * effect.
 */
public interface OutputScale {

    /** @return the output pixels in one staff space */
    double pxPerSs();

    /**
     * @param documentFont a font whose size is expressed in document pixels
     * @return the font that draws that text in output pixels
     */
    Font toOutputFont(Font documentFont);

    /**
     * @return the output-pixel coordinate at which to draw text that stands at {@code ss}. It is
     *     not {@code ss} times {@link #pxPerSs} on every output, because an output can round it.
     */
    double textPosition(Ss ss);
}
