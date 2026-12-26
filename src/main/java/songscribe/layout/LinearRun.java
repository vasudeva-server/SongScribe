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

/**
 * A linear run of a value over an X interval, in staff spaces. What the X and the value are measured
 * from is a matter for the type that holds the run.
 */
record LinearRun(double xStartSs, double xEndSs, double startValueSs, double endValueSs) {

    double slopeSs() {
        var spanSs = xEndSs - xStartSs;

        if (spanSs == 0.0 || startValueSs == endValueSs) {
            return 0.0;
        }

        return (endValueSs - startValueSs) / spanSs;
    }

    boolean isFlat() {
        return slopeSs() == 0.0;
    }

    double valueAt(double xSs) {
        var slopeSs = slopeSs();

        if (slopeSs == 0.0) {
            return startValueSs;
        }

        return startValueSs + Math.clamp(xSs - xStartSs, 0.0, xEndSs - xStartSs) * slopeSs;
    }
}
