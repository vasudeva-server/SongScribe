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

import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

/**
 * One note's articulations, at most one of each {@link ArticulationType}, in the order their
 * types were first stored.
 *
 * <p>The order is the order a file writer emits them in, so a round trip keeps it.
 */
final class Articulations {

    private final Map<ArticulationType, Articulation> byType = new LinkedHashMap<>();

    /**
     * Stores {@code articulation} in its type's place. When the place held an articulation,
     * {@code articulation} takes that articulation's hand-placed offsets.
     */
    void put(Articulation articulation) {
        var replaced = byType.put(articulation.getType(), articulation);

        if (replaced != null) {
            articulation.copyBaseStateFrom(replaced);
        }
    }

    /**
     * No effect when no articulation of {@code type} is stored.
     */
    void remove(ArticulationType type) {
        byType.remove(type);
    }

    void clear() {
        byType.clear();
    }

    /**
     * @return {@code null} when no articulation of {@code type} is stored
     */
    @Nullable Articulation find(ArticulationType type) {
        return byType.get(type);
    }

    /**
     * @return an unmodifiable copy in insertion order, which later writes to this store leave
     *     unchanged
     */
    List<Articulation> view() {
        return List.copyOf(byType.values());
    }

    /**
     * Afterwards this store holds a copy of each of {@code source}'s articulations, each with the
     * offsets of the articulation it copies, and nothing else.
     */
    void replaceWithCopiesOf(Articulations source) {
        byType.clear();

        for (var articulation : source.byType.values()) {
            put(articulation.copy());
        }
    }
}
