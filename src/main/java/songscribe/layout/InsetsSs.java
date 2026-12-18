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

import java.awt.Insets;

import songscribe.dom.DocumentScale;

/** Insets in staff spaces: top, left, bottom, right. */
public record InsetsSs(double top, double left, double bottom, double right) {

    public Insets toDocInsets() {
        return new Insets(
            DocumentScale.ssToDocPx(top).positionPx(),
            DocumentScale.ssToDocPx(left).positionPx(),
            DocumentScale.ssToDocPx(bottom).positionPx(),
            DocumentScale.ssToDocPx(right).positionPx()
        );
    }
}
