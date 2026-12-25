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
import java.util.regex.Pattern;

/**
 * Fails when the production sources do not read a constant of a {@link ConstantClass}. A read is the
 * text {@code ClassName.CONSTANT} in a Java file, so a constant read only through a static import
 * fails the build.
 */
final class CheckConstantUse {

    private CheckConstantUse() {}

    /**
     * @param args the {@link ConstantClass}, the simple name of the generated class, its properties file, and the root
     *     of the production sources
     */
    public static void main(String[] args) throws IOException {
        var constantClass = ConstantClass.valueOf(args[0]);
        var className = args[1];
        var propertiesFile = Path.of(args[2]);
        var sourceRoot = Path.of(args[3]);

        var unread = constantClass.constants(propertiesFile);
        var use = Pattern.compile("\\b" + className + "\\.([A-Z][A-Z0-9_]*)");

        try (var files = Files.walk(sourceRoot)) {
            for (var file : (Iterable<Path>) files.filter(path -> path.toString().endsWith(".java"))::iterator) {
                use.matcher(Files.readString(file)).results().forEach(match -> unread.remove(match.group(1)));
            }
        }

        if (!unread.isEmpty()) {
            throw new InvalidPropertiesException(
                "Nothing reads these keys of %s. Remove them, or read them:\n  %s"
                    .formatted(propertiesFile, String.join("\n  ", unread.values()))
            );
        }
    }
}
