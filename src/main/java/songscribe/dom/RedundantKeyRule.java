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

import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.message.mutation.Mutation;

/**
 * The modification rule that keeps a line's own key only where the key changes. An edit can give a
 * line, or the line before it, the key that the other one has.
 *
 * <p>Judged when the edit ends, because a paste over a key change removes it before it inserts the
 * fragment, and a key that is redundant only between the two must stay.
 */
final class RedundantKeyRule implements ModificationRule {

    /**
     * {@inheritDoc}
     *
     * @effects afterwards, no line of {@code song} holds a key of its own equal to the key it
     *     inherits, and every line runs in the key it ran in before
     */
    @Override
    public void apply(Song song, List<Mutation> batch) {
        song.keyInheritance().clearRedundantKeys();
    }

    /**
     * @param ownKey       null when the line establishes no key
     * @param inheritedKey null when nothing precedes the line, which then keeps its own key
     * @return the own key that the line keeps; null when it has none, or when its own key equals the
     *     one it inherits
     */
    static @Nullable Key keptOwnKey(@Nullable Key ownKey, @Nullable Key inheritedKey) {
        return ownKey != null && ownKey.equals(inheritedKey) ? null : ownKey;
    }
}
