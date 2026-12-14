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

package songscribe.io;

import java.io.File;
import java.io.IOException;
import java.io.PrintWriter;
import java.io.StringWriter;
import java.nio.charset.StandardCharsets;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

import songscribe.dom.Song;
import songscribe.io.musicxml.MusicXmlWriter;

/**
 * Writes a {@link Song} to disk without requiring a {@code ScoreView}.
 */
public final class SongFileWriter {

    private SongFileWriter() {}

    /**
     * Saves {@code song} as MusicXML, so that a save that fails does not cost the user the file
     * that was there.
     *
     * <p>The one exception is a folder that refuses a new file: there, a write that fails after it
     * starts can leave {@code file} cut off.
     *
     * @param file the file to write, which need not exist; a symbolic link stands for the file that
     *             it points to
     * @throws IOException when the song cannot be written as MusicXML, {@code file} is read-only, or
     *                     the write fails
     * @effects {@code file} holds the whole song, and nothing else
     * @effects a file that was there keeps its permissions, and a symbolic link to it stays a link
     * @effects when this throws, {@code file} holds what it held before, or does not exist if it did
     *          not
     */
    public static void write(Song song, File file) throws IOException {
        var content = musicXml(song).getBytes(StandardCharsets.UTF_8);
        var path = file.toPath();

        if (Files.exists(path)) {
            var target = path.toRealPath();

            // A move over the file needs only the permission to change its folder.
            if (!Files.isWritable(target)) {
                throw new AccessDeniedException(target.toString());
            }

            replace(target, content);
        } else if (Files.isSymbolicLink(path)) {
            // toRealPath refuses a link that points to no file, and a move over the link would replace it.
            replace(path.toAbsolutePath().resolveSibling(Files.readSymbolicLink(path)), content);
        } else {
            replace(path.toAbsolutePath(), content);
        }
    }

    private static String musicXml(Song song) throws IOException {
        var text = new StringWriter();

        try {
            MusicXmlWriter.writeSong(song, new PrintWriter(text));
        } catch (RuntimeException e) {
            throw new IOException("The song cannot be written as MusicXML", e);
        }

        return text.toString();
    }

    private static void replace(Path target, byte[] content) throws IOException {
        var temporary = target.resolveSibling('.' + target.getFileName().toString() + '.' + UUID.randomUUID());

        try {
            Files.createFile(temporary);
        } catch (IOException e) {
            // A full disk can refuse the new file too, and a write over the target would then cut
            // the target off.
            if (Files.getFileStore(target.getParent()).getUsableSpace() < content.length) {
                throw e;
            }

            Files.write(target, content);
            return;
        }

        try {
            if (Files.exists(target)) {
                Files.copy(
                    target, temporary, StandardCopyOption.REPLACE_EXISTING, StandardCopyOption.COPY_ATTRIBUTES);
            }

            Files.write(temporary, content);
            Files.move(temporary, target, StandardCopyOption.ATOMIC_MOVE);
        } finally {
            Files.deleteIfExists(temporary);
        }
    }
}
