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

package songscribe.ui.selection;

import java.util.Set;

import org.jspecify.annotations.Nullable;

import songscribe.dom.TupletGrade;

/**
 * What the tuplet menu shows for a selection: the grades it enables and the one it checks.
 *
 * @param validGrades  empty when the selection can take no grade, as when it holds only some of
 *                     the elements of one tuplet
 * @param checkedGrade the grade of the tuplet that the selection is exactly, grace notes at its
 *                     ends aside, so that a choice of another grade changes that tuplet;
 *                     {@code null} when the selection is not exactly a tuplet, so that a choice
 *                     adds one, which replaces any tuplet that shares an element with the selection
 */
public record TupletToggleInfo(Set<TupletGrade> validGrades, @Nullable TupletGrade checkedGrade) {

    public static final TupletToggleInfo NONE = new TupletToggleInfo(Set.of(), null);

    public TupletToggleInfo {
        validGrades = Set.copyOf(validGrades);
    }
}
