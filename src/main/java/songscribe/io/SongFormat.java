/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/
package songscribe.io;

import java.io.File;
import java.util.List;

import org.jspecify.annotations.Nullable;

import songscribe.FileExtensions;
import songscribe.util.FileUtils;

/**
 * A format that SongScribe opens a song from, known by the extension of its file.
 *
 * <p>The constants are in the order the Open dialog lists the formats, the format SongScribe saves
 * first. Reordering them reorders the dialog.
 */
public enum SongFormat {
    MUSICXML(FileExtensions.MUSICXML, FileExtensions.XML),
    LEGACY(FileExtensions.SONGWRITER);

    private final List<String> extensions;

    SongFormat(String... extensions) {
        this.extensions = List.of(extensions);
    }

    /** Lowercase, without the dot. */
    public List<String> extensions() {
        return extensions;
    }

    /**
     * @return whether a save writes this format. A song read from a file of another format is
     *     saved to a new file, never over the one it was read from.
     */
    public boolean isSaveFormat() {
        return this == MUSICXML;
    }

    /**
     * @return the format of {@code file}, matched case-insensitively by its extension; null for an
     *     extension SongScribe does not open, or none
     */
    public static @Nullable SongFormat of(File file) {
        for (var format : values()) {
            if (FileUtils.hasExtension(file, format.extensions.toArray(String[]::new))) {
                return format;
            }
        }

        return null;
    }
}
