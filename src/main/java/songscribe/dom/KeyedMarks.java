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
import java.util.Map;
import java.util.function.Function;
import java.util.function.UnaryOperator;

import org.jspecify.annotations.Nullable;

/**
 * The marks hung on one element, at most one for each key: an element's attachments by
 * {@link AttachmentKind}, a note's articulations by {@link ArticulationType}.
 *
 * @param <K> what a mark is held under
 * @param <M> the mark
 */
final class KeyedMarks<K, M extends LineElement> {

    private final Map<K, M> byKey;

    private final Function<M, K> keyOf;

    private final UnaryOperator<M> copyOf;

    private final Collection<M> view;

    /**
     * @param byKey an empty map, whose iteration order is the order of {@link #view()}
     * @param keyOf the key a mark is held under
     * @param copyOf a copy of a mark that carries its hand-placed offsets
     */
    KeyedMarks(Map<K, M> byKey, Function<M, K> keyOf, UnaryOperator<M> copyOf) {
        this.byKey = byKey;
        this.keyOf = keyOf;
        this.copyOf = copyOf;
        view = Collections.unmodifiableCollection(byKey.values());
    }

    /**
     * When a mark is held under {@code mark}'s key, {@code mark} takes that mark's hand-placed
     * offsets and replaces it.
     */
    void put(M mark) {
        var replaced = byKey.put(keyOf.apply(mark), mark);

        if (replaced != null) {
            mark.copyBaseStateFrom(replaced);
        }
    }

    void remove(K key) {
        byKey.remove(key);
    }

    void clear() {
        byKey.clear();
    }

    /**
     * @return {@code null} when no mark is held under {@code key}
     */
    @Nullable M find(K key) {
        return byKey.get(key);
    }

    /**
     * @return an unmodifiable view, which shows later writes to this store
     */
    Collection<M> view() {
        return view;
    }

    /**
     * Afterwards this store holds a copy of each of {@code source}'s marks, each with the offsets
     * of the mark it copies, and nothing else.
     */
    void replaceWithCopiesOf(KeyedMarks<K, M> source) {
        byKey.clear();

        for (var mark : source.byKey.values()) {
            put(copyOf.apply(mark));
        }
    }
}
