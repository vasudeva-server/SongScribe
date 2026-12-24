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

package songscribe.midi;

import songscribe.dom.PlayOrder;

/**
 * The listener's choices for one playback.
 *
 * @param noteDuration the share of its time that a note sounds for. A note's own override
 *                     replaces it, and it does not apply to a note that a glissando joins to the
 *                     next one
 */
public record PlaybackSettings(
    MidiProgram instrument,
    PlaybackTempo playbackTempo,
    PlaybackNoteDuration noteDuration,
    PlayOrder.Repeats repeats
) {
}
