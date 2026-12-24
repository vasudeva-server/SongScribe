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
package songscribe.binding;

import java.util.ArrayList;
import java.util.List;

/** Records what an {@link ObservableValue} holds each time it notifies. */
public final class NotifiedValues {

    private NotifiedValues() {
    }

    /**
     * @return a live list that gains the value of {@code source} at each notification delivered
     *     through {@code bindings} after this call
     */
    public static <T> List<T> of(Bindings bindings, ObservableValue<T> source) {
        var values = new ArrayList<T>();
        bindings.onNotify(source, () -> values.add(source.get()));
        return values;
    }
}
