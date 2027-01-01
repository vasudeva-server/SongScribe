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
 * A straight run from {@code (xStartSs, yStartSs)} to {@code (xEndSs, yEndSs)}, in staff spaces,
 * with both points positions on the line: a reservation, or one chord of a curved one.
 * <p>
 * {@code xStartSs} is at most {@code xEndSs}.
 */
public record Chord(double xStartSs, double xEndSs, double yStartSs, double yEndSs) {

    static Chord flat(Footprint footprint, double ySs) {
        return new Chord(footprint.xSs(), footprint.rightXSs(), ySs, ySs);
    }

    boolean isFlat() {
        return run().isFlat();
    }

    /** @return the Y at {@code xSs}; beyond an end of the chord, the Y of that end */
    double valueAt(double xSs) {
        return run().valueAt(xSs);
    }

    private LinearRun run() {
        return new LinearRun(xStartSs, xEndSs, yStartSs, yEndSs);
    }
}
