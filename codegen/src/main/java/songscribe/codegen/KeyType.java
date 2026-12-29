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

import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.regex.Pattern;

/** The type of the constant of a string, as the placeholders of its {@code MessageFormat} pattern decide it. */
final class KeyType {

    /** An apostrophe pair, or a quoted run, neither of which holds a placeholder. */
    private static final Pattern QUOTED = Pattern.compile("''|'[^']*('|$)");

    private static final Pattern PLACEHOLDER = Pattern.compile("\\{\\s*(\\d+)\\s*(?:,\\s*(\\w+))?");

    private static final Pattern NUMERIC_FORMAT = Pattern.compile("number|choice");

    private static final List<String> CLASS_NAMES = List.of("PlainKey", "UnaryKey", "BinaryKey", "TernaryKey");

    private KeyType() {}

    /** One string of the properties file. */
    record StringEntry(String key, String pattern) {
    }

    /**
     * A pattern takes at most three arguments, numbered from 0 with no gap. Any other pattern
     * fails the build.
     *
     * @return the type, such as {@code BinaryKey<Number, String>}
     */
    static String of(StringEntry entry) {
        var numericByIndex = new TreeMap<Integer, Boolean>();
        var matcher = PLACEHOLDER.matcher(QUOTED.matcher(entry.pattern()).replaceAll(""));

        while (matcher.find()) {
            var format = matcher.group(2);
            var isNumeric = format != null && NUMERIC_FORMAT.matcher(format).matches();
            numericByIndex.merge(Integer.parseInt(matcher.group(1)), isNumeric, Boolean::logicalOr);
        }

        var count = numericByIndex.size();

        if (count >= CLASS_NAMES.size() || (count > 0 && numericByIndex.lastKey() != count - 1)) {
            throw new InvalidPropertiesException(
                "Key '%s' needs at most %d arguments, numbered from 0 with no gap: %s"
                    .formatted(entry.key(), CLASS_NAMES.size() - 1, entry.pattern())
            );
        }

        if (count == 0) {
            return CLASS_NAMES.getFirst();
        }

        var typeArguments = new ArrayList<String>();
        numericByIndex.values().forEach(isNumeric -> typeArguments.add(isNumeric ? "Number" : "String"));
        return "%s<%s>".formatted(CLASS_NAMES.get(count), String.join(", ", typeArguments));
    }
}
