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

import java.util.List;
import java.util.function.BiFunction;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.crotchetRest;
import static songscribe.dom.StaffElementFactory.repeatLeft;
import static songscribe.dom.StaffElementFactory.repeatRight;

/**
 * Where Tab and Shift-Tab, and the keys that continue a chain, take the lyric editor:
 * {@link LyricPosition#nextSyllableSlot} and {@link LyricPosition#previousSyllableSlot} cross a
 * line break, and cross a repeat or stop at it as {@link AtRepeat} says. This is a corpus test of
 * the rule in {@code guides/subsystems/lyrics.md} that the keys that continue a chain stop at a
 * repeat, and Tab does not.
 */
class LyricPositionTest extends UnitTest {

    private enum Direction {
        NEXT((position, atRepeat) -> position.nextSyllableSlot(atRepeat)),
        PREVIOUS((position, atRepeat) -> position.previousSyllableSlot(atRepeat));

        private final BiFunction<LyricPosition<Line>, AtRepeat, @Nullable LyricPosition<Line>> search;

        Direction(BiFunction<LyricPosition<Line>, AtRepeat, @Nullable LyricPosition<Line>> search) {
            this.search = search;
        }

        @Nullable LyricPosition<Line> from(LyricPosition<Line> start, AtRepeat atRepeat) {
            return search.apply(start, atRepeat);
        }
    }

