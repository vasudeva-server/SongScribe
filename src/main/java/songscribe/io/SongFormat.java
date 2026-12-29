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
import java.util.Arrays;
import java.util.List;
import java.util.Locale;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;

/**
 * A format that SongScribe opens a song from, known by the extension of its file.
 *
 * <p>The constants are in the order the Open dialog lists the formats, the format SongScribe saves
 * first. Reordering them reorders the dialog.
 */
public enum SongFormat {
    MUSICXML("musicxml", "xml"),
    LEGACY("mssw");

    private static final SongFormat SAVE_FORMAT = MUSICXML;

    private final List<String> extensions;

    SongFormat(String... extensions) {
        this.extensions = List.of(extensions);
    }

    /** Lowercase, without the dot. */
    public List<String> extensions() {
        return extensions;
    }

    /** The extensions of all formats, in the order of the constants: lowercase, without the dot. */
    public static List<String> allExtensions() {
        return Arrays.stream(values())
            .flatMap(format -> format.extensions.stream())
            .toList();
    }

    /** The localized name of the format, without its extensions. */
    public String displayName() {
        var key = switch (this) {
            case MUSICXML -> Strings.FILTER_MUSICXML;
            case LEGACY -> Strings.FILTER_SONGSCRIBE;
        };

        return key.get();
    }

    public static SongFormat saveFormat() {
        return SAVE_FORMAT;
    }

    /**
     * @return whether a save writes this format. A song read from a file of another format is
     *     saved to a new file, never over the one it was read from.
     */
    public boolean isSaveFormat() {
        return this == SAVE_FORMAT;
    }

    /** The extension that a saved file gets: lowercase, without the dot. */
    public static String savedExtension() {
        return SAVE_FORMAT.extensions.getFirst();
    }

    /**
     * @return the format of {@code file}, matched case-insensitively by its extension; null for an
     *     extension SongScribe does not open, or none
     */
    public static @Nullable SongFormat of(File file) {
        var extension = extensionOf(file).toLowerCase(Locale.ROOT);

        for (var format : values()) {
            if (format.extensions.contains(extension)) {
                return format;
            }
        }

        return null;
    }

    /** The extension of {@code file} without the dot, in the case the name has, or empty for none. */
    public static String extensionOf(File file) {
        var name = file.getName();
        var start = extensionStart(name);

        return start == name.length() ? "" : name.substring(start + 1);
    }

    public static String nameWithoutExtension(File file) {
        var name = file.getName();

        return name.substring(0, extensionStart(name));
    }

    /**
     * @return the index of the dot that starts the extension of {@code name}, or the length of
     *     {@code name} when it has no extension
     */
    private static int extensionStart(String name) {
        var lastDot = name.lastIndexOf('.');

        return lastDot == -1 ? name.length() : lastDot;
    }

    /**
     * @return {@code file} when it has {@link #savedExtension()}, in any case; otherwise the file
     *     with that extension added after whatever it has
     */
    public static File withSavedExtension(File file) {
        if (extensionOf(file).equalsIgnoreCase(savedExtension())) {
            return file;
        }

        return new File(file.getAbsolutePath() + '.' + savedExtension());
    }
}
