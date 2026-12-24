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

import java.util.function.Function;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The description that a {@link TempoMarking} of every kind stores.
 */
class TempoMarkingTest extends UnitTest {

    private static final String TEXT = "Allegro";

    /**
     * @param description the kind of marking, as the test's display name
     * @param create      makes a marking of that kind from a description
     */
    private record KindCase(String description, Function<String, TempoMarking> create) {}

    @ParameterizedTest(name = "{0}")
    @MethodSource("kindCases")
    void testAPaddedDescriptionIsStoredWithoutTheSurroundingWhitespace(KindCase testCase) {
        var marking = testCase.create().apply("  " + TEXT + " ");

        assertThat(marking.description()).isEqualTo(TEXT);
    }

    static Stream<KindCase> kindCases() {
        return Stream.of(
            new KindCase("a metronome", TempoMarking.Metronome::new),
            new KindCase("text only", TempoMarking.TextOnly::new)
        );
    }

    @Test
    void testCasesCoverEveryKindOfMarking() {
        assertThat(kindCases().<Class<?>>map(kind -> kind.create().apply(TEXT).getClass()))
            .containsExactlyInAnyOrder(TempoMarking.class.getPermittedSubclasses());
    }
}
