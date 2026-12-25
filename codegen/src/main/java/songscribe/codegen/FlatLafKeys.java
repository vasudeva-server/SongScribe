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
package songscribe.codegen;

import java.awt.Color;
import java.awt.Insets;
import java.io.IOException;
import java.nio.file.Path;
import java.util.Collection;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.regex.Pattern;

import com.formdev.flatlaf.FlatLaf;

import songscribe.lookandfeel.AppLookAndFeel;

/** The custom keys of {@code FlatLaf.properties}, and the type of the value that FlatLaf gives each. */
final class FlatLafKeys {

    static final String PREFIX = "SongScribe.";
    private static final Pattern CUSTOM_KEY =
        Pattern.compile("(?<selectors>(\\[[^]]*])*)(?<key>" + Pattern.quote(PREFIX) + ".+)");

    /**
     * FlatLaf applies every other selector, such as {@code [mac]}, only on a matching computer, so the
     * build cannot check its lines.
     */
    private static final Set<String> CHECKED_SELECTORS = Set.of("", "[light]", "[dark]");

    /**
     * The {@code FlatLafKey} template must import each type, and its {@code get()} must convert each type
     * whose values are mutable or are a {@code UIResource}. Otherwise a write to a returned value changes
     * the theme, or a component loses the value when the look and feel changes.
     */
    private static final List<Class<?>> VALUE_TYPES = List.of(Color.class, Insets.class, Integer.class, Float.class);

    private FlatLafKeys() {}

    /** @param key a custom key, which begins with {@value #PREFIX} */
    static String withoutPrefix(String key) {
        return key.substring(PREFIX.length());
    }

    /** @return the custom keys of the file, without their selectors */
    static Set<String> read(Path propertiesFile) throws IOException {
        var keys = new TreeSet<String>();

        for (var name : ConstantClass.load(propertiesFile).stringPropertyNames()) {
            var matcher = CUSTOM_KEY.matcher(name);

            if (!matcher.matches()) {
                continue;
            }

            if (!CHECKED_SELECTORS.contains(matcher.group("selectors"))) {
                throw new InvalidPropertiesException(
                    "'%s' in %s: a custom key can have only the selector [light] or [dark]"
                        .formatted(name, propertiesFile)
                );
            }

            keys.add(matcher.group("key"));
        }

        return keys;
    }

    static Map<String, Class<?>> valueTypes(Path propertiesFile, Collection<String> keys) {
        FlatLaf.registerCustomDefaultsSource(propertiesFile.getParent().toFile());

        var types = new HashMap<String, Class<?>>();

        for (var lookAndFeel : AppLookAndFeel.values()) {
            var defaults = lookAndFeel.create().getDefaults();

            for (var key : keys) {
                var value = defaults.get(key);

                if (value == null) {
                    throw new InvalidPropertiesException(
                        "'%s' in %s has no valid value in the look and feel %s"
                            .formatted(key, propertiesFile, lookAndFeel)
                    );
                }

                var type = valueType(key, value);
                var otherType = types.put(key, type);

                if (otherType != null && otherType != type) {
                    throw new InvalidPropertiesException(
                        "'%s' is a %s in the look and feel %s, and a %s in another one"
                            .formatted(key, type.getSimpleName(), lookAndFeel, otherType.getSimpleName())
                    );
                }
            }
        }

        return types;
    }

    private static Class<?> valueType(String key, Object value) {
        return VALUE_TYPES.stream()
            .filter(type -> type.isInstance(value))
            .findFirst()
            .orElseThrow(() -> new InvalidPropertiesException(
                "'%s' has the value type %s, which is none of %s"
                    .formatted(key, value.getClass().getSimpleName(), VALUE_TYPES)
            ));
    }
}
