/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.dom;

import org.jspecify.annotations.Nullable;

/**
 * The lyrics of one script on a grace note and on the note it precedes.
 *
 * @param grace the grace note's lyric, or {@code null} when it holds none for the script
 * @param host the host's lyric, or {@code null} when it holds none for the script
 */
public record GracePairLyrics(@Nullable Lyric grace, @Nullable Lyric host) {

    public PairMelisma pairMelisma() {
        if (grace instanceof Lyric.Syllable syllable
                && syllable.sustainsMelisma()
                && host instanceof Lyric.Carrier carrier
                && carrier.kind() == Lyric.Carrier.Kind.MELISMA_END) {
            return PairMelisma.CARRIED;
        }

        return PairMelisma.NONE;
    }

    public enum PairMelisma {
        /** The grace note's syllable starts a melisma that a carrier on the host ends. */
        CARRIED,
        /** The pair holds no melisma of its own. */
        NONE
    }
}
