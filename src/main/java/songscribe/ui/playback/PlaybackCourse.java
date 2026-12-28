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

package songscribe.ui.playback;

import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.Sequence;

import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementLocation;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.Song;
import songscribe.midi.MidiSequenceBuilder;
import songscribe.midi.PlaybackSettings;

/** Where one playback of a song starts, and what it repeats. */
sealed interface PlaybackCourse {

    /** A sequence and how the sequencer is to pass through it. */
    record Script(Sequence sequence, SequencePlayer.Passes passes) {
    }

    /**
     * @param selection the music selection, or {@code null} when nothing is selected
     * @param loops whether Loop is on
     */
    static PlaybackCourse of(@Nullable ElementRangeInLine selection, boolean loops) {
        if (selection == null) {
            return loops ? new Repeated(ElementLocation.SONG_START) : new Once(ElementLocation.SONG_START);
        }

        var start = selection.startLocation();

        if (!loops) {
            return new Once(start);
        }

        return selection.range().size() > 1 ? new Repeated(start) : new LeadInToRepeatedSong(start);
    }

    /** The script of this course through {@code song} as it is now. */
    Script script(Song song, PlaybackSettings settings) throws InvalidMidiDataException;

    /** From {@code start} to the end of the song, one time. */
    record Once(ElementLocation start) implements PlaybackCourse {

        @Override
        public Script script(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
            return new Script(MidiSequenceBuilder.build(song, settings, start), SequencePlayer.Passes.ONE);
        }
    }

    /** From {@code start} to the end of the song, over and over. */
    record Repeated(ElementLocation start) implements PlaybackCourse {

        @Override
        public Script script(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
            return new Script(
                MidiSequenceBuilder.build(song, settings, start), SequencePlayer.Passes.ENDLESS);
        }
    }

    /** From {@code leadInStart} to the end of the song one time, then the whole song over and over. */
    record LeadInToRepeatedSong(ElementLocation leadInStart) implements PlaybackCourse {

        @Override
        public Script script(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
            var built = MidiSequenceBuilder.buildWithLeadIn(song, settings, leadInStart);

            return new Script(built.sequence(), new SequencePlayer.Passes.Endless(built.repeatTick()));
        }
    }
}
