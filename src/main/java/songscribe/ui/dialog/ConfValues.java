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
package songscribe.ui.dialog;

import java.io.BufferedReader;
import java.io.IOException;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

import songscribe.error.RuntimeError;

/**
 * The value lists that ship with the application as {@code /conf} resources, one value per line.
 */
final class ConfValues {

    private ConfValues() {}

    /**
     * Returns the values of the resource {@code fileName} under
     * {@value OtherValueComboBox#CONF_RESOURCE_PREFIX}: each non-blank line, in file order. A
     * blank line is skipped.
     *
     * @throws RuntimeException via {@link RuntimeError#missingResource}, exiting the application,
     *                          when the resource is absent or unreadable — a damaged installation
     */
    static List<String> read(String fileName) {
        var resource = OtherValueComboBox.CONF_RESOURCE_PREFIX + fileName;
        var inputStream = ConfValues.class.getResourceAsStream(resource);

        if (inputStream == null) {
            throw RuntimeError.missingResource("Conf values resource not found: " + resource);
        }

        var values = new ArrayList<String>();

        try (
            var reader = new BufferedReader(
                new InputStreamReader(inputStream, StandardCharsets.UTF_8)
            )
        ) {
            var line = reader.readLine();

            while (line != null) {
                if (!line.isBlank()) {
                    values.add(line);
                }

                line = reader.readLine();
            }
        } catch (IOException e) {
            throw RuntimeError.missingResource("Could not read conf values from " + resource, e);
        }

        return List.copyOf(values);
    }
}
