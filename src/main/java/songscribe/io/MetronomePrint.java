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

import org.slf4j.Logger;

import songscribe.dom.TempoMarking;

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
     * <p>The description is stripped, so text of whitespace alone counts as no text at all.
     *
     * @param description the description the file states, {@code ""} when it states none
     * @param log         receives one warning when the pair is repaired
     * @return a {@link TempoMarking.TextOnly} when this is {@link #HIDDEN} and the description has
     *         text; otherwise a {@link TempoMarking.Metronome}
     */
    public TempoMarking marking(String description, Logger log) {
        var text = description.strip();

        if (this == HIDDEN && !text.isEmpty()) {
            return new TempoMarking.TextOnly(text);
        }

        if (this == HIDDEN) {
            log.warn("Showing a hidden metronome that carries no description");
        }

        return new TempoMarking.Metronome(text);
    }
}
