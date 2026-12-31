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

import songscribe.dom.Line;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.hit.HitTarget;

/**
 * The selection, as the renderers of a line ask about it.
 */
public interface SelectionProvider {

    /** Nothing is selected on any line. */
    SelectionProvider NONE = new SelectionProvider() {

        @Override
        public boolean isSelected(HitTarget target, Line line) {
            return false;
        }

        @Override
        public boolean isElementSelected(int elementIndex, Line line) {
            return false;
        }

        @Override
        public @Nullable ElementRange selectedRange(Line line) {
            return null;
        }
    };

    boolean isSelected(HitTarget target, Line line);

    /**
     * An index range has no {@link HitTarget}; routing the question through
     * {@link #isSelected} would scan the line once per drawn element on every repaint.
     *
     * @param elementIndex may be past the end of the line, where nothing is selected
     */
    boolean isElementSelected(int elementIndex, Line line);

    /**
     * @return the range that a deletion of the selected elements covers
     *     ({@link songscribe.dom.StaffElementRun#effectiveRange}); null when {@code line} has no
     *     selected range of elements, also when the line itself is selected
     */
    @Nullable ElementRange selectedRange(Line line);
}
