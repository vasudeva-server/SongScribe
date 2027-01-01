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
package songscribe.dom;

import songscribe.prefs.PrefsValue;
import songscribe.util.LengthUnit;

/**
 * The paper that a song is written for, in portrait.
 */
public enum PaperSize implements PrefsValue {
    LETTER(8.5, 11.0, "letter"),
    A4(210 / LengthUnit.MILLIMETERS_PER_INCH, 297 / LengthUnit.MILLIMETERS_PER_INCH, "a4");

    private final double widthInches;
    private final double heightInches;
    private final String storedValue;

    PaperSize(double widthInches, double heightInches, String storedValue) {
        this.widthInches = widthInches;
        this.heightInches = heightInches;
        this.storedValue = storedValue;
    }

    public Ss width() {
        return DocumentScale.inchesToSs(widthInches);
    }

    public Ss height() {
        return DocumentScale.inchesToSs(heightInches);
    }

    public double widthInches() {
        return widthInches;
    }

    public double heightInches() {
        return heightInches;
    }

    @Override
    public String storedValue() {
        return storedValue;
    }
}
