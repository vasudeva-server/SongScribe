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

package songscribe.ui;

import songscribe.Strings;

/**
 * A user-facing string named but not resolved: a {@link songscribe.Strings} key together with
 * the arguments its pattern needs. Resolving is a locale concern that belongs to whoever
 * displays the message, so code deciding <em>what</em> to tell the user produces no text.
 *
 * <p>A message with one text argument can take another {@code LocalizedMessage} as that argument,
 * which stands for its own resolved text.
 */
public sealed interface LocalizedMessage {

    Strings.Key key();

    String resolve();

    static LocalizedMessage of(Strings.PlainKey key) {
        return new Plain(key);
    }

    static <A> LocalizedMessage of(Strings.UnaryKey<A> key, A first) {
        return new Unary<>(key, first);
    }

    static LocalizedMessage of(Strings.UnaryKey<String> key, LocalizedMessage argument) {
        return new Nested(key, argument);
    }

    static <A, B> LocalizedMessage of(Strings.BinaryKey<A, B> key, A first, B second) {
        return new Binary<>(key, first, second);
    }

    static <A, B, C> LocalizedMessage of(Strings.TernaryKey<A, B, C> key, A first, B second, C third) {
        return new Ternary<>(key, first, second, third);
    }

    record Plain(Strings.PlainKey key) implements LocalizedMessage {
        @Override
        public String resolve() {
            return key.get();
        }
    }

    record Unary<A>(Strings.UnaryKey<A> key, A first) implements LocalizedMessage {
        @Override
        public String resolve() {
            return key.format(first);
        }
    }

    record Nested(Strings.UnaryKey<String> key, LocalizedMessage argument) implements LocalizedMessage {
        @Override
        public String resolve() {
            return key.format(argument.resolve());
        }
    }

    record Binary<A, B>(Strings.BinaryKey<A, B> key, A first, B second) implements LocalizedMessage {
        @Override
        public String resolve() {
            return key.format(first, second);
        }
    }

    record Ternary<A, B, C>(Strings.TernaryKey<A, B, C> key, A first, B second, C third)
        implements LocalizedMessage {
        @Override
        public String resolve() {
            return key.format(first, second, third);
        }
    }
}
