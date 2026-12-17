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

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * A beam as a reader found it in a file, judged by {@link Beam#spanning}.
 *
 * @param anchor in a line of the song being read
 * @param end    in the anchor's line at or after the anchor
 */
public record PendingBeam(StaffElement anchor, StaffElement end) implements LineJudgedSpan<Beam> {

    @Override
    public Spanning<Beam> spanning(Line line, ElementRange range) {
        return Beam.spanning(line, range);
    }
}
