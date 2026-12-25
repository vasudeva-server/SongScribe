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

import org.jspecify.annotations.Nullable;

import songscribe.dom.KeySignatureExtent;
import songscribe.dom.Line;
import songscribe.dom.LineRest;
import songscribe.dom.StaffElement;
import songscribe.engraving.BarStroke;
import songscribe.engraving.EngravingConstants;

/**
 * The cautionary key signature at the end of a line — the warning that the next line begins in a
 * different key. For a line that holds an element, take it from
 * {@link HorizontalSpacingCalculator.LineSolution#cautionary}, because a second derivation can let the
 * drawn signature disagree with the reserved room and the hit target without any error.
 *
 * <p>A cautionary is a barline followed by a run of accidentals, which is never empty. The cautionary
 * draws the barline only when the line does not already end in a barline or a repeat. Padding either
 * side of the accidentals is {@link EngravingConstants#KEY_SIGNATURE_PADDING_SS}.
 *
 * <p>It is no part of the song and is written to no file.
 */
public abstract sealed class CautionaryKeySignature {

    private final KeySignatureExtent extent;

    private CautionaryKeySignature(KeySignatureExtent extent) {
        this.extent = extent;
    }

    /**
     * A cautionary on a line whose music ends in no barline or repeat, so that it draws its own. On a
     * line that fits, that barline stands at least one line rest right of the music, before the nudges
     * of the notator. On a line that overflows, it stands one line rest right of the music, or farther
     * right where the hyphen or the melisma line that a syllable of the line opens into the next line
     * needs the room.
     */
    public static final class WithOwnBarLine extends CautionaryKeySignature {

        private static final double BAR_LINE_TO_ACCIDENTALS_SS =
            BarStroke.THIN.widthSs() + EngravingConstants.KEY_SIGNATURE_PADDING_SS;

        private final LineRest lineRest;

        private WithOwnBarLine(KeySignatureExtent extent, LineRest lineRest) {
            super(extent);
            this.lineRest = lineRest;
        }

        /** From the left edge of the barline to the staff's right edge, on a line that fits. */
        double barLineToStaffEndSs() {
            return BAR_LINE_TO_ACCIDENTALS_SS + accidentalsToStaffEndSs();
        }

        @Override
        double leadInSs() {
            return lineRest.valueSs() + BAR_LINE_TO_ACCIDENTALS_SS;
        }

        @Override
        double overflowAccidentalsXSs(LineColumns lineColumns) {
            var clearOfMusicXSs = super.overflowAccidentalsXSs(lineColumns);
            var openLyric = LyricPlace.openAtLineEnd(lineColumns.columns());

            if (openLyric == null) {
                return clearOfMusicXSs;
            }

            var barLineClearOfLyricXSs = openLyric.lastColumn().getXSs()
                + openLyric.minDistanceToCautionaryBarLineSs(LyricPlace.PairDistance.OFFSET);

            return Math.max(clearOfMusicXSs, barLineClearOfLyricXSs + BAR_LINE_TO_ACCIDENTALS_SS);
        }

        @Override
        Placement placedAt(double accidentalsXSs, LineEndAnchor anchor) {
            return new Placement.WithBarLine(accidentalsXSs, anchor, this);
        }
    }

    /**
     * A cautionary behind the barline or the repeat that ends the music. On a line that fits, that bar
     * stands with the accidentals at the end of the staff, however far the music ends from it.
     */
    public static final class BehindBarLine extends CautionaryKeySignature {

        private BehindBarLine(KeySignatureExtent extent) {
            super(extent);
        }

        /**
         * @param bar the column of the bar that ends the music
         * @return the X of that column on a line that fits, before the nudge of the notator
         */
        double barXSs(ElementColumn bar, double lineWidthSs) {
            return lineWidthSs - reservationSs() - bar.getRightExtentSs();
        }

        @Override
        double leadInSs() {
            return EngravingConstants.KEY_SIGNATURE_PADDING_SS;
        }

        @Override
        Placement placedAt(double accidentalsXSs, LineEndAnchor anchor) {
            return new Placement.AccidentalsOnly(accidentalsXSs, this);
        }
    }

    /**
     * Where a cautionary's parts are drawn, in the staff-space coordinates of the line.
     * {@link AccidentalsOnly} carries no barline coordinate, so a second barline cannot be painted
     * over the line's own.
     */
    public sealed interface Placement {

        /** The pen position the first accidental is drawn from. */
        double accidentalsXSs();

        CautionaryKeySignature cautionary();

        /** The accidentals drawn, never empty. */
        default KeySignatureExtent extent() {
            return cautionary().extent();
        }

