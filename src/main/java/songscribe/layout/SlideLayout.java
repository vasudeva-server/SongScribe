/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.layout;

import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.util.function.IntToDoubleFunction;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * Where the drawn {@link Slide} of a note stands, in layout space.
 */
public sealed interface SlideLayout {

    /**
     * @param noteIndex    the index of a note
     * @param elementXSsAt the X, in layout space, of the element at an index of {@code line}
     * @return null when the note has no slide, or when its glissando is too short to draw or leads to
     *     no note
     */
    static @Nullable SlideLayout of(Line line, int noteIndex, IntToDoubleFunction elementXSsAt) {
        return switch (line.noteAt(noteIndex).getSlide()) {
            case null -> null;
            case FALL -> Fall.after(anchorsAt(line, noteIndex, elementXSsAt));
            case GLISSANDO -> line.glissandoTargetAt(noteIndex) == null
                ? null
                : anchorsAt(line, noteIndex, elementXSsAt)
                    .glissandoTo(anchorsAt(line, noteIndex + 1, elementXSsAt));
        };
    }

    private static NoteAnchors anchorsAt(Line line, int noteIndex, IntToDoubleFunction elementXSsAt) {
        return NoteAnchors.of(
            line.noteAt(noteIndex), elementXSsAt.applyAsDouble(noteIndex), Beaming.of(line, noteIndex));
    }

    /**
     * The points of a note at which a slide attaches, in layout space.
     *
     * @param inkExtent the accidental, the notehead and the dots. It has no ledger lines and no flag,
     *                  because a glissando, pinned at the Y of the notehead center, never meets them
     */
    record NoteAnchors(Footprint inkExtent, double centerYSs) {

        public static NoteAnchors of(NoteElement note, double elementXSs, Beaming beaming) {
            return new NoteAnchors(
                Footprint.spanning(
                    elementXSs + NoteGeometry.inkLeftSs(note),
                    elementXSs + DotGeometry.dotsRightExtentSs(note, beaming)),
                note.getStaffPosition().toSs());
        }

        /**
         * @param target the anchors of the note that the glissando leads to, which stands to the right of this one
         * @return null when the segment would be shorter than {@value Glissando#MIN_DRAWN_LENGTH_SS} staff
         *     spaces. It is never null when the ink of {@code target} starts at least
         *     {@value Glissando#MIN_RESERVATION_SS} staff spaces right of the end of this ink.
         * @invariant the segment lies on the straight line from the right end of this ink, at this
         *     {@code centerYSs}, to the left end of the ink of {@code target}, at its {@code centerYSs},
         *     and stops {@value Glissando#DRAWN_GAP_SS} staff spaces short of each of these two points
         */
        public @Nullable Glissando glissandoTo(NoteAnchors target) {
            return Glissando.between(this, target);
        }
    }

    /**
     * The drawn segment of a {@link Slide#GLISSANDO}. It is never shorter than
     * {@value #MIN_DRAWN_LENGTH_SS} staff spaces.
     */
    final class Glissando implements SlideLayout {

        public static final double DRAWN_GAP_SS = 0.4;

        public static final double MIN_DRAWN_LENGTH_SS = 0.75;

        private static final double RESERVED_LENGTH_SS = 1.0;

        /** The least space between the ink of two notes that a glissando connects. */
        public static final double MIN_RESERVATION_SS = RESERVED_LENGTH_SS + 2 * DRAWN_GAP_SS;

        private final double startXSs;
        private final double startYSs;
        private final double endXSs;
        private final double endYSs;

        private Glissando(double startXSs, double startYSs, double endXSs, double endYSs) {
            this.startXSs = startXSs;
            this.startYSs = startYSs;
            this.endXSs = endXSs;
            this.endYSs = endYSs;
        }

        private static @Nullable Glissando between(NoteAnchors source, NoteAnchors target) {
            var attachStartXSs = source.inkExtent().rightXSs();
            var attachStartYSs = source.centerYSs();
            var attachEndXSs = target.inkExtent().xSs();
            var attachEndYSs = target.centerYSs();

            var deltaXSs = attachEndXSs - attachStartXSs;
            var deltaYSs = attachEndYSs - attachStartYSs;
            var attachLengthSs = Math.hypot(deltaXSs, deltaYSs);

            if (attachLengthSs - 2 * DRAWN_GAP_SS < MIN_DRAWN_LENGTH_SS) {
                return null;
            }

            var gapXSs = deltaXSs / attachLengthSs * DRAWN_GAP_SS;
            var gapYSs = deltaYSs / attachLengthSs * DRAWN_GAP_SS;

            return new Glissando(
                attachStartXSs + gapXSs,
                attachStartYSs + gapYSs,
                attachEndXSs - gapXSs,
                attachEndYSs - gapYSs);
        }

        public double startXSs() {
            return startXSs;
        }

        public double startYSs() {
            return startYSs;
        }

        public double endXSs() {
            return endXSs;
        }

        public double endYSs() {
            return endYSs;
        }

        /**
         * @param halfWidthSs how far the strip reaches to each side of the segment, perpendicular to it
         */
        public Path2D.Double stripSs(double halfWidthSs) {
            var lengthSs = Math.hypot(endXSs - startXSs, endYSs - startYSs);

            // Perpendicular to the segment, scaled to half the strip width.
            var offsetXSs = -(endYSs - startYSs) / lengthSs * halfWidthSs;
            var offsetYSs = (endXSs - startXSs) / lengthSs * halfWidthSs;

            var strip = new Path2D.Double();
            strip.moveTo(startXSs + offsetXSs, startYSs + offsetYSs);
            strip.lineTo(endXSs + offsetXSs, endYSs + offsetYSs);
            strip.lineTo(endXSs - offsetXSs, endYSs - offsetYSs);
            strip.lineTo(startXSs - offsetXSs, startYSs - offsetYSs);
            strip.closePath();

            return strip;
        }
    }

    /** The drawn glyph of a {@link Slide#FALL}, by its glyph origin. */
    record Fall(double originXSs, double originYSs) implements SlideLayout {

        public static final SMuFLGlyph GLYPH = SMuFLGlyph.BRASS_FALL_LIP_SHORT;

        private static final double GAP_SS = 0.4;

        public static Fall after(NoteAnchors note) {
            return new Fall(note.inkExtent().rightXSs() + GAP_SS, note.centerYSs());
        }

        /** The room that a fall needs to the right of the ink of its note. */
        public static double reservedWidthSs() {
            return GAP_SS + SMuFLMetadata.bboxSs(GLYPH).rightSs();
        }

        public Rectangle2D.Double inkBoundsSs() {
            var bbox = SMuFLMetadata.bboxSs(GLYPH);

            return new Rectangle2D.Double(
                originXSs + bbox.leftSs(),
                originYSs + bbox.topSs(),
                bbox.widthSs(),
                bbox.heightSs()
            );
        }
    }
}
