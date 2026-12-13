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

package songscribe.report;

import java.util.List;
import java.util.Objects;
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReport;
import songscribe.dom.LineRange;
import songscribe.dom.ReportedChange;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.dom.SongFactory;
import songscribe.lint.LintFinding;
import songscribe.lint.LintReport;
import songscribe.lint.Linter;
import songscribe.report.ReportRow.ChangeRow;
import songscribe.report.ReportRow.LintRow;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * {@link ReportRows#of}: the order of the rows, and the location each row names.
 */
class ReportRowsTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int THIRD_LINE = 2;

    private static final LineRange ON_THE_THIRD_LINE = new LineRange(THIRD_LINE, THIRD_LINE);
    private static final LineRange FROM_THE_FIRST_LINE_TO_THE_SECOND = new LineRange(FIRST_LINE, SECOND_LINE);
    private static final LineRange ON_THE_FIRST_LINE = new LineRange(FIRST_LINE, FIRST_LINE);

    /**
     * Changes in report order, each named by its description. The report order is not the row
     * order: it mixes places and no places, and puts a later line before an earlier one.
     */
    private static final ChangeReport MIXED_CHANGES = new ChangeReport(List.of(
        change("third line, first reported", ON_THE_THIRD_LINE),
        change("no place, first reported", null),
        change("first two lines", FROM_THE_FIRST_LINE_TO_THE_SECOND),
        change("third line, second reported", ON_THE_THIRD_LINE),
        change("no place, second reported", null),
        change("first line", ON_THE_FIRST_LINE)
    ));

    /** The descriptions of {@link #MIXED_CHANGES} in the order their rows must take. */
    private static final List<String> MIXED_CHANGES_IN_ROW_ORDER = List.of(
        "no place, first reported",
        "no place, second reported",
        "first two lines",
        "first line",
        "third line, first reported",
        "third line, second reported"
    );

    private record LocationCase(String description, @Nullable LineRange where, @Nullable String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    @Test
    void testEveryChangeRowComesBeforeEveryLintRow() {
        var song = songWithFindings();
        var rows = ReportRows.of(song, lintReportOf(song), MIXED_CHANGES).rows();
        var changeRowCount = MIXED_CHANGES.changes().size();

        assertThat(rows).as("the song has findings").hasSizeGreaterThan(changeRowCount);
        assertThat(rows.subList(0, changeRowCount)).allMatch(ChangeRow.class::isInstance);
        assertThat(rows.subList(changeRowCount, rows.size())).allMatch(LintRow.class::isInstance);
    }

    @Test
    void testChangesWithNoPlaceComeFirstAndTheOthersFollowByFirstLine() {
        var rows = rowsWithNoFindings(MIXED_CHANGES);
        var firstLines = rows.stream()
                             .map(row -> placeOf(row.description()))
                             .map(where -> where == null ? null : where.firstIndex())
                             .toList();

        assertThat(firstLines).containsExactly(null, null, FIRST_LINE, FIRST_LINE, THIRD_LINE, THIRD_LINE);
    }

    @Test
    void testChangesTheOrderDoesNotSeparateKeepTheReportOrder() {
        var rows = rowsWithNoFindings(MIXED_CHANGES);

        assertThat(rows).extracting(ReportRow::description).containsExactlyElementsOf(MIXED_CHANGES_IN_ROW_ORDER);
    }

    @Test
    void testLintRowsKeepTheOrderOfTheLintReport() {
        var song = songWithFindings();
        var lintReport = lintReportOf(song);
        var findingMarks = lintReport.findings().stream().map(LintFinding::mark).toList();
        var rowMarks = ReportRows.of(song, lintReport, ChangeReport.EMPTY).rows().stream()
                                 .map(row -> ((LintRow) row).mark())
                                 .toList();

        assertThat(findingMarks).as("the song has more than one finding").hasSizeGreaterThan(1);
        assertThat(rowMarks).containsExactlyElementsOf(findingMarks);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("changeLocationCases")
    void testAChangeRowNamesTheLinesOfItsChangeCountedFromOne(LocationCase testCase) {
        var report = new ChangeReport(List.of(change(testCase.description(), testCase.where())));
        var row = rowsWithNoFindings(report).getFirst();

        assertThat(row.location()).isEqualTo(testCase.expected());
    }

    static Stream<LocationCase> changeLocationCases() {
        return Stream.of(
            new LocationCase("a change with no place names none", null, null),
            new LocationCase("a change on one line names that line",
                ON_THE_THIRD_LINE, Strings.get(Strings.REPORT_LOCATION_LINE, THIRD_LINE + 1)),
            new LocationCase("a change over several lines names the first and the last",
                FROM_THE_FIRST_LINE_TO_THE_SECOND,
                Strings.get(Strings.REPORT_LOCATION_LINE_RANGE, FIRST_LINE + 1, SECOND_LINE + 1))
        );
    }

    @Test
    void testALintRowNamesTheLineAndElementOfItsMarkCountedFromOne() {
        var song = songWithFindings();
        var lintRows = ReportRows.of(song, lintReportOf(song), ChangeReport.EMPTY).rows();

        assertThat(lintRows).as("the song has findings").isNotEmpty();

        for (var row : lintRows) {
            var element = ((LintRow) row).mark().element();
            var expected = locationOf(song, element);

            assertThat(row.location()).as("the row of the mark on %s", element).isEqualTo(expected);
        }
    }

    /**
     * @return a song of two lines, with a finding on each line
     */
    private static Song songWithFindings() {
        return SongFactory.buildSong(
            line -> {
                line.append(crotchet());
                line.append(crotchet());
            },
            line -> line.append(crotchet())
        );
    }

    private static LintReport lintReportOf(Song song) {
        return new Linter(song, Script.LATIN).getReport(Script.LATIN);
    }

    private static List<ReportRow> rowsWithNoFindings(ChangeReport changes) {
        return ReportRows.of(new Song(SongFactory.TEST_LINE_WIDTH), LintReport.EMPTY, changes).rows();
    }

    /**
     * The element location the user reads for {@code element}, found by identity in the lines of
     * {@code song}.
     */
    private static String locationOf(Song song, Object element) {
        for (var lineIndex = 0; lineIndex < song.lineCount(); lineIndex++) {
            var elements = song.getLine(lineIndex).getElements();

            for (var elementIndex = 0; elementIndex < elements.size(); elementIndex++) {
                //noinspection ObjectEquality
                if (elements.get(elementIndex) == element) {
                    return Strings.get(Strings.REPORT_LOCATION_ELEMENT, lineIndex + 1, elementIndex + 1);
                }
            }
        }

        throw new IllegalArgumentException("not an element of the song: " + element);
    }

    private static ReportedChange change(String description, @Nullable LineRange where) {
        return new ReportedChange(ChangeHeading.BEAMS_REMOVED, description, where);
    }

    private static @Nullable LineRange placeOf(String description) {
        return MIXED_CHANGES.changes().stream()
                            .filter(change -> change.description().equals(description))
                            .map(ReportedChange::where)
                            .filter(Objects::nonNull)
                            .findFirst()
                            .orElse(null);
    }
}