    /**
     * A search from one element of a song, and where it must land.
     *
     * @param description the case, as the test's display name
     * @param lines       the song's lines, in order
     * @param from        where the search starts
     * @param direction   which way the search goes
     * @param atRepeat    whether the search crosses a repeat or stops at it
     * @param expected    where it lands, or {@code null} when it lands nowhere
     */
    private record SearchCase(
        String description, List<List<StaffElement>> lines, SongPlace from, Direction direction,
        AtRepeat atRepeat, @Nullable SongPlace expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** One direction searched with one {@link AtRepeat}. */
    private record Pairing(Direction direction, AtRepeat atRepeat) {
    }

    private static final int SECOND_LINE = 1;

    private static final SongPlace FIRST_NOTE = new SongPlace(0, 0);

    private static final SongPlace FIRST_OF_SECOND_LINE = new SongPlace(SECOND_LINE, 0);

    private static final SongPlace SECOND_OF_SECOND_LINE = new SongPlace(SECOND_LINE, 1);

    private static final int THIRD_LINE = 2;

    private static final SongPlace FIRST_OF_THIRD_LINE = new SongPlace(THIRD_LINE, 0);

    /** A note, an empty line, and a note. */
    private static List<List<StaffElement>> linesAroundAnEmptyLine() {
        return List.of(List.of(crotchet()), List.of(), List.of(crotchet()));
    }

    /** A first line closing on a right repeat, and a second line opening on a left one. */
    private static List<List<StaffElement>> linesAroundARepeat() {
        return List.of(List.of(crotchet(), repeatRight()), List.of(repeatLeft(), crotchet()));
    }

    static Stream<SearchCase> cases() {
        return Stream.of(
            new SearchCase("Tab crosses the line break, past a rest that can bear no syllable",
                List.of(List.of(crotchet()), List.of(crotchetRest(), crotchet())),
                FIRST_NOTE, Direction.NEXT, AtRepeat.CROSS, SECOND_OF_SECOND_LINE),
            new SearchCase("Tab crosses a repeat on either side of the line break",
                linesAroundARepeat(), FIRST_NOTE, Direction.NEXT, AtRepeat.CROSS, SECOND_OF_SECOND_LINE),
            new SearchCase("Tab ends at the end of the song",
                List.of(List.of(crotchet())), FIRST_NOTE, Direction.NEXT, AtRepeat.CROSS, null),
            new SearchCase("Shift-Tab crosses the line break, past a rest that can bear no syllable",
                List.of(List.of(crotchet(), crotchetRest()), List.of(crotchet())),
                FIRST_OF_SECOND_LINE, Direction.PREVIOUS, AtRepeat.CROSS, FIRST_NOTE),
            new SearchCase("Shift-Tab crosses a repeat on either side of the line break",
                linesAroundARepeat(), SECOND_OF_SECOND_LINE, Direction.PREVIOUS, AtRepeat.CROSS, FIRST_NOTE),
            new SearchCase("Shift-Tab ends at the start of the song",
                List.of(List.of(crotchet())), FIRST_NOTE, Direction.PREVIOUS, AtRepeat.CROSS, null),
            new SearchCase("forward, a chain crosses the line break, past a rest that can bear no syllable",
                List.of(List.of(crotchet()), List.of(crotchetRest(), crotchet())),
                FIRST_NOTE, Direction.NEXT, AtRepeat.STOP, SECOND_OF_SECOND_LINE),
            new SearchCase("forward, a chain crosses an empty line",
                linesAroundAnEmptyLine(), FIRST_NOTE, Direction.NEXT, AtRepeat.STOP, FIRST_OF_THIRD_LINE),
            new SearchCase("forward, a repeat opening the next line ends the chain",
                List.of(List.of(crotchet()), List.of(repeatLeft(), crotchet())),
                FIRST_NOTE, Direction.NEXT, AtRepeat.STOP, null),
            new SearchCase("forward, a repeat closing the line ends the chain",
                List.of(List.of(crotchet(), repeatRight()), List.of(crotchet())),
                FIRST_NOTE, Direction.NEXT, AtRepeat.STOP, null),
            new SearchCase("forward, the end of the song ends the chain",
                List.of(List.of(crotchet())), FIRST_NOTE, Direction.NEXT, AtRepeat.STOP, null),
            new SearchCase("backward, a chain crosses the line break, past a rest that can bear no syllable",
                List.of(List.of(crotchet(), crotchetRest()), List.of(crotchet())),
                FIRST_OF_SECOND_LINE, Direction.PREVIOUS, AtRepeat.STOP, FIRST_NOTE),
            new SearchCase("backward, a chain crosses an empty line",
                linesAroundAnEmptyLine(), FIRST_OF_THIRD_LINE, Direction.PREVIOUS, AtRepeat.STOP, FIRST_NOTE),
            new SearchCase("backward, a repeat closing the line before ends the chain",
                List.of(List.of(crotchet(), repeatRight()), List.of(crotchet())),
                FIRST_OF_SECOND_LINE, Direction.PREVIOUS, AtRepeat.STOP, null),
            new SearchCase("backward, a repeat opening its own line ends the chain",
                List.of(List.of(crotchet()), List.of(repeatLeft(), crotchet())),
                SECOND_OF_SECOND_LINE, Direction.PREVIOUS, AtRepeat.STOP, null),
            new SearchCase("backward, the start of the song ends the chain",
                List.of(List.of(crotchet())), FIRST_NOTE, Direction.PREVIOUS, AtRepeat.STOP, null)
        );
    }

    @Test
    void testTheCasesHoldEveryDirectionWithEveryRepeatBehavior() {
        var held = cases().map(testCase -> new Pairing(testCase.direction(), testCase.atRepeat())).distinct().toList();
        var every = Stream.of(Direction.values())
                          .flatMap(direction -> Stream.of(AtRepeat.values()).map(atRepeat -> new Pairing(direction, atRepeat)))
                          .toList();

        assertThat(held).containsExactlyInAnyOrderElementsOf(every);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("cases")
    void testASyllableSlotSearchLandsOnTheSlotTheRepeatBehaviorAllows(SearchCase testCase) {
        var song = songOfLines(testCase.lines());
        var expected = testCase.expected();

        var landed = testCase.direction().from(testCase.from().in(song), testCase.atRepeat());

        assertThat(landed).isEqualTo(expected == null ? null : expected.in(song));
    }
}
