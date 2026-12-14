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

/**
 * The note that starts to sound, as a MIDI sequence carries it to whoever highlights the note.
 *
 * @param lineIndex    from 0 to {@value #MAX_INDEX}
 * @param elementIndex from 0 to {@value #MAX_INDEX}
 */
public record PlayingNoteMarker(int lineIndex, int elementIndex) {

    /** The largest index that the two bytes of an index can hold. */
    public static final int MAX_INDEX = 0xFFFF;

    private static final int BYTE_COUNT = 2 * Short.BYTES;

    /**
     * Gives the data of the meta message that carries this marker.
     *
     * @return the bytes that {@link #fromBytes} reads
     * @invariant {@code fromBytes(marker.toBytes())} equals {@code marker}, for each index from 0 to
     *            {@value #MAX_INDEX}
     */
    public byte[] toBytes() {
        return ByteBuffer.allocate(BYTE_COUNT)
            .putShort((short) lineIndex)
            .putShort((short) elementIndex)
            .array();
    }

    /**
     * Gives back the marker that {@link #toBytes} wrote.
     *
     * @param data what {@link #toBytes} returned
     */
    public static PlayingNoteMarker fromBytes(byte[] data) {
        var buffer = ByteBuffer.wrap(data);

        return new PlayingNoteMarker(
            Short.toUnsignedInt(buffer.getShort()), Short.toUnsignedInt(buffer.getShort()));
    }
}
