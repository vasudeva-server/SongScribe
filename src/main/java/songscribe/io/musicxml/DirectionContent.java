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
package songscribe.io.musicxml;

import java.util.ArrayList;
import java.util.List;

import org.audiveris.proxymusic.AboveBelow;
import org.audiveris.proxymusic.Direction;
import org.audiveris.proxymusic.FormattedTextId;
import org.audiveris.proxymusic.Metronome;
import org.audiveris.proxymusic.Wedge;
import org.jspecify.annotations.Nullable;

/**
 * What one {@code <direction>} states, unpacked once by the walk so that no pass reads the raw
 * element. The first {@code <words>} and the first {@code <metronome>} of the direction are the
 * ones kept; the writer emits at most one of each.
 *
 * @param placement the {@code placement} attribute; {@code null} when the direction has none
 * @param words the first {@code <words>}; {@code null} when the direction has none
 * @param metronome the first {@code <metronome>}; {@code null} when the direction has none
 * @param wedges every {@code <wedge>}, in document order
 */
record DirectionContent(
    @Nullable AboveBelow placement,
    @Nullable FormattedTextId words,
    @Nullable Metronome metronome,
    List<Wedge> wedges
) {

    static DirectionContent of(Direction direction) {
        FormattedTextId words = null;
        Metronome metronome = null;
        var wedges = new ArrayList<Wedge>();

        for (var directionType : direction.getDirectionType()) {
            var directionMetronome = directionType.getMetronome();

            if (metronome == null && directionMetronome != null) {
                metronome = directionMetronome;
            }

            var wedge = directionType.getWedge();

            if (wedge != null) {
                wedges.add(wedge);
            }

            for (var wordsOrSymbol : directionType.getWordsOrSymbol()) {
                if (words == null && wordsOrSymbol instanceof FormattedTextId formatted) {
                    words = formatted;
                }
            }
        }

        return new DirectionContent(direction.getPlacement(), words, metronome, List.copyOf(wedges));
    }

    /**
     * @return {@code null} when the direction has no {@code <words>}, or has the words of an
     *     annotation, which are the words with a {@code placement}
     */
    @Nullable String tempoDescription() {
        var firstWords = words;

        return placement == null && firstWords != null ? firstWords.getValue() : null;
    }
}
