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
 * different key. The layout that reserves room, the renderer and the hit test all read one answer
 * from here; a second derivation would fail silently.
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

    /** A cautionary on a line whose music ends in no barline, so that it draws its own. */
    public static final class WithOwnBarLine extends CautionaryKeySignature {

        private static final double BAR_LINE_TO_ACCIDENTALS_SS =
            BarStroke.THIN.widthSs() + EngravingConstants.KEY_SIGNATURE_PADDING_SS;

        /** Separates the music from the barline. */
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
        Placement placedAt(double accidentalsXSs) {
            return new Placement.WithBarLine(accidentalsXSs, this);
        }
    }

    /** A cautionary behind the barline or the repeat that ends the music. */
    public static final class BehindBarLine extends CautionaryKeySignature {

        private BehindBarLine(KeySignatureExtent extent) {
            super(extent);
        }

        @Override
        double leadInSs() {
            return EngravingConstants.KEY_SIGNATURE_PADDING_SS;
        }

        @Override
        Placement placedAt(double accidentalsXSs) {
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

        record WithBarLine(double accidentalsXSs, WithOwnBarLine cautionary) implements Placement {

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
     * Returns the cautionary a line ending in {@code lastElement} draws under {@code keys}, or
     * {@code null} when it draws none.
     *
     * <p>This is the form a solve of projected keys takes — an edit measured before it is committed
     * ({@link KeyEditFitCalculator}), whose last column need not be the line's last element.
     *
     * @param keys        the keys to read the change off
     * @param lastElement the line's last element, or {@code null} when the line holds none, which
     *                    leaves the cautionary to draw its own barline
     * @return the cautionary, or {@code null} when {@code keys} names no next line or the next line
     *         begins in the key the line leaves off in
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

    abstract Placement placedAt(double accidentalsXSs);

    /** From the first accidental to the staff's right edge, on a line that fits. */
    final double accidentalsToStaffEndSs() {
        return extent.widthSs() + EngravingConstants.KEY_SIGNATURE_PADDING_SS;
    }

    /**
     * Returns the span layout keeps clear past the right extent of the line's last column, so that
     * the whole cautionary — the lead-in, the barline it may draw, the accidentals and the trailing
     * padding — fits between that extent and the staff's right edge.
     *
     * <p>This is the whole of the line's trailing gap rather than a floor under it: the lead-in
     * already carries whatever separation the last element is owed, so taking the larger of this
     * and the ordinary line rest would push a narrow cautionary off its padding and leave the
     * signature further from its barline than {@link EngravingConstants#KEY_SIGNATURE_PADDING_SS}.
     *
     * @return the span in staff spaces
     */
    public double reservationSs() {
        return leadInSs() + accidentalsToStaffEndSs();
    }

    /**
     * Returns where this cautionary's parts are drawn.
     *
     * <p>Placement depends on whether the line's content fits the staff:
     * <ul>
     *   <li>On a line that fits, the run is right-aligned to the line width less
     *       {@link EngravingConstants#KEY_SIGNATURE_PADDING_SS}, and the barline sits that same
     *       padding ahead of it. Layout reserved exactly that span, so both clear the music.</li>
     *   <li>On a line that overflows, the margin is already behind the last element and pinning to it
     *       would drop the run on top of the music. The cautionary instead starts one lead-in past the
     *       rightmost element edge and extends the overflow.
     *       {@code LayoutEngine.positionTerminalFlushRight} skips an overflowing line for the same
     *       reason.</li>
     * </ul>
     *
     * @param columns  the columns of the line that this cautionary ends, at their final X
     * @param staffFit how the solve placed those columns
     */
    Placement placeIn(LineColumns columns, StaffFit staffFit) {
        return placedAt(switch (staffFit) {
            case WITHIN_STAFF ->
                columns.line().getSong().getLineWidthSs().value() - accidentalsToStaffEndSs();
            case OVERFLOWS -> columns.contentRightEdgeXSs() + leadInSs();
        });
    }
}
