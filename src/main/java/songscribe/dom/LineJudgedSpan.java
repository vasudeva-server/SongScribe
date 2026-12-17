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
 * A pending span of a kind that is judged from its line alone. An ending is judged against the
 * repeat sections of the whole song, so {@link PendingEnding} is not one.
 */
public sealed interface LineJudgedSpan<S extends Span<?>> extends PendingSpan<S>
    permits PendingBeam, PendingHairpin, PendingTrill {

    /**
     * @return a spanned span carries the user offsets the file gave this span
     */
    Spanning<S> spanning(Line line, ElementRange range);
}
