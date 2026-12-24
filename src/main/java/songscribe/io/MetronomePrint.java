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
package songscribe.io;

import songscribe.dom.TempoMarking;
import songscribe.util.StringUtils;

/**
 * Whether a file prints the metronome of a tempo: its glyph and its speed.
 */
public enum MetronomePrint {
    SHOWN,
    HIDDEN;

    /**
     * A hidden metronome with no description would draw nothing, so it is repaired to a shown
     * {@link TempoMarking.Metronome} rather than discarded: the beat unit and the speed beside it
     * are good, and a discarded song tempo would silently revert to the defaults.
     *
     * @param description the description the file states, {@code ""} when it states none
     * @return a {@link TempoMarking.TextOnly} when this is {@link #HIDDEN} and the description has
     *         {@linkplain StringUtils#hasVisibleText visible text}; otherwise a
     *         {@link TempoMarking.Metronome}. It is marked repaired when this is {@link #HIDDEN} and
     *         the description has no visible text.
     */
    public PrintedMarking marking(String description) {
        if (this == HIDDEN && TempoMarking.TextOnly.accepts(description)) {
            return new PrintedMarking(new TempoMarking.TextOnly(description), false);
        }

        return new PrintedMarking(new TempoMarking.Metronome(description), this == HIDDEN);
    }

    /**
     * @param marking  what the file's description and print flag state
     * @param repaired whether the file hid the metronome and gave no description, so that
     *                 {@code marking} shows it
     */
    public record PrintedMarking(TempoMarking marking, boolean repaired) {}
}
