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
 *                     the elements of one tuplet. It holds {@code checkedGrade} when that is not
 *                     {@code null}, also when the beat now in force would not give that grade to a
 *                     new tuplet.
 * @param checkedGrade the grade of the tuplet that the selection is exactly, grace notes at its
 *                     ends aside; {@code null} when the selection is not exactly a tuplet
 */
public record TupletMenuState(Set<TupletGrade> validGrades, @Nullable TupletGrade checkedGrade) {

    public static final TupletMenuState NONE = new TupletMenuState(Set.of(), null);

    public TupletMenuState {
        validGrades = Set.copyOf(validGrades);
    }
}
