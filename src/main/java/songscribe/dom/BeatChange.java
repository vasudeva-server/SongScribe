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

import songscribe.util.Copyable;

/**
 * A metric modulation, written "{@code duration} = {@code beat}": from this point the length that
 * {@code duration} had lasts as long as {@code beat} does, and the music counts in {@code beat}.
 */
public record BeatChange(BeatUnit duration, BeatUnit beat) implements Copyable<BeatChange> {

    /**
     * The speed is multiplied by {@code beat.ticks()} / {@code duration.ticks()}, so that the old
     * {@code duration} lasts as long as the new {@code beat}: at dotted crotchet = 80, which is 120
     * quarter notes per minute, "dotted crotchet = crotchet" gives 80.
     *
     * <p>The result can be out of range.
     */
    public QuarterNotesPerMinute applyTo(QuarterNotesPerMinute speedBefore) {
        return new QuarterNotesPerMinute(speedBefore.value() * beat.ticks() / duration.ticks());
    }

    @Override
    public BeatChange copy() {
        return this;
    }
}
