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

import java.util.Arrays;
import java.util.Collections;
import java.util.Comparator;

/**
 * A speed, stated in quarter notes per minute whatever the beat is.
 *
 * <p>A song holds no speed outside {@link #MIN} to {@link #MAX}. A speed outside that range exists
 * only until the edit or the load that made it is judged, which is why the constructor accepts one.
 */
public record QuarterNotesPerMinute(double value) {

    private static final Comparator<BeatUnit> BY_LENGTH = Comparator.comparingInt(BeatUnit::ticks);

    /**
     * The slowest speed that a {@link Tempo} can state.
     */
    public static final QuarterNotesPerMinute MIN = of(
        new BeatsPerMinute(BeatsPerMinute.MIN), Collections.min(Arrays.asList(BeatUnit.values()), BY_LENGTH));

    /**
     * The fastest speed that a {@link Tempo} can state.
     */
    public static final QuarterNotesPerMinute MAX = of(
        new BeatsPerMinute(BeatsPerMinute.MAX), Collections.max(Arrays.asList(BeatUnit.values()), BY_LENGTH));

    // A chain of beat changes that returns to a speed can miss it by the rounding error of its
    // divisions.
    private static final double ROUNDING_TOLERANCE = 1e-6;

    public static QuarterNotesPerMinute of(BeatsPerMinute beatsPerMinute, BeatUnit beat) {
        return new QuarterNotesPerMinute(
            beatsPerMinute.value() * beat.ticks() / (double) BeatUnit.CROTCHET.ticks());
    }

    /**
     * A speed that misses an end of the range only by a rounding error is in range.
     */
    public boolean isInRange() {
        return value >= MIN.value - ROUNDING_TOLERANCE && value <= MAX.value + ROUNDING_TOLERANCE;
    }

    /**
     * Whether the two are one speed to a musician. {@link #equals} is not usable for that, because a
     * chain of beat changes that returns to a speed can miss it by a rounding error.
     *
     * @return {@code true} exactly when the two values are equal or differ only by a rounding error
     * @invariant {@code a.isSameSpeedAs(b) == b.isSameSpeedAs(a)}
     */
    public boolean isSameSpeedAs(QuarterNotesPerMinute other) {
        return Math.abs(value - other.value) <= ROUNDING_TOLERANCE;
    }
}
