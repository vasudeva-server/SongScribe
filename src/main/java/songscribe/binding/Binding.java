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

import java.util.Objects;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

/** One binding of a target to a source, in one direction. */
final class Binding<T extends @Nullable Object> implements Subscription {

    enum InitialWrite {
        WRITE,

        /** For a target whose value registration must not change. */
        SKIP
    }

    /**
     * Where a binding gets what it writes: the value that it watches, and the supplier of what
     * to write at each notification of that value.
     *
     * <p>{@code value} is run on every notification, including part-way through the other half's
     * write, so it must be cheap, free of side effects, and correct at that moment.
     */
    record Source<T extends @Nullable Object>(ObservableValue<?> watched, Supplier<T> value) {}

    private final WritableValue<T> target;
    private final Supplier<T> value;
    private final Subscription observation;
    private final WriteGuard guard;

    private T lastWritten;

    Binding(WritableValue<T> target, Source<T> source, InitialWrite initial, WriteGuard guard) {
        this.target = target;
        value = source.value();
        this.guard = guard;
        lastWritten = value.get();
        observation = TrackedValue.of(source.watched()).observe(this::apply);

        if (initial == InitialWrite.WRITE) {
            write(lastWritten);
        }
    }

    private void apply() {
        var next = value.get();

        if (guard.isOtherWriting(this)) {
            // Without this record, a later return to the value that this half last wrote would
            // look unchanged and would not be written.
            lastWritten = next;

            return;
        }

        if (!Objects.equals(lastWritten, next)) {
            write(next);
        }
    }

    private void write(T next) {
        // The write can change the source and so run apply() again before it returns. Recorded
        // after the write, this value would replace the newer one that the nested write recorded.
        lastWritten = next;
        guard.writeAs(this, () -> target.set(next));
    }

    @Override
    public void cancel() {
        observation.cancel();
    }
}
