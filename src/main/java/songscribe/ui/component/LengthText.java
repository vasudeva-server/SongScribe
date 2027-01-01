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
package songscribe.ui.component;

import java.util.Arrays;
import java.util.regex.Pattern;

import org.jspecify.annotations.Nullable;

import songscribe.util.LengthUnit;
import songscribe.util.UnitSymbol;

/**
 * A length as the user types it: a decimal number, then optionally a {@link UnitSymbol}, with at most
 * one space between them. The number has the digits 0 to 9, with at most one separator, a period or a
 * comma, and needs no digit before the separator.
 *
 * @param number can be infinite, when the text has very many digits
 * @param symbol {@code null} when the text states no unit
 */
public record LengthText(double number, @Nullable UnitSymbol symbol) {

    private static final Pattern PARTS = Pattern.compile("(?<number>\\d*(?:[.,]\\d*)?) ?(?<unit>\\D*)");

    private static final Pattern DIGIT = Pattern.compile("\\d");

    /**
     * @return whether the text is a length, or can become one by more typing. An empty text, a unit with
     *     no number and a part of a unit can, so that the user can replace the number or the unit of a
     *     length.
     */
    static boolean isPartial(String text) {
        var parts = PARTS.matcher(text);

        return parts.matches()
            && Arrays.stream(UnitSymbol.values()).anyMatch(symbol -> symbol.text().contains(parts.group("unit")));
    }

    /**
     * @return {@code null} when the text is no length, as when it has no digit or a part of a unit
     */
    public static @Nullable LengthText of(String text) {
        var parts = PARTS.matcher(text);

        if (!parts.matches()) {
            return null;
        }

        var numberText = parts.group("number");
        var unitText = parts.group("unit");
        var symbol = Arrays.stream(UnitSymbol.values())
            .filter(candidate -> candidate.text().equals(unitText))
            .findFirst()
            .orElse(null);

        if (!DIGIT.matcher(numberText).find() || (symbol == null && !unitText.isEmpty())) {
            return null;
        }

        return new LengthText(Double.parseDouble(numberText.replace(',', '.')), symbol);
    }

    /** @param unstatedUnit the unit of a text that states none */
    public double inches(LengthUnit unstatedUnit) {
        return symbol == null ? unstatedUnit.toInches(number) : symbol.toInches(number);
    }
}
