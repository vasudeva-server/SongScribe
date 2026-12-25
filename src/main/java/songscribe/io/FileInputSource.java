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

import java.io.Closeable;
import java.io.File;
import java.io.IOException;
import java.nio.file.Files;

import com.google.errorprone.annotations.MustBeClosed;
import org.xml.sax.InputSource;

/**
 * The text of a song file, open until it is closed.
 *
 * <p>The file is opened here, not left to the parser, because a parser can report a path that is
 * not there as a parse error, and the user is told of a missing file and of a damaged one
 * differently.
 */
public final class FileInputSource extends InputSource implements Closeable {

    /**
     * A file that does not exist throws {@link java.nio.file.NoSuchFileException}, which callers
     * tell apart from every other failure to read.
     */
    @MustBeClosed
    public FileInputSource(File file) throws IOException {
        super(Files.newInputStream(file.toPath()));

        // A SAXParseException names the document by its system id.
        setSystemId(file.toURI().toString());
    }

    @Override
    public void close() throws IOException {
        getByteStream().close();
    }
}
