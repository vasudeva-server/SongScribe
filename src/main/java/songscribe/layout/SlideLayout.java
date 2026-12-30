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

import java.awt.geom.Area;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Point2D;
import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.stream.DoubleStream;

import org.jspecify.annotations.Nullable;

import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.shape.UnitVector;
import songscribe.shape.WaveRow;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;

/**
 * Where the drawn {@link Slide} of a note stands, in layout space.
 */
public sealed interface SlideLayout {

    /**
     * @param columns   the placed columns of a line
     * @param noteIndex the index, in that line, of a note
     * @return null when the note has no slide, when not one wave of its glissando fits, or when its
     *     glissando leads to no note
     */
    static @Nullable SlideLayout of(LineColumns columns, int noteIndex) {
        var line = columns.line();

        return switch (line.noteAt(noteIndex).getSlide()) {
            case null -> null;
            case FALL -> Fall.after(SlideNote.at(columns, noteIndex));
            case GLISSANDO -> line.glissandoTargetAt(noteIndex) == null
                ? null
                : SlideNote.at(columns, noteIndex).glissandoTo(SlideNote.at(columns, noteIndex + 1));
        };
    }

    /**
     * What a slide needs to know about its note, in layout space: where it attaches, and what it stays
     * clear of.
     *
     * @param inkExtent   the ink that a slide keeps its gap from. It never includes the ledger lines
     * @param centerYSs   the Y of the center of the notehead
     * @param ledgerLines as drawn
     */
    record SlideNote(Footprint inkExtent, double centerYSs, List<DrawnLedgerLine> ledgerLines) {

        /** The ink is the accidental, the notehead and the dots, and not the flag. */
        public static SlideNote of(NoteElement note, double elementXSs, Beaming beaming) {
            return withInk(note, elementXSs, Footprint.spanning(
                elementXSs + NoteGeometry.inkLeftSs(note),
                elementXSs + DotGeometry.dotsRightExtentSs(note, beaming)));
        }

        /** @param inkExtent measured from the same origin as {@code elementXSs} */
        static SlideNote withInk(NoteElement note, double elementXSs, Footprint inkExtent) {
            var centerYSs = note.getStaffPosition().toSs();
            var noteOriginSs = new Point2D.Double(elementXSs, centerYSs);

            return new SlideNote(
                inkExtent,
                centerYSs,
                NoteGeometry.ledgerLinesSs(note).stream()
                    .map(ledgerLine -> ledgerLine.placedAt(noteOriginSs))
                    .toList());
        }

        /**
         * @param columns   the placed columns of a line
         * @param noteIndex the index, in that line, of a note
         */
        static SlideNote at(LineColumns columns, int noteIndex) {
            var line = columns.line();
            var note = line.noteAt(noteIndex);

            return of(note, columns.require(note).getXSs(), Beaming.of(line, noteIndex));
        }

        /**
         * @return the least space between the ink of this note and the ink of {@code target} that has room
         *     for {@value Glissando#MIN_WAVES_WHEN_SPACED} waves when the two notes are level. Two notes
         *     that are not level can have that room in less.
         */
        public double minInkSpaceToSs(SlideNote target) {
            return gapAfterSs(UnitVector.LEVEL)
                + WaveRow.of(Glissando.MIN_WAVES_WHEN_SPACED).lengthSs()
                + target.gapBeforeSs(UnitVector.LEVEL);
        }

        /**
         * @return the least gap, along a glissando that leaves this note in {@code direction}, between the
         *     ink of this note and a row that stands to the side of every ledger line of this note
         */
        private double gapAfterSs(UnitVector direction) {
            var inkRightXSs = inkExtent.rightXSs();
            var reachesSs = ledgerLines.stream().mapToDouble(ledgerLine -> ledgerLine.rightSs() - inkRightXSs);

            return leastGapSs(reachesSs, WaveRow.overshootsSs(direction).pastStartSs(), direction);
        }

        /** The counterpart of {@link #gapAfterSs} for a glissando that leads to this note. */
        private double gapBeforeSs(UnitVector direction) {
            var inkLeftXSs = inkExtent.xSs();
            var reachesSs = ledgerLines.stream().mapToDouble(ledgerLine -> inkLeftXSs - ledgerLine.leftSs());

            return leastGapSs(reachesSs, WaveRow.overshootsSs(direction).pastEndSs(), direction);
        }

