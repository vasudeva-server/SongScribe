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

import org.slf4j.Logger;
import org.slf4j.helpers.MessageFormatter;
import org.xml.sax.SAXException;

import songscribe.dom.Attachment;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.dom.TempoMap;

public final class DocumentValidation {

    private DocumentValidation() {}

    /**
     * Public because {@code songscribe.io.musicxml} reports the same failures with its own logger.
     */
    public static SAXException corrupt(Logger log, String format, Object... args) {
        var message = MessageFormatter.arrayFormat(format, args).getMessage();
        log.error(message);
        return new SAXException(message);
    }

    /**
     * A document that gives an element two attachments of one kind is corrupt: the reader
     * refuses it, rather than let the second replace the first.
     */
    public static void attachUnique(Logger log, StaffElement element, Attachment attachment)
            throws SAXException {
        if (element.findAttachment(attachment.kind()) != null) {
            throw corrupt(
                log,
                "Corrupt document: element already carries a {}",
                attachment.getClass().getSimpleName()
            );
        }

        element.putAttachment(attachment);
    }

    /**
     * A document whose beat changes take the speed out of range is corrupt: the reader refuses it.
     * Call it once the song is fully built.
     */
    public static void requireSpeedsInRange(Logger log, Song song) throws SAXException {
        var outOfRange = TempoMap.of(song).firstOutOfRange();

        if (outOfRange != null) {
            throw corrupt(
                log,
                "Corrupt document: the speed leaves its range at line {}, element {}",
                outOfRange.lineIndex(),
                outOfRange.elementIndex()
            );
        }
    }

    static void requireIndexInRange(Logger log, int start, int end, int elementCount, String kind) throws SAXException {
        if (start < 0 || end >= elementCount || start > end) {
            throw corrupt(log, "Corrupt document: {} index out of range: {}, {}", kind, start, end);
        }
    }

    public static int parseIntOrThrow(Logger log, String tag, String raw) throws SAXException {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw corrupt(log, "Corrupt document: malformed {} value: '{}'", tag, raw);
        }
    }

    static float parseFloatOrThrow(Logger log, String tag, String raw) throws SAXException {
        try {
            return Float.parseFloat(raw);
        } catch (NumberFormatException e) {
            throw corrupt(log, "Corrupt document: malformed {} value: '{}'", tag, raw);
        }
    }

    public static double parseDoubleOrThrow(Logger log, String tag, String raw) throws SAXException {
        try {
            return Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            throw corrupt(log, "Corrupt document: malformed {} value: '{}'", tag, raw);
        }
    }
}
