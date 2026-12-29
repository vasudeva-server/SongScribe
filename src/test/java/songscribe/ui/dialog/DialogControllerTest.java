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

package songscribe.ui.dialog;

import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Tempo;
import songscribe.undo.SongUndo;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.TempoSongs.marked;
import static songscribe.dom.TempoSongs.songOfElements;
import static songscribe.dom.TempoSongs.tempo;
import static songscribe.dom.TempoSongs.tempoChange;

/**
 * {@link DialogController#submit}: values that change nothing are not validated, and values that the
 * validation refuses are not committed.
 */
class DialogControllerTest extends UnitTest {

    @Test
    void testRefusedValuesAreNotCommittedAndValuesThatChangeNothingAreNotValidated() {
        var beat = Tempo.DEFAULT.beat();
        var beatsPerMinute = Tempo.DEFAULT.beatsPerMinute().value();
        var markedNote = marked(crotchet(), tempoChange(beat, beatsPerMinute));
        var song = songOfElements(Tempo.DEFAULT, List.of(List.of(crotchet(), markedNote)));
        var controller = new TempoChangeController(markedNote);
        var equalTempo = tempo(beat, beatsPerMinute);
        var redescribedTempo = Tempo.DEFAULT;

        try (var undo = new SongUndo(song, messageCenter)) {
            assertThat(controller.ops().submit().apply(redescribedTempo))
                .as("the refusal of a redundant tempo change")
                .isInstanceOf(ValidationFailure.class);
            assertThat(undo.history().canUndo()).as("an undo step").isFalse();

            assertThat(controller.ops().submit().apply(equalTempo)).isEqualTo(AfterCommit.CLOSE);
            assertThat(undo.history().canUndo()).as("an undo step").isFalse();
        }
    }
}
