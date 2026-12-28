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

package songscribe.ui.playback;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.ElementType;
import songscribe.dom.Line;
import songscribe.dom.StaffElementRun.ElementRange;
import songscribe.ui.playback.PlaybackCourse.LeadInToRepeatedSong;
import songscribe.ui.playback.PlaybackCourse.Once;
import songscribe.ui.playback.PlaybackCourse.Repeated;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

/** The selection and Loop decide where a playback starts and what it repeats. */
class PlaybackCourseTest extends UnitTest {

    private static final int FIRST_INDEX = 2;
    private static final ElementLocation SELECTION_START = new ElementLocation(0, FIRST_INDEX);

    static Stream<Arguments> selections() {
        return Stream.of(
            Arguments.of(ElementType.CROTCHET, 1, true, new LeadInToRepeatedSong(SELECTION_START)),
            Arguments.of(ElementType.CROTCHET_REST, 1, true, new LeadInToRepeatedSong(SELECTION_START)),
            Arguments.of(ElementType.GRACE_QUAVER, 1, true, new LeadInToRepeatedSong(SELECTION_START)),
            Arguments.of(ElementType.SINGLE_BARLINE, 1, true, new LeadInToRepeatedSong(SELECTION_START)),
            Arguments.of(ElementType.REPEAT_RIGHT, 1, true, new LeadInToRepeatedSong(SELECTION_START)),
            Arguments.of(ElementType.BREATH_MARK, 1, true, new LeadInToRepeatedSong(SELECTION_START)),
            Arguments.of(ElementType.KEY_CHANGE, 1, true, new LeadInToRepeatedSong(SELECTION_START)),
            Arguments.of(ElementType.CROTCHET, 2, true, new Repeated(SELECTION_START)),
            Arguments.of(ElementType.CROTCHET, 1, false, new Once(SELECTION_START)),
            Arguments.of(ElementType.CROTCHET, 2, false, new Once(SELECTION_START)));
    }

    @ParameterizedTest(name = "{1} element(s) from a {0}, Loop {2}: {3}")
    @MethodSource("selections")
    void testTheCourseOfASelection(ElementType type, int size, boolean loops, PlaybackCourse expected) {
        var element = type.newInstance();
        var line = mock(Line.class);
        var range = new ElementRange(FIRST_INDEX, FIRST_INDEX + size - 1);
        when(line.index()).thenReturn(0);
        when(line.getElements(range)).thenReturn(List.of(element));

        assertThat(PlaybackCourse.of(new ElementRangeInLine(line, range), loops)).isEqualTo(expected);
    }

    @ParameterizedTest(name = "Loop {0}: {1}")
    @MethodSource("noSelection")
    void testTheCourseWithNothingSelected(boolean loops, PlaybackCourse expected) {
        assertThat(PlaybackCourse.of(null, loops)).isEqualTo(expected);
    }

    static Stream<Arguments> noSelection() {
        return Stream.of(
            Arguments.of(true, new Repeated(ElementLocation.SONG_START)),
            Arguments.of(false, new Once(ElementLocation.SONG_START)));
    }
}