        /**
         * @param reachesSs   how far each ledger line reaches past the ink toward the other note. A value
         *                    is negative where the ink reaches farther, as past an accidental or a dot.
         * @param overshootSs of the row, toward this note
         */
        private static double leastGapSs(DoubleStream reachesSs, double overshootSs, UnitVector direction) {
            return reachesSs
                .map(reachSs -> (reachSs + Glissando.LEDGER_CLEARANCE_SS + overshootSs) / direction.cosine())
                .reduce(Glissando.DRAWN_GAP_SS, Math::max);
        }

        /**
         * @return whether no ledger line of this note is nearer than
         *     {@value Glissando#LEDGER_CLEARANCE_SS} staff spaces to the ink
         */
        private boolean isClearOf(Area rowInk) {
            return ledgerLines.stream().noneMatch(ledgerLine -> {
                var overlap = new Area(ledgerLine.zoneWithinSs(Glissando.LEDGER_CLEARANCE_SS));
                overlap.intersect(rowInk);

                return !overlap.isEmpty();
            });
        }

        /**
         * The attachment points are the right end of this ink, at this {@code centerYSs}, and the left
         * end of the ink of {@code target}, at its {@code centerYSs}.
         *
         * @param target the note that the glissando leads to. It can stand to the left of this one
         * @return null when the ink of {@code target} does not start to the right of the end of this ink,
         *     so that a row never runs backward over the heads, and when not one wave fits
         * @invariant the row lies on the straight line between the attachment points, and leaves at least
         *     {@value Glissando#DRAWN_GAP_SS} staff spaces at each of them
         * @invariant the waves are never stretched or squeezed
         * @invariant no ink of the row is nearer than {@value Glissando#LEDGER_CLEARANCE_SS} staff spaces
         *     to a ledger line of either note, as the line is drawn, with its round ends. A row at exactly
         *     that distance is clear
         * @invariant where a row that keeps only {@value Glissando#DRAWN_GAP_SS} staff spaces at each end
         *     is that clear of the ledger lines of both notes, the row is that one: it holds as many waves
         *     as fit, and its two gaps are equal
         * @invariant otherwise, the least gap grows at each note whose ledger lines that row is too near,
         *     until the ink of the row starts {@value Glissando#LEDGER_CLEARANCE_SS} staff spaces to the
         *     side of their ends. The least gap at the other note stays {@value Glissando#DRAWN_GAP_SS},
         *     unless the row is then too near the ledger lines of that note: then both grow. The row holds
         *     as many waves as fit in what is left between the two least gaps, centered there
         * @invariant the row holds at least {@value Glissando#MIN_WAVES_WHEN_SPACED} waves when the space
         *     between the two inks is at least {@link #minInkSpaceToSs}
         */
        public @Nullable Glissando glissandoTo(SlideNote target) {
            var start = new Point2D.Double(inkExtent.rightXSs(), centerYSs);
            var end = new Point2D.Double(target.inkExtent.xSs(), target.centerYSs);

            if (end.x <= start.x) {
                return null;
            }

            var direction = UnitVector.along(new Line2D.Double(start, end));
            var attachmentLine = new Glissando.AttachmentLine(start, direction, start.distance(end));
            var closestRow = attachmentLine.longestRowBetween(
                new Glissando.EndGaps(Glissando.DRAWN_GAP_SS, Glissando.DRAWN_GAP_SS));

            if (closestRow == null || ledgerLines.isEmpty() && target.ledgerLines.isEmpty()) {
                return closestRow;
            }

            var closestInk = new Area(closestRow.inkOutlineSs());
            var clearOfThis = isClearOf(closestInk);
            var clearOfTarget = target.isClearOf(closestInk);

            if (clearOfThis && clearOfTarget) {
                return closestRow;
            }

            var grownGaps = new Glissando.EndGaps(gapAfterSs(direction), target.gapBeforeSs(direction));
            var movedRow = attachmentLine.longestRowBetween(new Glissando.EndGaps(
                clearOfThis ? Glissando.DRAWN_GAP_SS : grownGaps.sourceSs(),
                clearOfTarget ? Glissando.DRAWN_GAP_SS : grownGaps.targetSs()));

            if (movedRow == null || !clearOfThis && !clearOfTarget) {
                return movedRow;
            }

            // Do not check the note whose gap grew: the row can stand at exactly the clearance there, and
            // rounding would report an overlap.
            var noteWithDrawnGap = clearOfThis ? this : target;

            return noteWithDrawnGap.isClearOf(new Area(movedRow.inkOutlineSs()))
                ? movedRow
                : attachmentLine.longestRowBetween(grownGaps);
        }
    }

