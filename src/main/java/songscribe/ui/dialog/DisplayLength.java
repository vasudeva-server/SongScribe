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
package songscribe.ui.dialog;

import java.math.BigDecimal;
import java.math.RoundingMode;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.DocumentScale;
import songscribe.dom.Ss;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.LocalizedMessage;
import songscribe.ui.component.LengthText;
import songscribe.util.LengthUnit;
import songscribe.util.UnitSymbol;

/**
 * Lengths as the user reads and types them, in one unit.
 */
public final class DisplayLength {

    private static final int DECIMAL_PLACES = 2;

    private static final double STEPS_PER_UNIT = Math.pow(10, DECIMAL_PLACES);

    private final LengthUnit unit;

    DisplayLength(LengthUnit unit) {
        this.unit = unit;
    }

    /** In the unit that the user chose in the preferences. */
    public static DisplayLength ofPreference() {
        return new DisplayLength(Prefs.get(PrefsKey.UNITS));
    }

    /**
     * @return the length in the unit, not rounded
     */
    double inUnit(Ss length) {
        return unit.fromInches(DocumentScale.ssToInches(length));
    }

    /**
     * @return the number to show for a least length: the smallest one with two decimal places that,
     *     when the user types it, is at least {@code least}
     */
    double limitInUnit(Ss least) {
        // Do not round up inUnit(least): the rounding of the conversion would turn 0.25 into 0.26.
        var steps = Math.floor(inUnit(least) * STEPS_PER_UNIT) - 1;

        while (!lengthOf(steps / STEPS_PER_UNIT).isAtLeast(least)) {
            steps++;
        }

        return steps / STEPS_PER_UNIT;
    }

    /**
     * @return the text of the length in a text field: the nearest number with two decimal places, where a
     *     half rounds up, with a period, no zero at the end of the decimal places, and the symbol of the
     *     unit
     */
    String format(Ss length) {
        var number = BigDecimal.valueOf(inUnit(length))
            .setScale(DECIMAL_PLACES, RoundingMode.HALF_UP)
            .stripTrailingZeros()
            .toPlainString();

        return number + ' ' + UnitSymbol.of(unit).text();
    }

    String unitName() {
        return switch (unit) {
            case INCHES -> Strings.DIALOG_PAGE_SETUP_UNIT_INCHES.get();
            case CENTIMETERS -> Strings.DIALOG_PAGE_SETUP_UNIT_CENTIMETERS.get();
        };
    }

    /**
     * @param text a number with no unit is a length in the unit of this
     * @return the length, which is finite, or {@code null} for a text that is no {@link LengthText}, and
     *     for a number that is not finite as a {@code double}
     */
    @Nullable Ss parse(String text) {
        var typed = LengthText.of(text);

        if (typed == null) {
            return null;
        }

        var length = DocumentScale.inchesToSs(typed.inches(unit));

        return Double.isFinite(length.value()) ? length : null;
    }

    /**
     * @param key takes the number of {@link #limitInUnit} and the name of the unit
     */
    LocalizedMessage limitMessage(Strings.BinaryKey<Number, String> key, Ss least) {
        return LocalizedMessage.of(key, limitInUnit(least), unitName());
    }

    private Ss lengthOf(double number) {
        return DocumentScale.inchesToSs(unit.toInches(number));
    }
}
