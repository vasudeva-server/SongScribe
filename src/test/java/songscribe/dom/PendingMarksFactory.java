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

import java.util.List;

import static songscribe.dom.PendingMarks.LineStartMarks.STATED;

/**
 * {@link PendingMarks} that hold marks of one kind only, or none. Each says that the file states its
 * line starts, so the load adds only the one of the song's first syllable.
 */
public final class PendingMarksFactory {

    private PendingMarksFactory() {
    }

    public static PendingMarks none() {
        return tuplets(List.of());
    }

    public static PendingMarks tuplets(List<PendingTuplet> tuplets) {
        return new PendingMarks(tuplets, List.of(), List.of(), List.of(), List.of(), List.of(), STATED);
    }

    public static PendingMarks endings(List<PendingEnding> endings) {
        return new PendingMarks(List.of(), endings, List.of(), List.of(), List.of(), List.of(), STATED);
    }

    public static PendingMarks hairpins(List<PendingHairpin> hairpins) {
        return new PendingMarks(List.of(), List.of(), hairpins, List.of(), List.of(), List.of(), STATED);
    }

    public static PendingMarks ties(List<PendingTie> ties) {
        return new PendingMarks(List.of(), List.of(), List.of(), List.of(), List.of(), ties, STATED);
    }
}
