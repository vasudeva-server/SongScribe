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

import songscribe.dom.ElementLocation;

/** The element that playback reaches, as a MIDI sequence carries it. */
public final class ReachedElementMarker {

    /** The largest index that the two bytes of an index can hold. */
    public static final int MAX_INDEX = 0xFFFF;

    /** The type that the MIDI standard gives to a sequence number, which no sequence here has. */
    private static final int MESSAGE_TYPE = 0x00;

    private static final int BYTE_COUNT = 2 * Short.BYTES;

    private ReachedElementMarker() {}

    /**
     * @param location both of its indexes from 0 to {@value #MAX_INDEX}
     * @invariant {@code from(toMessage(location))} equals {@code location}, for each index from 0 to
     *            {@value #MAX_INDEX}
     */
    static MetaMessage toMessage(ElementLocation location) throws InvalidMidiDataException {
        var data = ByteBuffer.allocate(BYTE_COUNT)
            .putShort((short) location.lineIndex())
            .putShort((short) location.elementIndex())
            .array();

        return new MetaMessage(MESSAGE_TYPE, data, data.length);
    }

    /**
     * @param message a message of a sequence that was written through {@link PlaybackTrack}
     * @return {@code null} when {@code message} carries no marker
     */
    public static @Nullable ElementLocation from(MetaMessage message) {
        if (message.getType() != MESSAGE_TYPE) {
            return null;
        }

        var buffer = ByteBuffer.wrap(message.getData());

        return new ElementLocation(
            Short.toUnsignedInt(buffer.getShort()), Short.toUnsignedInt(buffer.getShort()));
    }
}
