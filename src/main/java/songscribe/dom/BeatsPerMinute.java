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

import org.jspecify.annotations.Nullable;

/**
 * The speed a tempo states, in beats of its own unit per minute.
 *
 * <p>{@value #MIN} to {@value #MAX} is the range of a tempo, not a limit of a control: no tempo
 * outside it exists.
 *
 * @param value {@value #MIN} to {@value #MAX}
 */
public record BeatsPerMinute(int value) {

    public static final int MIN = 24;
    public static final int MAX = 240;

    public BeatsPerMinute {
        if (!isInRange(value)) {
            throw new IllegalArgumentException(
                "Beats per minute " + value + " is outside " + MIN + " to " + MAX
            );
        }
    }

    /**
     * The conversion at the file boundary, where a value is not known to be in range.
     *
     * @return {@code null} when {@code value} is outside {@value #MIN} to {@value #MAX}
     */
    public static @Nullable BeatsPerMinute from(int value) {
        return isInRange(value) ? new BeatsPerMinute(value) : null;
    }

    private static boolean isInRange(int value) {
        return value >= MIN && value <= MAX;
    }
}
