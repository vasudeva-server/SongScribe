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
package songscribe.ui.dialog;

import java.util.function.Function;
import java.util.function.Predicate;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.util.Copyable;

/**
 * Everything a dialog may ask of the world outside itself. It carries one controller's
 * operations, and all of them.
 *
 * <p><strong>Function references rather than an interface, on purpose:</strong> a dialog holding
 * an object could ask for whatever its type exposes, including what the next person adds. These
 * references bound its reach to this class's accessors, with no receiver behind them.
 *
 * @param <I> what the dialog shows. Its bound permits {@code @Nullable} itself, for a family
 *            like {@code MarkDialog} whose input is absent on Add
 * @param <O> what the dialog's controls say on OK. Its bound permits {@code @Nullable}
 *            itself, for a dialog that gathers nothing and names {@code @Nullable Void}
 */
public final class DialogOps<I extends @Nullable Copyable<I>, O extends @Nullable Object> {

    private final Supplier<I> read;
    private final Predicate<O> wasModified;
    private final Function<O, @Nullable ValidationFailure> validate;
    private final Function<O, AfterCommit> commit;
    private final @Nullable Supplier<AfterCommit> remove;

    DialogOps(DialogController<I, O> controller) {
        read = () -> {
            var values = controller.read();

            // Returns values rather than the null literal: NullAway reads a bare type variable as
            // non-null whatever its bound permits, so a literal null here is rejected while the
            // same null travelling inside I is not. The same shape serves any generic method that
            // passes a nullable type variable through.
            return values == null ? values : values.copy();
        };
        wasModified = controller::dataWasModified;
        validate = controller::validate;
        commit = controller::commit;
        remove = controller.removal();
    }

    /** Asked afresh on each opening; what it answers is already a copy. */
    public Supplier<I> read() {
        return read;
    }

    /** Asked first on OK, before {@link #validate()}. */
    public Predicate<O> wasModified() {
        return wasModified;
    }

    public Function<O, @Nullable ValidationFailure> validate() {
        return validate;
    }

    /**
     * Reached only with values that {@link #wasModified()} and {@link #validate()} both accepted.
     * The dialog closes only when it answers {@link AfterCommit#CLOSE}.
     */
    public Function<O, AfterCommit> commit() {
        return commit;
    }

    /**
     * {@code null} when this dialog offers no Remove, in which case no Remove button is built at
     * all. The dialog closes only when it answers {@link AfterCommit#CLOSE}.
     */
    public @Nullable Supplier<AfterCommit> remove() {
        return remove;
    }
}
