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

import songscribe.dom.LineRest;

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
public final class Spring {

    private final GapKind kind;
    private double restSs = 0;
    private double strutSs = 0;
    private double yieldingRoomSs = 0;
    private double levelOffsetSs = 0;

    private Spring(GapKind kind) {
        this.kind = kind;
    }

    /**
     * A spring with no strut and no yielding room.
     *
     * @param leftInkSs the glyph ink of the column on the left, which the rest is measured past and
     *                  which is excluded from whitespace levelling
     */
    static Spring of(GapKind kind, LineRest lineRest, double leftInkSs) {
        var spring = new Spring(kind);

        // The gap's glyph-ink component becomes the spring's level offset, so the whitespace-aware
        // solver levels the visual gap (rest minus ink) rather than the origin-to-origin delta. The
        // weight matches the reducing factor applied to the line rest in the base rest, so
        // levelOffset + weight × lineRest reproduces the base rest exactly — whitespace levelling is
        // a strict generalisation of the rest model, not a second spacing scheme.
        spring.restSs = leftInkSs + kind.restSs(lineRest);
        spring.levelOffsetSs = leftInkSs;

        return spring;
    }

    public double restSs() {
        return restSs;
    }

    public double strutSs() {
        return strutSs;
    }

    public double yieldingRoomSs() {
        return yieldingRoomSs;
    }

    public double weight() {
        return kind.weight();
    }

    public boolean liftExempt() {
        return kind.isLiftExempt();
    }

    public double levelOffsetSs() {
        return levelOffsetSs;
    }

    public double naturalLengthSs() {
        return Math.max(restSs, floorWithRoomSs());
    }

    /** The narrowest that the gap gets while the line has its yielding room. */
    double floorWithRoomSs() {
        return Math.max(strutSs, yieldingRoomSs);
    }

    public Spring withRestSs(double newRestSs) {
        var spring = copy();
        spring.restSs = newRestSs;

        return spring;
    }

    public Spring withStrutAtLeastSs(double floorSs) {
        var spring = copy();
        spring.strutSs = Math.max(strutSs, floorSs);

        return spring;
    }

    Spring withYieldingRoomAtLeastSs(double roomSs) {
        var spring = copy();
        spring.yieldingRoomSs = Math.max(yieldingRoomSs, roomSs);

        return spring;
    }

    /**
     * The correction survives compression as an offset; the strut and the yielding room are untouched.
     */
    public Spring withCorrectionSs(double correctionSs) {
        var spring = copy();
        spring.restSs = restSs + correctionSs;
        spring.levelOffsetSs = levelOffsetSs + correctionSs;

        return spring;
    }

    /** A spring is changed only between this copy and its return. */
    private Spring copy() {
        var spring = new Spring(kind);
        spring.restSs = restSs;
        spring.strutSs = strutSs;
        spring.yieldingRoomSs = yieldingRoomSs;
        spring.levelOffsetSs = levelOffsetSs;

        return spring;
    }
}
