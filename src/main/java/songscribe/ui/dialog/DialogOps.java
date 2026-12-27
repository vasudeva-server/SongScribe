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
 * @param <O> what the dialog's controls say on OK
 */
public final class DialogOps<I extends @Nullable Copyable<I>, O> {

    private final Supplier<I> read;
    private final Function<O, SubmitOutcome> submit;
    private final @Nullable Supplier<AfterCommit> removal;

    DialogOps(DialogController<I, O> controller) {
        read = () -> {
            var values = controller.read();

            // Returns values rather than the null literal: NullAway reads a bare type variable as
            // non-null whatever its bound permits, so a literal null here is rejected while the
            // same null travelling inside I is not.
            return values == null ? values : values.copy();
        };
        submit = controller::submit;
        removal = controller.removal();
    }

    /**
     * What it supplies is a copy, so editing it reaches nothing outside the dialog.
     */
    public Supplier<I> read() {
        return read;
    }

    /**
     * Answers an OK, as {@link DialogController#submit} states. Close the dialog only when it
     * answers {@link AfterCommit#CLOSE}, and show the user a {@link ValidationFailure}.
     */
    public Function<O, SubmitOutcome> submit() {
        return submit;
    }

    /**
     * {@code null} when the dialog offers no Remove. Close the dialog only when the removal
     * answers {@link AfterCommit#CLOSE}.
     */
    public @Nullable Supplier<AfterCommit> removal() {
        return removal;
    }
}
