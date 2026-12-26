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
 * A linear run of a value over an X interval, in staff spaces.
 * <p>
 * {@code xStartSs} is at most {@code xEndSs}.
 */
record LinearRun(double xStartSs, double xEndSs, double startValueSs, double endValueSs) {

    boolean isFlat() {
        return startValueSs == endValueSs;
    }

    /** Both ends are part of the run. */
    boolean spans(double xSs) {
        return xSs >= xStartSs && xSs <= xEndSs;
    }

    /**
     * @return the value at {@code xSs}; beyond an end of the run, the value at that end; at the X
     *     of a run of no width, the start value
     */
    double valueAt(double xSs) {
        if (xSs <= xStartSs) {
            return startValueSs;
        }

        if (xSs >= xEndSs) {
            return endValueSs;
        }

        var slope = (endValueSs - startValueSs) / (xEndSs - xStartSs);

        return startValueSs + (xSs - xStartSs) * slope;
    }
}
