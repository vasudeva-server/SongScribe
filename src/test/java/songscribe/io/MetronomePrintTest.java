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
package songscribe.io;

import java.util.Arrays;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.TempoMarking;
import songscribe.io.MetronomePrint.PrintedMarking;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link MetronomePrint#marking}: the marking a file's description and its print flag state. The
 * table is every flag against every shape of description.
 */
class MetronomePrintTest extends UnitTest {

    private static final String TEXT = "Allegro";

    /**
     * @param description the shape, as part of the test's display name
     * @param stated      the description the file states
     * @param stored      the description that the resulting marking holds
     */
    private record Shape(String description, String stated, String stored) {}

    /**
     * @param description the case, as the test's display name
     * @param print       the file's flag
     * @param shape       the description the file states
     */
    private record MarkingCase(String description, MetronomePrint print, Shape shape) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("markingCases")
    void testTheFlagAndTheDescriptionStateTheMarkingAndWhetherItIsRepaired(MarkingCase testCase) {
        var shape = testCase.shape();

        var expected = switch (testCase.print()) {
            case SHOWN -> new PrintedMarking(new TempoMarking.Metronome(shape.stored()), false);
            case HIDDEN -> shape.stored().isEmpty()
                ? new PrintedMarking(new TempoMarking.Metronome(""), true)
                : new PrintedMarking(new TempoMarking.TextOnly(shape.stored()), false);
        };

        assertThat(testCase.print().marking(shape.stated())).isEqualTo(expected);
    }

    static Stream<MarkingCase> markingCases() {
        var shapes = Stream.of(
            new Shape("an empty description", "", ""),
            new Shape("spaces alone", "   ", ""),
            new Shape("a no-break space alone", "\u00A0", ""),
            new Shape("text", TEXT, TEXT)
        ).toList();

        return Arrays.stream(MetronomePrint.values()).flatMap(print -> shapes.stream()
            .map(shape -> new MarkingCase(print + ", " + shape.description(), print, shape)));
    }
}
