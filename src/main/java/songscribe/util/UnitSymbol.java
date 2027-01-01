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
package songscribe.util;

/**
 * A unit that the user can type after the number of a length. It is wider than {@link LengthUnit},
 * which holds only the units that the user can choose to read lengths in.
 */
public enum UnitSymbol {
    IN("in", 1),
    INCH_MARK("\"", 1),
    CM("cm", LengthUnit.CENTIMETERS.fromInches(1)),
    MM("mm", LengthUnit.MILLIMETERS_PER_INCH);

    private final String text;
    private final double perInch;

    UnitSymbol(String text, double perInch) {
        this.text = text;
        this.perInch = perInch;
    }

    public static UnitSymbol of(LengthUnit unit) {
        return switch (unit) {
            case INCHES -> IN;
            case CENTIMETERS -> CM;
        };
    }

    public String text() {
        return text;
    }

    public double toInches(double value) {
        return value / perInch;
    }
}
