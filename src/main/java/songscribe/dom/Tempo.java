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
 * The tempo of a song, or of one tempo change within it: a beat unit, a speed in beats of that
 * unit per minute, and a marking saying what is drawn.
 *
 * <p>Immutable, compared by value. Every tempo draws something, by the shape of
 * {@link TempoMarking}.
 */
public record Tempo(BeatUnit beat, BeatsPerMinute beatsPerMinute, TempoMarking marking)
    implements Copyable<Tempo> {

    // The description is persisted to MusicXML and read back verbatim, so it is deliberately
    // not a localized string.
    public static final Tempo DEFAULT =
        new Tempo(BeatUnit.CROTCHET, new BeatsPerMinute(120), new TempoMarking.Metronome("Moderate"));

    public QuarterNotesPerMinute quarterNotesPerMinute() {
        return QuarterNotesPerMinute.of(beatsPerMinute, beat);
    }

    @Override
    public Tempo copy() {
        return this;
    }
}