        /** Both edges of the run of accidentals count as inside it. */
        default boolean accidentalsContainXSs(double xSs) {
            var startXSs = accidentalsXSs();

            return xSs >= startXSs && xSs <= startXSs + extent().widthSs();
        }

        /** @param anchor what the barline and the accidentals are positioned from */
        record WithBarLine(double accidentalsXSs, LineEndAnchor anchor, WithOwnBarLine cautionary)
            implements Placement {

            /** The left edge of the barline. */
            public double barLineXSs() {
                return accidentalsXSs - WithOwnBarLine.BAR_LINE_TO_ACCIDENTALS_SS;
            }
        }

        record AccidentalsOnly(double accidentalsXSs, BehindBarLine cautionary) implements Placement {}
    }

    /**
     * @return {@code null} when {@code line} is the song's last line or the next line begins in
     *         the key {@code line} leaves off in
     */
    public static @Nullable CautionaryKeySignature from(Line line) {
        var elementCount = line.elementCount();
        var lastElement = elementCount == 0 ? null : line.getElement(elementCount - 1);

        return from(LineKeys.from(line), lastElement, line.getSong().getLineRest());
    }

    /**
     * @param keys        need not be the keys that the song holds
     * @param lastElement the last element of the line as it is measured, which need not be an element
     *                    that the line holds; {@code null} when the line holds none, which leaves the
     *                    cautionary to draw its own barline
     * @return {@code null} when {@code keys} names no next line, or the next line begins in the key
     *         that this line leaves off in
     */
    public static @Nullable CautionaryKeySignature from(
        LineKeys keys,
        @Nullable StaffElement lastElement,
        LineRest lineRest
    ) {
        var nextRunningKey = keys.nextRunningKey();
        var keyAtEndOfLine = keys.keyAtEndOfLine();

        if (nextRunningKey == null || nextRunningKey == keyAtEndOfLine) {
            return null;
        }

        var extent = new KeySignatureExtent(keyAtEndOfLine, nextRunningKey);

        return lastElement != null && lastElement.getType().isBar()
            ? new BehindBarLine(extent)
            : new WithOwnBarLine(extent, lineRest);
    }

    /** What the cautionary draws, never empty. */
    public KeySignatureExtent extent() {
        return extent;
    }

    /** From the right extent of the music to the first accidental, the barline it may draw included. */
    abstract double leadInSs();

    /** @param anchor what {@code accidentalsXSs} is positioned from */
    abstract Placement placedAt(double accidentalsXSs, LineEndAnchor anchor);

    /**
     * The X of the first accidental on a line that overflows the staff.
     *
     * @param lineColumns at their final X, not empty
     */
    double overflowAccidentalsXSs(LineColumns lineColumns) {
        return lineColumns.contentRightEdgeXSs() + leadInSs();
    }

    /** From the first accidental to the staff's right edge, on a line that fits. */
    final double accidentalsToStaffEndSs() {
        return extent.widthSs() + EngravingConstants.KEY_SIGNATURE_PADDING_SS;
    }

    /**
     * @return the room past the right extent of the line's last column that holds the whole
     *         cautionary on a line that fits, in staff spaces. It is the whole trailing gap of the
     *         line, with no line rest added: a larger gap would leave the signature farther from its
     *         barline than {@link EngravingConstants#KEY_SIGNATURE_PADDING_SS}.
     */
    public double reservationSs() {
        return leadInSs() + accidentalsToStaffEndSs();
    }

    /**
     * On a line that fits the staff, the accidentals end
     * {@link EngravingConstants#KEY_SIGNATURE_PADDING_SS} short of the staff's right edge. On a line
     * that overflows, the whole cautionary stands after the rightmost edge of the line's content and
     * adds to the overflow, so that it is never drawn on top of the music. There, a barline that the
     * cautionary draws also stands far enough right that the hyphen or the melisma line that a syllable
     * of the line opens into the next line keeps its minimum length in front of it.
     *
     * @param columns the columns of the line that this cautionary ends, at their final X; not empty
     *                when {@code staffFit} is {@link StaffFit#OVERFLOWS}
     */
    Placement placeIn(LineColumns columns, StaffFit staffFit) {
        return switch (staffFit) {
            case WITHIN_STAFF -> placedAt(
                columns.line().getSong().getLineWidthSs().value() - accidentalsToStaffEndSs(),
                LineEndAnchor.STAFF);
            case OVERFLOWS -> placedAt(overflowAccidentalsXSs(columns), LineEndAnchor.MUSIC);
        };
    }
}
