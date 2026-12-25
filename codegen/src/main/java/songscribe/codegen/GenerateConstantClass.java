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
import java.util.stream.Collectors;

/** Writes a {@link ConstantClass}. */
final class GenerateConstantClass {

    private static final String CONSTANTS_PLACEHOLDER = "{{CONSTANTS}}";

    private GenerateConstantClass() {}

    /** @param args the {@link ConstantClass}, its properties file, its template, and the file to write */
    public static void main(String[] args) throws IOException {
        var constantClass = ConstantClass.valueOf(args[0]);
        var propertiesFile = Path.of(args[1]);
        var template = Files.readString(Path.of(args[2]));
        var output = Path.of(args[3]);

        var constants = constantClass.declarations(propertiesFile).values().stream()
            .map(declaration -> "    " + declaration)
            .collect(Collectors.joining("\n"));

        Files.createDirectories(output.getParent());
        Files.writeString(output, template.replace(CONSTANTS_PLACEHOLDER, constants));
    }
}
