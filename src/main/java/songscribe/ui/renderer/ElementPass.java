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

import org.jspecify.annotations.Nullable;

/**
 * What one paint of a line's elements shares.
 *
 * @param previewShift {@code null} when there is no preview. The caller translates the graphics by an
 *                     element's own shift; a mark that also reaches to other elements, such as a beamed
 *                     stem, takes their shifts from this.
 */
public record ElementPass(LineInvariants invariants, @Nullable PreviewShift previewShift) {
}
