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
import songscribe.dom.Song;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * What {@link LintReport} promises across its rules: the order of {@link LintReport#findings()}, one
 * every finding behind one mark, and which findings block playback with
 * repeats.
 */
class LintReportTest extends UnitTest {

    /** A finding as a test reads it: its rule, and where its element sits in song order. */
    private record Placed(LintRule rule, int position) {
    }

    private record OrderCase(String description, List<String> notations, List<Placed> expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<OrderCase> orderCases() {
        return Stream.of(
            // Every note lacks a lyric, and the second :| closes no section. The second finding of the
            // first line stands later in its line than the first finding of the second line, so comparing
            // the position before the line gives another order. BALANCED_REPEATS is declared before
            // COMPLETE_LYRICS, so declaration order would list it first.
            new OrderCase("findings of different rules come in song order",
                List.of("N N", "N :| :|"),
                List.of(
                    new Placed(LintRule.COMPLETE_LYRICS, 0),
                    new Placed(LintRule.COMPLETE_LYRICS, 1),
                    new Placed(LintRule.COMPLETE_LYRICS, 2),
                    new Placed(LintRule.BALANCED_REPEATS, 4))),
            // The second :| closes no section and carries a Fine that nothing refers to.
            new OrderCase("findings on one element come in rule declaration order",
                List.of("N :| :|@Fine N"),
                List.of(
                    new Placed(LintRule.COMPLETE_LYRICS, 0),
                    new Placed(LintRule.BALANCED_REPEATS, 2),
                    new Placed(LintRule.BALANCED_FINE, 2),
                    new Placed(LintRule.COMPLETE_LYRICS, 3))));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("orderCases")
    void testFindingsComeInTheirOrder(OrderCase testCase) {
        var song = LintSongs.song(testCase.notations().toArray(String[]::new));

        assertThat(placedFindings(song)).containsExactlyElementsOf(testCase.expected());
    }

    @Test
    void testFindingsThatShareAMarkAreAllFoundAtItInTheOrderOfTheirReasons() {
        // The Fine on a note is not on a bar and is not referenced: two findings, one annotation mark.
        var song = LintSongs.song("N@Fine | N |");
        var report = LintReport.from(song, Script.LATIN);
        var note = song.getLine(0).getElement(0);
        var mark = new LintMark.FlaggedAnnotation(note);

        assertThat(report.findingsAt(mark)).extracting(LintFinding::reason)
            .containsExactly(LintReason.FINE_NOT_ON_BAR, LintReason.FINE_NOT_REFERENCED);
    }

    private record BlockCase(LintRule rule, boolean blocks, String notation) {
    }

    static Stream<BlockCase> blockCases() {
        return Stream.of(
            new BlockCase(LintRule.BALANCED_REPEATS, true, "|: N"),
            new BlockCase(LintRule.COMPLETE_LYRICS, false, "N"),
            new BlockCase(LintRule.BALANCED_FINE, false, "N |@Fine N |"));
    }

    @Test
    void testBlockCasesCoverEveryRule() {
        assertThat(blockCases().map(BlockCase::rule)).containsExactlyInAnyOrder(LintRule.values());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("blockCases")
    void testOnlyAFindingOfTheRepeatRuleBlocksPlaybackWithRepeats(BlockCase testCase) {
        var report = LintReport.from(LintSongs.song(testCase.notation()), Script.LATIN);

        assertThat(report.findings()).as("the song reaches the rule")
            .anyMatch(finding -> finding.rule() == testCase.rule());
        assertThat(report.blocksPlaybackWithRepeats()).isEqualTo(testCase.blocks());
    }

    private static List<Placed> placedFindings(Song song) {
        return LintReport.from(song, Script.LATIN)
                         .findings()
                         .stream()
                         .map(finding -> new Placed(finding.rule(), LintSongs.positionOf(song, finding.element())))
                         .toList();
    }
}
