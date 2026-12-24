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

import java.util.function.Function;
import org.jspecify.annotations.Nullable;

/**
 * The two conversions between a value of type {@code A} and the same value as type {@code B}.
 *
 * <p>{@code forward(backward(b))} must equal {@code b} for every {@code b} written through the
 * pair, or the {@code B} side holds another value than the one that the {@code A} side was given.
 * {@code backward(forward(a))} need not equal {@code a}: a value that {@code B} cannot hold reads
 * as one that it can.
 */
public record Transform<A extends @Nullable Object, B extends @Nullable Object>(
    Function<A, B> forward,
    Function<B, A> backward
) {}
