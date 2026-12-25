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

import java.util.Collection;
import java.util.Collections;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Set;

import com.google.errorprone.annotations.MustBeClosed;

/**
 * The accidental states that an edit gives its notes, held on the notes while the edit is measured
 * and before it is made. From construction to {@link #close} each note holds its new state, and
 * closing gives back the old state of every note that was not released. Nothing is recorded.
 *
 * <p>Use it only in a try-with-resources statement, because no undo step can take back a state that
 * is left on a note.
 */
public final class ProvisionalStamps implements AutoCloseable {

    private final List<AccidentalChain.ProvisionalStamp> stamps;
    private final Set<StaffElement> released = Collections.newSetFromMap(new IdentityHashMap<>());

    /**
     * @param restamps names each note at most once
     */
    @MustBeClosed
    public ProvisionalStamps(List<AccidentalChain.Restamp> restamps) {
        stamps = restamps.stream().map(AccidentalChain.Restamp::stampProvisionally).toList();
    }

    /** One per restamp, in the same order, whether or not its note was released. */
    public List<AccidentalChain.ProvisionalStamp> stamps() {
        return stamps;
    }

    /**
     * Lets notes keep their new states when this closes.
     *
     * @param elements matched by identity; one that no restamp names is ignored
     */
    public void release(Collection<? extends StaffElement> elements) {
        released.addAll(elements);
    }

    @Override
    public void close() {
        for (var stamp : stamps) {
            if (!released.contains(stamp.restamp().note())) {
                stamp.restore();
            }
        }
    }
}
