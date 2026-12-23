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
 * A document that a reader could build a song from, but whose song the model cannot hold, so the
 * document cannot be read.
 */
public abstract sealed class RefusedSongException extends Exception
    permits StrandedKeyChangeException, SamePitchGracePairException, ConflictingHostSyllableException,
    SpeedOutOfRangeException {

    private final String message;

    RefusedSongException(String message) {
        super(message);
        this.message = message;
    }

    /**
     * @return what is wrong with the song and where; never {@code null}
     */
    @Override
    public String getMessage() {
        return message;
    }
}
