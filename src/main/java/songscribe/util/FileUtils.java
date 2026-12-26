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

package songscribe.util;

import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.FileSystemLoopException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.HashSet;
import java.util.UUID;

/** Writes that keep the old content of a file when they fail, where its folder allows a new file. */
public final class FileUtils {

    private FileUtils() {}

    /**
     * @param file the file to write, which need not exist; a symbolic link stands for the file that
     *             it points to
     * @throws IOException when {@code file} is read-only, or the write fails
     * @effects {@code file} holds {@code content}, and nothing else
     * @effects a file that was there keeps its permissions, and a symbolic link to it stays a link
     * @effects when this throws, {@code file} holds what it held before, or does not exist if it did
     *          not; the one exception is a folder that refuses a new file, where a write that fails
     *          after it starts can leave {@code file} cut off
     * @effects whether this returns or throws, the folder of {@code file} holds no file that this
     *          created other than {@code file}; the one exception is a temporary file that could not
     *          be deleted after a failure, whose failure to delete is attached to the thrown
     *          exception as a suppressed exception
     */
    public static void replaceContent(Path file, byte[] content) throws IOException {
        var target = endOfLinks(file.toAbsolutePath());

        // A move over the file needs only the permission to change its folder.
        if (Files.exists(target) && !Files.isWritable(target)) {
            throw new AccessDeniedException(target.toString());
        }

        replaceTarget(target, content);
    }

    /**
     * @param path an absolute path
     * @throws FileSystemLoopException when the links from {@code path} form a circle
     */
    // toRealPath cannot do this: it refuses a chain of links that ends at no file.
    private static Path endOfLinks(Path path) throws IOException {
        var visited = new HashSet<Path>();
        var end = path;

        while (Files.isSymbolicLink(end)) {
            var folder = end.resolveSibling("");

            // A relative target such as "sub/../a" lengthens the path at each turn of a circle, so the
            // same link is recognized only by the real path of its folder.
            if (!visited.add(folder.toRealPath().resolve(end.getFileName()))) {
                throw new FileSystemLoopException(path.toString());
            }

            end = end.resolveSibling(Files.readSymbolicLink(end));
        }

        return end;
    }

    /** @param target an absolute path, and not a symbolic link, which the move would replace */
    private static void replaceTarget(Path target, byte[] content) throws IOException {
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
        } catch (IOException | RuntimeException | Error failure) {
            try {
                Files.deleteIfExists(temporary);
            } catch (IOException deleteFailure) {
                failure.addSuppressed(deleteFailure);
            }

            throw failure;
        }
    }
}
