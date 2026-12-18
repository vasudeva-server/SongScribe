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

package songscribe.ui.component;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ChangeReport;
import songscribe.dom.ReportedChange;
import songscribe.dom.Script;
import songscribe.dom.SongFactory;
import songscribe.lint.Linter;
import songscribe.report.ReportRows;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * {@link ReportStatus#from}: a lint row outranks a change row, and the status is empty only when there is no row.
 */
class ReportStatusTest extends UnitTest {

    private static final ChangeReport ONE_CHANGE = new ChangeReport(
        List.of(new ReportedChange(ChangeHeading.BEAMS_REMOVED, ChangeReason.General.BEAM_TIED_NOTES, null)));

    private static final SongFactory.LineBuilder NO_NOTES = line -> { };

    private static final SongFactory.LineBuilder ONE_UNSUNG_NOTE = line -> line.append(crotchet());

    private record StatusCase(
        String description,
        SongFactory.LineBuilder line,
        ChangeReport changes,
        ReportStatus expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("statusCases")
    void testStatusNamesTheMostUrgentKindOfRow(StatusCase testCase) {
        var song = SongFactory.buildSong(testCase.line());
        var lintReport = new Linter(song).getReport(Script.LATIN);

        assertThat(ReportStatus.from(ReportRows.from(lintReport, testCase.changes()))).isEqualTo(testCase.expected());
    }

    static Stream<StatusCase> statusCases() {
        return Stream.of(
            new StatusCase("no lint row and no change row is empty",
                NO_NOTES, ChangeReport.EMPTY, ReportStatus.EMPTY),
            new StatusCase("a change row with no lint row is changes",
                NO_NOTES, ONE_CHANGE, ReportStatus.CHANGES),
            new StatusCase("a lint row with no change row is findings",
                ONE_UNSUNG_NOTE, ChangeReport.EMPTY, ReportStatus.FINDINGS),
            new StatusCase("a lint row with a change row is findings",
                ONE_UNSUNG_NOTE, ONE_CHANGE, ReportStatus.FINDINGS)
        );
    }

    @Test
    void testCasesCoverEveryStatus() {
        assertThat(statusCases().map(StatusCase::expected).distinct())
            .containsExactlyInAnyOrder(ReportStatus.values());
    }
}
