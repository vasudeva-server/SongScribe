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

package songscribe.lint;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Script;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The findings {@link BalancedRepeatsCheck} makes from the {@code RepeatSections} model: none for
 * a balanced song, and one row for each kind of finding: a right repeat with no open section, an
 * opener never closed, and a nested opener. The
 * repeat rules themselves are stated by {@code RepeatSectionsTest}. A bar the check must flag
 * ends in {@code !} in the notation.
 */
class BalancedRepeatsCheckTest extends UnitTest {

    private record RepeatCase(String description, String notation, List<LintReason> reasons) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("repeatCases")
    void testFlagsExactlyTheBarsOfEachKindOfFinding(RepeatCase testCase) {
        var song = LintSongs.song(testCase.notation());

        var findings = new BalancedRepeatsCheck().check(song, Script.LATIN);

        assertThat(LintSongs.found(song, findings))
            .containsExactlyInAnyOrderElementsOf(
                LintSongs.expected(testCase.reasons(), testCase.notation()));
    }

    @Test
    void testCasesCoverEveryReasonOfTheRule() {
        var reasonsOfRule = Stream.of(LintReason.values())
            .filter(reason -> reason.rule() == LintRule.BALANCED_REPEATS)
            .toList();

        assertThat(repeatCases().flatMap(testCase -> testCase.reasons().stream()).distinct())
            .containsExactlyInAnyOrderElementsOf(reasonsOfRule);
    }

    static Stream<RepeatCase> repeatCases() {
        return Stream.of(
            new RepeatCase("a balanced song gives no finding",
                "N |: N :| N",
                List.of()),
            new RepeatCase("a right repeat after its section is closed is flagged as not opened",
                "|: N :| N :|!",
                List.of(LintReason.REPEAT_NOT_OPENED)),
            new RepeatCase("an opener with no right repeat after it is flagged as not closed",
                "|:! N",
                List.of(LintReason.REPEAT_NOT_CLOSED)),
            new RepeatCase("an opener inside an open section is flagged as nested",
                "|: |:! :| :|",
                List.of(LintReason.REPEAT_NESTED))
        );
    }
}
