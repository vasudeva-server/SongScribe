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

import songscribe.dom.DocumentScale;
import songscribe.dom.Ss;

/**
 * The scale of output on paper, where an output pixel is a document pixel: it depends on neither
 * the zoom nor the display.
 */
public record PaperScale() implements OutputScale {

    @Override
    public double pxPerSs() {
        return DocumentScale.PIXELS_PER_STAFF_SPACE;
    }

    @Override
    public Font toOutputFont(Font documentFont) {
        return documentFont;
    }

    @Override
    public double textPosition(Ss ss) {
        return DocumentScale.ssToDocPx(ss.value()).value();
    }
}
