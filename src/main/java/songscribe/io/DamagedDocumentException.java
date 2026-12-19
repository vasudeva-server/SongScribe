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

import org.xml.sax.SAXException;

/**
 * Thrown when a document is damaged: it is not well formed, holds a value damaged beyond
 * reading, or states, in valid syntax, something SongScribe cannot hold or never writes.
 *
 * <p>The message states what was damaged, for the log; the user is told only that the file
 * cannot be opened.
 */
public final class DamagedDocumentException extends SAXException {

    private static final String MESSAGE_PREFIX = "Corrupt document: ";

    /**
     * @param detail names what was damaged; the message begins with the "Corrupt document"
     *               prefix, which the caller must not repeat
     */
    public DamagedDocumentException(String detail) {
        super(MESSAGE_PREFIX + detail);
    }

    /**
     * @param detail names what was damaged, as for {@link #DamagedDocumentException(String)}
     */
    public DamagedDocumentException(String detail, Exception cause) {
        super(MESSAGE_PREFIX + detail, cause);
    }
}
