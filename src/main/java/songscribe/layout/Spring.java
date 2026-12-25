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
 * The horizontal spacing between two adjacent columns, as a delta-X (Ss) between their origins.
 *
 * <ul>
 *   <li>{@code restSs} — the ideal gap when there is no compression pressure.</li>
 *   <li>{@code strutSs} — the hard collision floor; it wins over every other term.</li>
 *   <li>{@code yieldingRoomSs} — the room that the gap keeps only while the line has it, measured
 *       from origin to origin like the strut, and 0 for none. It never makes a line too long.</li>
 *   <li>{@code weight} — the solver's reduction factor: under compression the gap levels to
 *       {@code weight × U} for a line-wide unit level {@code U}.</li>
 *   <li>{@code liftExempt} — takes no share of the lyric lift and imposes no lyric requirement
 *       ({@link LyricLift#applyLyricLift}); says nothing about compression.</li>
 *   <li>{@code levelOffsetSs} — the part of the gap excluded from whitespace levelling: the
 *       previous column's glyph ink plus any optical-spacing correction.</li>
 * </ul>
 */
public record Spring(
    double restSs,
    double strutSs,
    double yieldingRoomSs,
    double weight,
    boolean liftExempt,
    double levelOffsetSs
) {

    public static final double NORMAL_WEIGHT = 1.0;

    private static final double NO_YIELDING_ROOM_SS = 0.0;

    public static Spring of(double restSs, double strutSs) {
        return of(restSs, strutSs, NORMAL_WEIGHT, false);
    }

    public static Spring of(double restSs, double strutSs, double weight, boolean liftExempt) {
        return of(restSs, strutSs, weight, liftExempt, 0.0);
    }

    public static Spring of(double restSs, double strutSs, double weight, boolean liftExempt, double levelOffsetSs) {
        return new Spring(restSs, strutSs, NO_YIELDING_ROOM_SS, weight, liftExempt, levelOffsetSs);
    }

    public double naturalLengthSs() {
        return Math.max(restSs, floorWithRoomSs());
    }

    /** The narrowest that the gap gets while the line has its yielding room. */
    double floorWithRoomSs() {
        return Math.max(strutSs, yieldingRoomSs);
    }

    public Spring withRestSs(double newRestSs) {
        return new Spring(newRestSs, strutSs, yieldingRoomSs, weight, liftExempt, levelOffsetSs);
    }

    public Spring withStrutAtLeastSs(double floorSs) {
        return new Spring(
            restSs, Math.max(strutSs, floorSs), yieldingRoomSs, weight, liftExempt, levelOffsetSs);
    }

    Spring withYieldingRoomAtLeastSs(double roomSs) {
        return new Spring(
            restSs, strutSs, Math.max(yieldingRoomSs, roomSs), weight, liftExempt, levelOffsetSs);
    }

    /**
     * The correction survives compression as an offset; the strut and the yielding room are untouched.
     */
    public Spring withCorrectionSs(double correctionSs) {
        return new Spring(
            restSs + correctionSs, strutSs, yieldingRoomSs, weight, liftExempt, levelOffsetSs + correctionSs);
    }
}
