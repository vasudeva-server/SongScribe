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

import java.io.File;
import java.io.IOException;
import java.nio.file.AccessDeniedException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.nio.file.StandardCopyOption;
import java.util.UUID;

public final class FileUtils {

    private FileUtils() {}

    /** The extension without the dot. */
    public static String getExtension(String filePath) {
        var path = Paths.get(filePath);
        var fileName = path.getFileName().toString();
        var lastDot = fileName.lastIndexOf('.');

        if (lastDot == -1) {
            return "";
        }

        return fileName.substring(lastDot + 1);
    }

    public static String getPathWithoutExtension(String path) {
        var lastDot = path.lastIndexOf('.');

        if (lastDot == -1) {
            return path;
        }

        return path.substring(0, lastDot);
    }

    /** Compares case-insensitively; each of {@code extensions} is already lowercase. */
    public static boolean hasExtension(File file, String... extensions) {
        var extension = getExtension(file.getName()).toLowerCase();

        for (var candidate : extensions) {
            if (extension.equals(candidate)) {
                return true;
            }
        }

        return false;
    }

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
        if (Files.exists(file)) {
            var target = file.toRealPath();

            // A move over the file needs only the permission to change its folder.
            if (!Files.isWritable(target)) {
                throw new AccessDeniedException(target.toString());
            }

            replaceTarget(target, content);
        } else if (Files.isSymbolicLink(file)) {
            // toRealPath refuses a link that points to no file, and a move over the link would replace it.
            replaceTarget(file.toAbsolutePath().resolveSibling(Files.readSymbolicLink(file)), content);
        } else {
            replaceTarget(file.toAbsolutePath(), content);
        }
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

    /**
     * A file that already has one of {@code extensions}, in any case, is returned unchanged.
     * Otherwise the first of them is added.
     *
     * @param extensions at least one, each lower case and without a period
     */
    public static File ensureExtension(File file, String... extensions) {
        if (hasExtension(file, extensions)) {
            return file;
        }

        return new File(file.getAbsolutePath() + '.' + extensions[0]);
    }

}
