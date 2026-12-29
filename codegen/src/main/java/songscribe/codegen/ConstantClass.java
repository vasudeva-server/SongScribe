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

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Collection;
import java.util.Locale;
import java.util.Properties;
import java.util.Set;
import java.util.SortedMap;
import java.util.TreeMap;

/** A generated class that has one constant for each key of a properties file. */
enum ConstantClass {

    FLAT_LAF_KEY {
        @Override
        Set<String> keys(Path propertiesFile) throws IOException {
            return FlatLafKeys.read(propertiesFile);
        }

        @Override
        String constantName(String key) {
            return super.constantName(FlatLafKeys.withoutPrefix(key));
        }

        @Override
        DeclarationWriter declarationWriter(Path propertiesFile, Collection<String> keys) throws IOException {
            var types = FlatLafKeys.valueTypes(propertiesFile, keys);
            return (constant, key) -> {
                var type = types.get(key).getSimpleName();
                return "public static final FlatLafKey<%s> %s = new FlatLafKey<>(\"%s\", %s.class);"
                    .formatted(type, constant, key, type);
            };
        }
    },

    STRINGS {
        @Override
        Set<String> keys(Path propertiesFile) throws IOException {
            var keys = load(propertiesFile).stringPropertyNames();

            for (var key : keys) {
                if (!key.matches(STRING_KEY)) {
                    throw new InvalidPropertiesException(
                        "Invalid key in %s: '%s'. A key must match %s".formatted(propertiesFile, key, STRING_KEY)
                    );
                }
            }

            return keys;
        }

        @Override
        DeclarationWriter declarationWriter(Path propertiesFile, Collection<String> keys) throws IOException {
            var patterns = load(propertiesFile);
            return (constant, key) -> {
                var type = KeyType.of(new KeyType.StringEntry(key, patterns.getProperty(key)));
                var typeArguments = type.indexOf('<') < 0 ? "" : "<>";
                var className = type.replaceFirst("<.*", "");
                return "public static final %s %s = new %s%s(\"%s\");"
                    .formatted(type, constant, className, typeArguments, key);
            };
        }
    };

    /** Writes the declaration of one constant. */
    @FunctionalInterface
    interface DeclarationWriter {
        String write(String constant, String key);
    }

    private static final String STRING_KEY = "[a-z][a-z0-9]*(\\.[a-z][a-z0-9]*)*";

    abstract Set<String> keys(Path propertiesFile) throws IOException;

    /** @param keys all the keys that the writer can get */
    abstract DeclarationWriter declarationWriter(Path propertiesFile, Collection<String> keys) throws IOException;

    /** @return the declaration of each constant, by the name of the constant */
    final SortedMap<String, String> declarations(Path propertiesFile) throws IOException {
        var constants = constants(propertiesFile);
        var writer = declarationWriter(propertiesFile, constants.values());
        var declarations = new TreeMap<String, String>();
        constants.forEach((constant, key) -> declarations.put(constant, writer.write(constant, key)));
        return declarations;
    }

    /** @return the key of each constant, by the name of the constant */
    SortedMap<String, String> constants(Path propertiesFile) throws IOException {
        var constants = new TreeMap<String, String>();

        for (var key : keys(propertiesFile)) {
            var constant = constantName(key);
            var otherKey = constants.put(constant, key);

            if (otherKey != null) {
                throw new InvalidPropertiesException(
                    "Keys '%s' and '%s' of %s have the same constant name: %s"
                        .formatted(otherKey, key, propertiesFile, constant)
                );
            }
        }

        return constants;
    }

    String constantName(String key) {
        return key.toUpperCase(Locale.ROOT).replace('.', '_');
    }

    static Properties load(Path propertiesFile) throws IOException {
        var properties = new Properties();

        try (var reader = Files.newBufferedReader(propertiesFile)) {
            properties.load(reader);
        }

        return properties;
    }
}
