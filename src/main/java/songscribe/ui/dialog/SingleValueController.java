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

import org.jspecify.annotations.Nullable;

import songscribe.util.Copyable;

/**
 * The controller of a dialog that shows one value and gathers one of the same type.
 *
 * <p>{@link #read()} answers {@code null} when there is no value yet, and every gathered value then
 * counts as a change.
 *
 * <p><strong>One type parameter, not two</strong>, because two let a subclass name unrelated types,
 * which are never equal, so every OK would count as a change.
 *
 * @param <T> the value's type. Its {@code equals} must compare by value, because otherwise an
 *            unchanged OK adds an undo step and marks the document as modified
 */
public abstract class SingleValueController<T extends Copyable<T>> extends DialogController<@Nullable T, T> {

    @Override
    protected final boolean wouldChange(T values) {
        return !values.equals(read());
    }
}
