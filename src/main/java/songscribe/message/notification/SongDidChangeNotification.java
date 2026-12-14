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

package songscribe.message.notification;

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.dom.Song;
import songscribe.message.mutation.LineScopedMutation;
import songscribe.message.mutation.Mutation;

/**
 * Posted when one or more mutations have been applied to the song.
 *
 * <p>The mutation list is never empty, so a subscriber may read the first mutation without
 * guarding, and it holds every state change the bracket made.
 *
 * <p>EDT only: the cached {@link #getLine()} result is not synchronized.
 */
public abstract class SongDidChangeNotification extends LintInputsDidChangeNotification {

    private final List<Mutation> mutations;

    // null is a valid cached result, so the flag is separate.
    private boolean lineIsCached;
    @Nullable
    private Line cachedLine;

    /**
     * @param mutations not empty, and not changed afterwards
     */
    protected SongDidChangeNotification(Song song, List<Mutation> mutations) {
        super(song);
        this.mutations = mutations;
    }

    public List<Mutation> getMutations() {
        return mutations;
    }

    /**
     * @return the line shared by every line-scoped mutation in the list, or {@code null} when
     *         there are none or they target different lines — see {@link #touchesLine}
     */
    @Nullable
    public Line getLine() {
        if (lineIsCached) {
            return cachedLine;
        }

        Line result = null;

        for (var mutation : getMutations()) {
            if (mutation instanceof LineScopedMutation lineMutation) {
                var line = lineMutation.getLine();

                if (result == null) {
                    result = line;
                } else if (result != line) {
                    result = null;
                    break;
                }
            }
        }

        cachedLine = result;
        lineIsCached = true;
        return result;
    }

    public boolean touchesLine(Line line) {
        for (var mutation : getMutations()) {
            if (mutation instanceof LineScopedMutation lineMutation && lineMutation.getLine() == line) {
                return true;
            }
        }

        return false;
    }

    public boolean hasMutationOf(Class<? extends Mutation> type) {
        for (var mutation : getMutations()) {
            if (type.isInstance(mutation)) {
                return true;
            }
        }

        return false;
    }

    @Override
    public String toString() {
        return super.toString() + "(mutations=" + getMutations() + ')';
    }
}
