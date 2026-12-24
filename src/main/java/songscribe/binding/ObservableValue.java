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
 * A value that can be read and observed, but not written — only ever a bind <i>source</i>,
 * which is what stops a caller binding into a {@link Bindings#computed}. Only a {@link Bindings}
 * can observe one, and a notification is not a change; see {@link Bindings#onNotify}.
 *
 * <p>EDT-only. Values are replaced, never mutated; see the package documentation.
 */
public sealed interface ObservableValue<T extends @Nullable Object> permits Property, TrackedValue {

    T get();
}
