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

/**
 * What a tempo draws: either a metronome marking, or a description on its own.
 *
 * <p>The pair that draws nothing at all is not a shape, so nothing has to ask whether a tempo is
 * visible. {@link Metronome} always draws a glyph; {@link TextOnly} always draws text. A marking
 * is immutable and compared by value, and its description never has leading or trailing
 * whitespace.
 */
public sealed interface TempoMarking {

    /**
     * @return {@code ""} only in the {@link Metronome} case
     */
    String description();

    /**
     * @param description {@code ""} for none
     */
    record Metronome(String description) implements TempoMarking {

        public Metronome {
            description = description.strip();
        }
    }

    /**
     * The speed and the beat unit still live on the {@link Tempo} and drive beaming and playback.
     */
    record TextOnly(String description) implements TempoMarking {

        /**
         * @throws IllegalArgumentException when {@code description} is blank, because a marking
         *                                  that draws no glyph and no text would be invisible on
         *                                  the page and unreachable by a click
         */
        public TextOnly {
            description = description.strip();

            if (description.isEmpty()) {
                throw new IllegalArgumentException("A text-only tempo marking needs text");
            }
        }
    }
}
