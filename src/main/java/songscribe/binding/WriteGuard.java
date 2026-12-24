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

import org.jspecify.annotations.Nullable;

/**
 * Which {@link Binding} is writing, so that the other half of a two-way binding does not write
 * the same change back.
 *
 * <p>The scope is one binding, or the two halves of one two-way binding, never a whole
 * {@link Bindings}: a wider guard swallows legitimate propagation through other bindings.
 * A two-way pair shares one guard, or a change from outside the pair is pushed straight
 * back out by the far half.
 */
final class WriteGuard {

    private @Nullable Binding<?> writer = null;

    /** False while {@code binding} itself writes, so that it can write a change its write causes. */
    boolean isOtherWriting(Binding<?> binding) {
        return writer != null && writer != binding;
    }

    void writeAs(Binding<?> binding, Runnable write) {
        var outerWriter = writer;
        writer = binding;

        try {
            write.run();
        } finally {
            writer = outerWriter;
        }
    }
}
