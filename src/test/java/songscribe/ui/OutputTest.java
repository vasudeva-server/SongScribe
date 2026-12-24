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

package songscribe.ui;

import java.util.stream.Stream;
import javax.swing.JPanel;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Script;
import songscribe.dom.SongFactory;
import songscribe.dom.SongTitle;
import songscribe.lint.LintReport;
import songscribe.lint.Linter;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;

/** Dialogs are suppressed in a unit test. */
class OutputTest extends UnitTest {

    private enum Title {
        NONE(""),
        SOME("Aspiration");

        private final String text;

        Title(String text) {
            this.text = text;
        }
    }

    private enum Findings {
        NONE,
        SOME
    }

    private record ConfirmCase(Output output, Title title, Findings findings, boolean allowed) {}

    private static Stream<ConfirmCase> confirmCases() {
        return Stream.of(
            new ConfirmCase(Output.SAVE, Title.SOME, Findings.NONE, true),
            new ConfirmCase(Output.SAVE, Title.SOME, Findings.SOME, true),
            new ConfirmCase(Output.SAVE, Title.NONE, Findings.NONE, false),
            new ConfirmCase(Output.SAVE, Title.NONE, Findings.SOME, false),
            new ConfirmCase(Output.PRINT, Title.SOME, Findings.NONE, true),
            new ConfirmCase(Output.PRINT, Title.SOME, Findings.SOME, false),
            new ConfirmCase(Output.PRINT, Title.NONE, Findings.NONE, true),
            new ConfirmCase(Output.PRINT, Title.NONE, Findings.SOME, false));
    }

    @Test
    void testCasesCoverEveryOutputTitleAndReport() {
        assertThat(confirmCases().map(c -> c.output().name() + c.title() + c.findings()).distinct())
            .hasSize(Output.values().length * Title.values().length * Findings.values().length);
    }

    @ParameterizedTest
    @MethodSource("confirmCases")
    void testATitleRefusalStandsWhereALintFindingWouldAllowTheOutput(ConfirmCase testCase) {
        var report = reportWith(testCase.findings());

        assertThat(testCase.output().confirm(new JPanel(), new SongTitle(testCase.title().text), report))
            .isEqualTo(testCase.allowed());
    }

    private static LintReport reportWith(Findings findings) {
        // A note with no lyric is a finding.
        var song = findings == Findings.SOME
            ? SongFactory.buildSong(line -> line.append(crotchet()))
            : SongFactory.buildSong(line -> {});
        var report = new Linter(song).getReport(Script.LATIN);

        assertThat(report.isEmpty()).isEqualTo(findings == Findings.NONE);

        return report;
    }
}
