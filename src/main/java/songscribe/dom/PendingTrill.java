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
 * A trill as a reader found it in a file, judged by {@link Trill#spanning}.
 *
 * @param yOffsetSs in staff spaces, positive downward
 */
public record PendingTrill(MarkEnds ends, double yOffsetSs) implements LineJudgedSpan<Trill> {

    @Override
    public Spanning<Trill> spanning() {
        return Trill.spanning(ends.line(), ends.range())
            .adjusting(trill -> trill.setUserOffset(UserOffset.vertical(yOffsetSs)));
    }
}
