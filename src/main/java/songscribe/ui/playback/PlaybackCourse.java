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
import songscribe.ui.playback.SequencePlayer.Script;

/** Where one playback of a song starts, and what it repeats. */
sealed interface PlaybackCourse {

    enum Loop {
        ON,
        OFF
    }

    /**
     * With nothing selected, playback starts at the beginning of the song. With a selection, it starts
     * at the first selected element. The type of the selected element makes no difference.
     * <p>
     * With Loop off, it plays to the end of the song one time.
     * <p>
     * With Loop on and nothing selected, or more than one element selected, it repeats from where it
     * started. With exactly one element selected, it plays to the end of the song one time, and then
     * repeats the whole song from its beginning.
     *
     * @param selection the music selection, or {@code null} when nothing is selected
     */
    static PlaybackCourse of(@Nullable ElementRangeInLine selection, Loop loop) {
        var start = selection == null ? ElementLocation.SONG_START : selection.startLocation();

        if (loop == Loop.OFF) {
            return new Once(start);
        }

        var isSingleElement = selection != null && selection.range().size() == 1;

        return isSingleElement ? new LeadInToRepeatedSong(start) : new Repeated(start);
    }

    /**
     * The script of this course through {@code song} as it is now. A part that takes no time is not
     * repeated.
     */
    Script script(Song song, PlaybackSettings settings) throws InvalidMidiDataException;

    private static Script repeatedFrom(Sequence sequence, long repeatTick) {
        return repeatTick < sequence.getTickLength()
            ? new Script.Endless(sequence, repeatTick)
            : new Script.Once(sequence);
    }

    /** From {@code start} to the end of the song, one time. */
    record Once(ElementLocation start) implements PlaybackCourse {

        @Override
        public Script script(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
            return new Script.Once(MidiSequenceBuilder.build(song, settings, start));
        }
    }

    /** From {@code start} to the end of the song, over and over. */
    record Repeated(ElementLocation start) implements PlaybackCourse {

        @Override
        public Script script(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
            return repeatedFrom(MidiSequenceBuilder.build(song, settings, start), 0);
        }
    }

    /** From {@code leadInStart} to the end of the song one time, then the whole song over and over. */
    record LeadInToRepeatedSong(ElementLocation leadInStart) implements PlaybackCourse {

        @Override
        public Script script(Song song, PlaybackSettings settings) throws InvalidMidiDataException {
            var built = MidiSequenceBuilder.buildWithLeadIn(song, settings, leadInStart);

            return repeatedFrom(built.sequence(), built.repeatTick());
        }
    }
}
