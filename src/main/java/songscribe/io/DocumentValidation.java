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

import java.util.function.Function;

import org.slf4j.helpers.MessageFormatter;

import songscribe.dom.Attachment;
import songscribe.dom.ElementWrite;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.dom.UserOffset;

/**
 * The refusals of a damaged document. Each states, in the message of its
 * {@link DamagedDocumentException}, what was damaged.
 */
public final class DocumentValidation {

    private DocumentValidation() {}

    /**
     * @param format an SLF4J pattern that names what was damaged, as for
     *               {@link DamagedDocumentException#DamagedDocumentException(String)}
     */
    public static DamagedDocumentException corrupt(String format, Object... args) {
        return new DamagedDocumentException(MessageFormatter.arrayFormat(format, args).getMessage());
    }

    /**
     * A document that gives an element two attachments of one kind is corrupt: the reader
     * refuses it, rather than let the second replace the first.
     */
    public static void attachUnique(StaffElement element, Attachment attachment)
            throws DamagedDocumentException {
        if (element.findAttachment(attachment.kind()) != null) {
            throw corrupt(
                "element already carries a {}",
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
    ) throws DamagedDocumentException {
        attachment.setUserOffset(offset);
        attachUnique(element, attachment);
    }

    /**
     * @param kind names the mark in the refusal
     * @return the range, which ends inside the line
     */
    static ElementRange requireRangeInLine(IndexPair stored, int elementCount, String kind)
            throws DamagedDocumentException {
        if (stored.anchor() < 0 || stored.end() >= elementCount || stored.anchor() > stored.end()) {
            throw corrupt("{} index out of range: {}, {}", kind, stored.anchor(), stored.end());
        }

        return new ElementRange(stored.anchor(), stored.end());
    }

    /**
     * As {@link #requireRangeInLine}, for a mark stored as one position.
     */
    static ElementRange requirePositionInLine(int index, int elementCount, String kind)
            throws DamagedDocumentException {
        requireRangeInLine(new IndexPair(index, index), elementCount, kind);

        return ElementRange.single(index);
    }

    /**
     * For a flag that the writers state only when it is set, and always as {@code true}: any
     * other text is a damaged value, not a flag that is off.
     */
    public static void requireTrue(TagName tag, String raw) throws DamagedDocumentException {
        if (!"true".equals(raw)) {
            throw corrupt("malformed {} value: '{}'", tag, raw);
        }
    }

    public static int parseIntOrThrow(TagName tag, String raw) throws DamagedDocumentException {
        try {
            return Integer.parseInt(raw);
        } catch (NumberFormatException e) {
            throw corrupt("malformed {} value: '{}'", tag, raw);
        }
    }

    /**
     * Refuses a value that is no finite number as malformed, though its text parses: {@code NaN}
     * and {@code Infinity}.
     */
    public static double parseDoubleOrThrow(TagName tag, String raw) throws DamagedDocumentException {
        double value;

        try {
            value = Double.parseDouble(raw);
        } catch (NumberFormatException e) {
            throw corrupt("malformed {} value: '{}'", tag, raw);
        }

        return requireFinite(tag, value);
    }

    /**
     * A value that a document states and that its domain type refuses is damaged.
     *
     * @param domainType the constructor of the domain type, which throws
     *     {@link IllegalArgumentException} for a value it refuses
     */
    public static <V, T> T convert(TagName tag, V stated, Function<? super V, T> domainType)
            throws DamagedDocumentException {
        try {
            return domainType.apply(stated);
        } catch (IllegalArgumentException e) {
            throw corrupt("{} value out of range: {}", tag, stated);
        }
    }

    public static double requireFinite(TagName tag, double value) throws DamagedDocumentException {
        if (!Double.isFinite(value)) {
            throw corrupt("{} value is not a finite number: {}", tag, value);
        }

        return value;
    }
}
