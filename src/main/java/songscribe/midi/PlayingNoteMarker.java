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

import java.nio.ByteBuffer;
import javax.sound.midi.InvalidMidiDataException;
import javax.sound.midi.MetaMessage;

import org.jspecify.annotations.Nullable;

/**
 * The note that starts to sound, as a MIDI sequence carries it to whoever highlights the note.
 *
 * @param lineIndex    from 0 to {@value #MAX_INDEX}
 * @param elementIndex from 0 to {@value #MAX_INDEX}
 */
public record PlayingNoteMarker(int lineIndex, int elementIndex) {

    /** The largest index that the two bytes of an index can hold. */
    public static final int MAX_INDEX = 0xFFFF;

    /** The type that the MIDI standard gives to a sequence number, which no sequence here has. */
    private static final int MESSAGE_TYPE = 0x00;

    private static final int BYTE_COUNT = 2 * Short.BYTES;

    /**
     * @invariant {@code from(marker.toMessage())} equals {@code marker}, for each index from 0 to
     *            {@value #MAX_INDEX}
     */
    MetaMessage toMessage() throws InvalidMidiDataException {
        var data = ByteBuffer.allocate(BYTE_COUNT)
            .putShort((short) lineIndex)
            .putShort((short) elementIndex)
            .array();

        return new MetaMessage(MESSAGE_TYPE, data, data.length);
    }

    /**
     * @param message a message of a sequence that {@link MidiSequenceBuilder} built
     * @return {@code null} when {@code message} carries no marker
     */
    public static @Nullable PlayingNoteMarker from(MetaMessage message) {
        if (message.getType() != MESSAGE_TYPE) {
            return null;
        }

        var buffer = ByteBuffer.wrap(message.getData());

        return new PlayingNoteMarker(
            Short.toUnsignedInt(buffer.getShort()), Short.toUnsignedInt(buffer.getShort()));
    }
}
