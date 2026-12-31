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

import songscribe.dom.StaffElementRun.ElementRange;

/**
 * What should happen to a {@link Span} when a pending {@link ElementChange} lands on its run:
 * the answer {@link Span#outcomeFor} gives, and the one answer the sweep acts on.
 */
public sealed interface SpanOutcome permits SpanOutcome.Keep, SpanOutcome.Remove, SpanOutcome.Reshape {

    enum Keep implements SpanOutcome {
        INSTANCE
    }

    record Remove(ChangeReason reason) implements SpanOutcome { }

    /**
     * The span stays with new ends, and the change report has no entry for it.
     *
     * @param span  a hairpin or a beam
     * @param range over the change's {@link ElementChange#projectedElements}, not over the run before
     *              the change. Its ends can be the ends that the span has, for a hairpin only
     */
    record Reshape(Span<?> span, ElementRange range) implements SpanOutcome { }
}
