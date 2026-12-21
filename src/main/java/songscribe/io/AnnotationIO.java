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

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.dom.Annotation;
import songscribe.dom.Direction;

public final class AnnotationIO {

    // version 1.1
    static final String XML_ANNOTATION = "annotation";
    static final String XML_NAME = "name";
    static final String XML_ALIGNMENT = "alignment";

    /**
     * File-format numbers: changing one changes what existing documents mean.
     */
    private static final float LEGACY_LEFT = 0.0f;
    private static final float LEGACY_CENTER = 0.5f;
    private static final float LEGACY_RIGHT = 1.0f;

    // version 2.5 (annotation-placement-refactor)
    static final String XML_PLACEMENT = "placement";

    private static final String LEGACY_ABOVE = "ABOVE";
    private static final String LEGACY_BELOW = "BELOW";

    private AnnotationIO() {}

    /**
     * @return {@code null} when the text is not a number or names no alignment, which leaves
     *         {@link Annotation}'s default in place
     */
    private static Annotation.@Nullable Alignment alignmentFor(String text) {
        float number;

        try {
            number = Float.parseFloat(text);
        } catch (NumberFormatException e) {
            return null;
        }

        if (number == LEGACY_LEFT) {
            return Annotation.Alignment.LEFT;
        }

        if (number == LEGACY_CENTER) {
            return Annotation.Alignment.CENTER;
        }

        if (number == LEGACY_RIGHT) {
            return Annotation.Alignment.RIGHT;
        }

        return null;
    }

    /**
     * Reads one {@code <annotation>} element of a legacy document.
     */
    public static class AnnotationReader {

        private static final Logger LOG = LoggerFactory.getLogger(AnnotationReader.class);

        private String text = "";
        private Annotation.@Nullable Alignment alignment = null;
        private @Nullable Direction placement = null;

        private final LeafTagText leaf = new LeafTagText();

        public void startElement11(String qName) {
            if (qName.equals(XML_ANNOTATION)) {
                text = "";
                alignment = null;
                placement = null;
                leaf.reset();
            } else {
                leaf.open(qName);
            }
        }

        /**
         * @param qName a tag inside the annotation; the closing {@code </annotation>} goes to
         *        {@link #finish()} instead
         */
        public void endElement11(String qName) {
            leaf.close(qName, (tag, str) -> {
                switch (tag) {
                    case XML_NAME -> text = str;
                    case XML_ALIGNMENT -> {
                        alignment = alignmentFor(str);

                        if (alignment == null) {
                            LOG.warn("Corrupt document: malformed alignment: '{}', using default", str);
                        }
                    }
                    case XML_PLACEMENT -> {
                        placement = switch (str) {
                            case LEGACY_ABOVE -> Direction.UP;
                            case LEGACY_BELOW -> Direction.DOWN;
                            default -> {
                                LOG.warn("Corrupt document: malformed placement: '{}', using default", str);
                                yield null;
                            }
                        };
                    }
                }
            });
        }

        /**
         * An alignment or a placement that names none reads as {@link Annotation#DEFAULT_ALIGNMENT}
         * or {@link Annotation#DEFAULT_PLACEMENT}.
         *
         * @return the annotation that the closing {@code </annotation>} completes, or {@code null}
         *         when it has no text; such an annotation is not attached, and is dropped without
         *         a report: nothing the user can see is lost
         */
        @Nullable
        public Annotation finish() {
            // Only what the document actually carried is applied; the rest takes Annotation's own
            // defaults rather than a second copy of them here.
            var readAlignment = alignment == null ? Annotation.DEFAULT_ALIGNMENT : alignment;
            var readPlacement = placement == null ? Annotation.DEFAULT_PLACEMENT : placement;

            var annotation = Annotation.from(text, readAlignment, readPlacement);

            if (annotation == null) {
                LOG.warn("Corrupt document: annotation with no text, dropping it");
            }

            return annotation;
        }

        public void characters(char[] ch, int start, int length) {
            leaf.append(ch, start, length);
        }
    }
}
