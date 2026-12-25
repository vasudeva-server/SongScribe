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

import java.util.List;

import songscribe.Strings;

/**
 * A user-facing string named but not resolved: a {@link songscribe.Strings} key together with
 * the arguments its {@code MessageFormat} pattern needs. Resolving is a locale concern that
 * belongs to whoever displays the message, so code deciding <em>what</em> to tell the user
 * produces no text.
 *
 * <p>An argument can itself be a {@code LocalizedMessage}, which stands for its own resolved
 * text.
 *
 * @param key  a {@link songscribe.Strings} constant, never a raw string literal
 * @param args one argument for each placeholder of {@code key}'s pattern, in the order the
 *             pattern indexes them; none for a pattern with no placeholder
 */
public record LocalizedMessage(String key, List<Object> args) {

    public LocalizedMessage {
        args = List.copyOf(args);
    }

    public static LocalizedMessage of(String key, Object... args) {
        return new LocalizedMessage(key, List.of(args));
    }

    public String resolve() {
        if (args.isEmpty()) {
            return Strings.get(key);
        }

        var resolvedArgs = args
            .stream()
            .map(arg -> arg instanceof LocalizedMessage nested ? nested.resolve() : arg)
            .toArray();

        return Strings.get(key, resolvedArgs);
    }
}
