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

/**
 * A property graph: values that can be read and observed, values that can be
 * written, and declarative bindings between them.
 *
 * <p>Nothing here knows about Swing. The views over Swing's own controls are in
 * {@code songscribe.ui.binding}. The owner of any other storage constructs an
 * {@link ObservableView} or a {@link ViewProperty} over it.
 *
 * <h2>Package invariants</h2>
 *
 * <p><b>Every call in this package happens on the EDT.</b> Nothing here is synchronized, so a
 * call from another thread can corrupt a dependency set or lose a notification, and nothing
 * reports it.
 *
 * <p><b>Values are replaced, never mutated.</b> A change made inside a value notifies nobody,
 * and every binding and {@code computed} that depends on it keeps what it last saw.
 */
@NullMarked
package songscribe.binding;

import org.jspecify.annotations.NullMarked;
