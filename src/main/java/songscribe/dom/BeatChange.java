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
 *
 * @param duration the note value whose length before the change is carried across it
 * @param beat     the note value that takes on that length, and the beat after the change
 */
public record BeatChange(BeatUnit duration, BeatUnit beat) implements Copyable<BeatChange> {

    /**
     * The speed after this change, given the speed before it: the old {@code duration} now lasts
     * as long as the new {@code beat}, so the speed is multiplied by {@code beat.ticks()} /
     * {@code duration.ticks()}.
     *
     * <p>Dotted crotchet = 80 is 120 quarter notes per minute; after "dotted crotchet = crotchet"
     * the speed is 80.
     *
     * @param quarterNotesPerMinute the speed in force before the change
     * @return the speed in force after it, in quarter notes per minute
     */
    public double applyTo(double quarterNotesPerMinute) {
        return quarterNotesPerMinute * beat.ticks() / duration.ticks();
    }

    @Override
    public BeatChange copy() {
        return this;
    }

    /**
     * Accepts the historical misspellings that were actually written into old {@code .mssw} files.
     */
    public static BeatChange fromLegacyName(String legacyName) {
        return switch (legacyName) {
            case "QUAVER_EQUALS_QUAVER", "QUAVEREQUALSQUAVER" ->
                new BeatChange(BeatUnit.QUAVER, BeatUnit.QUAVER);
            case "DOTTED_CROCHET_EQUALS_MINIM", "DOTTEDCROCHETEQUALSMINIM" ->
                new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.MINIM);
            case "MINIM_EQUALS_DOTTED_CROCHET", "MINIMEQUALSDOTTEDCROCHET" ->
                new BeatChange(BeatUnit.MINIM, BeatUnit.CROTCHET_DOTTED);
            // "CROTCHETQUALSDOTTEDCROCHET" is not the underscore-less form (missing E) — it is a
            // historical typo preserved in old .mssw files and must keep being accepted as-is.
            case "CROTCHET_EQUALS_DOTTED_CROCHET", "CROTCHETQUALSDOTTEDCROCHET" ->
                new BeatChange(BeatUnit.CROTCHET, BeatUnit.CROTCHET_DOTTED);
            // "DOTTEDCROCHETQUALSCROCHET" is not the underscore-less form (missing E) — it is a
            // historical typo preserved in old .mssw files and must keep being accepted as-is.
            case "DOTTED_CROCHET_EQUALS_CROCHET", "DOTTEDCROCHETQUALSCROCHET" ->
                new BeatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET);
            default -> throw new IllegalArgumentException("unknown legacy beat change: " + legacyName);
        };
    }
}
