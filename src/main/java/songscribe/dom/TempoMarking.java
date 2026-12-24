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
 * <p>A {@link Metronome} always draws a glyph and a {@link TextOnly} always draws text, so every
 * tempo draws something. A marking's description never has leading or trailing whitespace, or a
 * character that {@link TextRule#removeUnstorableCharacters} removes.
 */
public sealed interface TempoMarking {

    /**
     * @return {@code ""} only in the {@link Metronome} case
     */
    String description();

    /** A marking cleans its description by this rule. */
    TextRule DESCRIPTION_RULE = TextRule.PLAIN;

    /**
     * @param description {@code ""} for none
     */
    record Metronome(String description) implements TempoMarking {

        public Metronome {
            description = DESCRIPTION_RULE.clean(description);
        }
    }

    /**
     * A description that draws in place of the metronome. The {@link Tempo} still states a beat and
     * a speed, which apply as they do for a metronome.
     *
     * @param description has {@linkplain TextRule#hasVisibleText visible text}, because a marking
     *                    that draws no glyph and no text would be invisible on the page and
     *                    unreachable by a click
     */
    record TextOnly(String description) implements TempoMarking {

        public TextOnly {
            if (!accepts(description)) {
                throw new IllegalArgumentException("A text-only tempo marking needs text");
            }

            description = DESCRIPTION_RULE.clean(description);
        }

        /**
         * @return true exactly for the text that the constructor takes without a throw
         */
        public static boolean accepts(String description) {
            return !DESCRIPTION_RULE.clean(description).isEmpty();
        }
    }
}
