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

import org.slf4j.helpers.MessageFormatter;
import org.xml.sax.SAXException;

import songscribe.dom.Attachment;
import songscribe.dom.ElementWrite;
import songscribe.dom.StaffElement;
import songscribe.dom.UserOffset;

/**
 * The refusals of a damaged document. Each states, in the message of its {@link SAXException},
 * what was damaged.
 */
public final class DocumentValidation {

    private DocumentValidation() {}

    public static SAXException corrupt(String format, Object... args) {
        return new SAXException(MessageFormatter.arrayFormat(format, args).getMessage());
    }

    /**
     * A document that gives an element two attachments of one kind is corrupt: the reader
     * refuses it, rather than let the second replace the first.
     */
    public static void attachUnique(StaffElement element, Attachment attachment)
            throws SAXException {
        if (element.findAttachment(attachment.kind()) != null) {
            throw corrupt(
                "Corrupt document: element already carries a {}",
                attachment.getClass().getSimpleName()
            );
        }

        var put = new ElementWrite.PutAttachment(attachment);
        var line = element.getParentLine();

        if (line == null) {
            ElementWrite.writeDetached(element, put);
        } else {
            line.write(element, put);
        }
    }

    /**
     * As {@link #attachUnique(StaffElement, Attachment)}, for a document that states how
     * far the user moved the attachment.
     */
    public static void attachUnique(
        StaffElement element, Attachment attachment, UserOffset offset
    ) throws SAXException {
        attachment.setUserOffset(offset);
        attachUnique(element, attachment);
    }

    static void requireIndexInRange(int start, int end, int elementCount, String kind) throws SAXException {
        if (start < 0 || end >= elementCount || start > end) {
            throw corrupt("Corrupt document: {} index out of range: {}, {}", kind, start, end);
        }
    }

    /**
     * For a flag that the writers state only when it is set, and always as {@code true}: any
     * other text is a damaged value, not a flag that is off.
     */
    public static void requireTrue(String tag, String raw) throws SAXException {
        if (!"true".equals(raw)) {
            throw corrupt("Corrupt document: malformed {} value: '{}'", tag, raw);
        }
    }

    public static int parseIntOrThrow(String tag, String raw) throws SAXException {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw corrupt("Corrupt document: malformed {} value: '{}'", tag, raw);
        }
    }

    /**
     * Refuses a value that is no finite number as malformed, though its text parses: {@code NaN}
     * and {@code Infinity}.
     */
    public static double parseDoubleOrThrow(String tag, String raw) throws SAXException {
        double value;

        try {
            value = Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            throw corrupt("Corrupt document: malformed {} value: '{}'", tag, raw);
        }

        return requireFinite(tag, value);
    }

    public static double requireFinite(String tag, double value) throws SAXException {
        if (!Double.isFinite(value)) {
            throw corrupt("Corrupt document: {} value is not a finite number: {}", tag, value);
        }

        return value;
    }
}
