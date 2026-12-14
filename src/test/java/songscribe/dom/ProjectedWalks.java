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

import java.util.HashMap;
import java.util.List;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/** Compares a walk taken before an edit lands with the states the same edit leaves. */
final class ProjectedWalks {

    private ProjectedWalks() {}

    /**
     * Lands the edit, and asserts that each note the walk restamped holds the state it predicted and
     * that every other note keeps the state it had.
     *
     * @param inserted the elements the edit puts in the song
     * @param walk     the edit's projected walk, taken before this call
     * @param land     makes the edit; runs inside a modification bracket
     */
    static void assertWalkAgreesWithLanding(
        Song song, List<StaffElement> inserted, List<AccidentalChain.Restamp> walk, Runnable land) {

        var expected = new HashMap<NoteElement, AccidentalState>();

        notesOf(Stream.concat(elementsOf(song), inserted.stream()))
            .forEach(note -> expected.put(note, note.accidentalState()));

        for (var restamp : walk) {
            expected.put(restamp.note(), restamp.state());
        }

        song.withModification(land);

        var landed = notesOf(elementsOf(song))
            .collect(Collectors.toMap(Function.identity(), NoteElement::accidentalState));

        // A note the edit removes is in the song before it and not after.
        expected.keySet().retainAll(landed.keySet());

        assertThat(landed)
            .as("every note holds the state the projection predicted for it, or kept its own where it predicted nothing")
            .isEqualTo(expected);
    }

    private static Stream<StaffElement> elementsOf(Song song) {
        return song.getLines().stream().flatMap(line -> line.getElements().stream());
    }

    private static Stream<NoteElement> notesOf(Stream<? extends StaffElement> elements) {
        return elements.filter(NoteElement.class::isInstance).map(NoteElement.class::cast);
    }
}
