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

import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.StaffElementRun.ElementRange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.lineOfQuavers;
import static songscribe.dom.SpanFactory.addWithoutTracking;
import static songscribe.dom.SpanFactory.tripletOver;
import static songscribe.dom.TempoSongs.NO_MARK;
import static songscribe.dom.TempoSongs.marked;

/**
 * Which elements take a tempo change and which take a beat change:
 * {@link Line#takesTempoChangeAt} and {@link Line#takesBeatChangeAt}.
 */
class LineMetronomeMarkTest extends UnitTest {

    private static final int SONG_START = 0;
    private static final int PLAIN_NOTE = 1;
    private static final ElementRange TRIPLET = new ElementRange(2, 4);
    private static final int TRIPLET_START = TRIPLET.begin();
    private static final int LATER_TRIPLET_NOTE = TRIPLET.end();
    private static final int LINE_LENGTH = TRIPLET.end() + 1;

    private record MarkCase(
        String description,
        int index,
        @Nullable Attachment mark,
        boolean takesTempoChange,
        boolean takesBeatChange
    ) {}

    static Stream<MarkCase> markCases() {
        return Stream.of(
            new MarkCase("the song's first element", SONG_START, NO_MARK, false, false),
            new MarkCase("a bare note", PLAIN_NOTE, NO_MARK, true, true),
            new MarkCase("a note that holds a tempo change", PLAIN_NOTE, tempoChange(), true, false),
            new MarkCase("a note that holds a beat change", PLAIN_NOTE, beatChange(), false, true),
            new MarkCase("the first note of a tuplet", TRIPLET_START, NO_MARK, true, true),
            new MarkCase("a later note of a tuplet", LATER_TRIPLET_NOTE, NO_MARK, false, false),
            new MarkCase("a later note of a tuplet that holds a tempo change",
                LATER_TRIPLET_NOTE, tempoChange(), true, false),
            new MarkCase("a later note of a tuplet that holds a beat change",
                LATER_TRIPLET_NOTE, beatChange(), false, true)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("markCases")
    void testAnElementTakesAMarkByItsPlaceAndTheMarkItHolds(MarkCase testCase) {
        var line = lineOfQuavers(LINE_LENGTH);
        var song = line.getSong();
        var index = testCase.index();

        addWithoutTracking(song, () -> tripletOver(line, TRIPLET, NoteValue.EIGHTH));
        song.withoutMutationTracking(() -> marked(line.getElement(index), testCase.mark()));

        assertThat(line.takesTempoChangeAt(index)).as("tempo change").isEqualTo(testCase.takesTempoChange());
        assertThat(line.takesBeatChangeAt(index)).as("beat change").isEqualTo(testCase.takesBeatChange());
    }

    private static Attachment tempoChange() {
        return new TempoChangeAttachment(Tempo.DEFAULT);
    }

    private static Attachment beatChange() {
        return TempoSongs.beatChange(BeatUnit.CROTCHET_DOTTED, BeatUnit.CROTCHET);
    }
}
