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

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.slf4j.helpers.MessageFormatter;

import songscribe.dom.Annotation;
import songscribe.dom.Attachment;
import songscribe.dom.Direction;
import songscribe.dom.ElementWrite;
import songscribe.dom.StaffElement;
import songscribe.dom.StaffElementRun.ElementRange;

/**
 * The refusals of a damaged document. Each states, in the message of its
 * {@link DamagedDocumentException}, what was damaged.
 */
public final class DocumentValidation {

    private static final Logger LOG = LoggerFactory.getLogger(DocumentValidation.class);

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
     *
     * @return the write that puts {@code attachment} on {@code element}
     */
    public static ElementWrite.PutAttachment uniqueAttachment(StaffElement element, Attachment attachment)
            throws DamagedDocumentException {
        if (element.findAttachment(attachment.kind()) != null) {
            throw corrupt(
                "element already carries a {}",
                attachment.getClass().getSimpleName()
            );
        }

        return new ElementWrite.PutAttachment(attachment);
    }

    /**
     * @param text {@code null} when the document carried no text
     * @return {@code null} when {@code text} is null or {@link Annotation#hasText} is false for
     *     it, which means the document is corrupt; the annotation is dropped, not refused
     */
    public static @Nullable Annotation statedAnnotation(
        @Nullable String text, Annotation.Alignment alignment, Direction placement
    ) {
        if (text == null || !Annotation.hasText(text)) {
            LOG.warn("Corrupt document: annotation with no text, dropping it");
            return null;
        }

        return Annotation.of(text, alignment, placement);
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
