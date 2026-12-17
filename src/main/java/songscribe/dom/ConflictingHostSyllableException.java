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
 * A document in which the host of a paired grace note holds a syllable that the grace note cannot
 * take, because the grace note holds a syllable of its own or a melisma that runs on. SongScribe
 * never writes such a pair, so the document is damaged.
 */
public final class ConflictingHostSyllableException extends RefusedSongException {

    /**
     * @param location the first such host, in song order
     */
    ConflictingHostSyllableException(ElementLocation location) {
        super(
            "a syllable conflicts with the lyric of its paired grace note at line " + (location.lineIndex() + 1) +
            ", element " + (location.elementIndex() + 1));
    }
}