    /**
     * The drawn row of waves of a {@link Slide#GLISSANDO}. It holds at least one wave.
     */
    final class Glissando implements SlideLayout {

        /** The least gap between the row and the ink of each note, along the row. */
        public static final double DRAWN_GAP_SS = 0.3;

        /** The least distance between the ink of the row and a ledger line. */
        public static final double LEDGER_CLEARANCE_SS = 0.13;

        /** How many waves have room between two notes that stand as close as the spacing allows. */
        public static final int MIN_WAVES_WHEN_SPACED = 2;

        /** The least gaps, along the row, at the note that a glissando leaves and at the one it leads to. */
        private record EndGaps(double sourceSs, double targetSs) {}

        /** The straight line from the first attachment point to the second. */
        private record AttachmentLine(Point2D.Double start, UnitVector direction, double lengthSs) {

            /** @return null when not one wave fits between the gaps */
            @Nullable Glissando longestRowBetween(EndGaps gaps) {
                var roomSs = lengthSs - gaps.sourceSs() - gaps.targetSs();
                var row = WaveRow.longestIn(roomSs);

                if (row == null) {
                    return null;
                }

                var rowStartSs = gaps.sourceSs() + (roomSs - row.lengthSs()) / 2;

                return new Glissando(direction.pointFrom(start, rowStartSs), direction, row);
            }
        }

        private final Point2D.Double start;
        private final UnitVector direction;
        private final WaveRow row;

        private Glissando(Point2D.Double start, UnitVector direction, WaveRow row) {
            this.start = start;
            this.direction = direction;
            this.row = row;
        }

        /**
         * @return the outline of the waves in layout space. The waves overlap, so a shape made from it must
         *     keep its winding rule, {@link Path2D#WIND_NON_ZERO}
         */
        public Path2D.Double inkOutlineSs() {
            return row.outlineSs(start, direction);
        }

        /**
         * @param halfWidthSs how far the strip reaches to each side of the middle of the row,
         *                    perpendicular to it
         * @return a strip as long as the ink of the row
         */
        public Path2D.Double stripSs(double halfWidthSs) {
            var end = direction.pointFrom(start, row.lengthSs());

            // Perpendicular to the row, scaled to half the strip width.
            var offsetXSs = -direction.sine() * halfWidthSs;
            var offsetYSs = direction.cosine() * halfWidthSs;

            var strip = new Path2D.Double();
            strip.moveTo(start.x + offsetXSs, start.y + offsetYSs);
            strip.lineTo(end.x + offsetXSs, end.y + offsetYSs);
            strip.lineTo(end.x - offsetXSs, end.y - offsetYSs);
            strip.lineTo(start.x - offsetXSs, start.y - offsetYSs);
            strip.closePath();

            return strip;
        }
    }

    /** The drawn glyph of a {@link Slide#FALL}, by its glyph origin. */
    record Fall(double originXSs, double originYSs) implements SlideLayout {

        public static final SMuFLGlyph GLYPH = SMuFLGlyph.BRASS_FALL_LIP_SHORT;

        private static final double GAP_SS = 0.4;

        public static Fall after(SlideNote note) {
            return new Fall(note.inkExtent().rightXSs() + GAP_SS, note.centerYSs());
        }

        /** The room that a fall needs to the right of the ink of its note. */
        public static double reservedWidthSs() {
            return GAP_SS + SMuFLMetadata.bboxSs(GLYPH).rightSs();
        }

        public Rectangle2D.Double inkRectSs() {
            return SMuFLMetadata.bboxSs(GLYPH)
                .translateXSs(originXSs)
                .translateYSs(originYSs)
                .toRectangle();
        }
    }
}
