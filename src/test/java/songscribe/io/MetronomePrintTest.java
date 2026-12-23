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

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.TempoMarking;
import songscribe.io.MetronomePrint.PrintedMarking;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link MetronomePrint#marking}: the marking a file's description and its print flag state. The
 * table is every flag against every shape a description can take: none, text, padded text, and
 * whitespace alone.
 */
class MetronomePrintTest extends UnitTest {

    private static final String TEXT = "Allegro";

    /**
     * @param description         the case, as the test's display name
     * @param print               the file's flag
     * @param statedDescription   the description the file states
     * @param expectedMarking     the marking that results
     * @param expectedRepaired    whether the answer says that it repaired the pair
     */
    private record MarkingCase(
        String description,
        MetronomePrint print,
        String statedDescription,
        TempoMarking expectedMarking,
        boolean expectedRepaired
    ) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("markingCases")
    void testTheFlagAndTheDescriptionStateTheMarkingAndWhetherItIsRepaired(MarkingCase testCase) {
        var printed = testCase.print().marking(testCase.statedDescription());

        assertThat(printed).isEqualTo(new PrintedMarking(testCase.expectedMarking(), testCase.expectedRepaired()));
    }

    static Stream<MarkingCase> markingCases() {
        return Stream.of(
            new MarkingCase("shown, no description", MetronomePrint.SHOWN, "",
                new TempoMarking.Metronome(""), false),
            new MarkingCase("shown, a description", MetronomePrint.SHOWN, TEXT,
                new TempoMarking.Metronome(TEXT), false),
            new MarkingCase("shown, a padded description is stripped", MetronomePrint.SHOWN, "  " + TEXT + " ",
                new TempoMarking.Metronome(TEXT), false),
            new MarkingCase("shown, whitespace alone is no description", MetronomePrint.SHOWN, "   ",
                new TempoMarking.Metronome(""), false),
            new MarkingCase("hidden, a description draws as text only", MetronomePrint.HIDDEN, TEXT,
                new TempoMarking.TextOnly(TEXT), false),
            new MarkingCase("hidden, a padded description is stripped", MetronomePrint.HIDDEN, "  " + TEXT + " ",
                new TempoMarking.TextOnly(TEXT), false),
            new MarkingCase("hidden, no description is shown and repaired", MetronomePrint.HIDDEN, "",
                new TempoMarking.Metronome(""), true),
            new MarkingCase("hidden, a no-break space alone is shown and repaired", MetronomePrint.HIDDEN, "\u00A0",
                new TempoMarking.Metronome(""), true),
            new MarkingCase("hidden, whitespace alone is shown and repaired", MetronomePrint.HIDDEN, "   ",
                new TempoMarking.Metronome(""), true)
        );
    }

    @Test
    void testCasesCoverEveryFlag() {
        assertThat(markingCases().map(MarkingCase::print).distinct())
            .containsExactlyInAnyOrderElementsOf(Arrays.asList(MetronomePrint.values()));
    }
}
