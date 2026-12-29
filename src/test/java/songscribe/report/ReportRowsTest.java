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
import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ChangeReport;
import songscribe.dom.EditRelay;
import songscribe.dom.ElementLocation;
import songscribe.dom.LineRange;
import songscribe.dom.ReportedChange;
import songscribe.dom.ReportedPlace;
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
 * The rows of the Messages panel: the order {@link ReportRows#from} gives them, and the location
 * each row names.
 */
class ReportRowsTest extends UnitTest {

    private static final int FIRST_LINE = 0;
    private static final int SECOND_LINE = 1;
    private static final int THIRD_LINE = 2;

    private static final int THIRD_ELEMENT = 2;

    private static final LineRange ON_THE_THIRD_LINE = new LineRange(THIRD_LINE, THIRD_LINE);
    private static final LineRange FROM_THE_FIRST_LINE_TO_THE_SECOND = new LineRange(FIRST_LINE, SECOND_LINE);
    private static final LineRange ON_THE_FIRST_LINE = new LineRange(FIRST_LINE, FIRST_LINE);
    private static final ElementLocation ON_AN_ELEMENT_OF_THE_SECOND_LINE = new ElementLocation(SECOND_LINE, THIRD_ELEMENT);

    private static final ReportedChange THIRD_LINE_FIRST_REPORTED =
        change(ChangeReason.General.BEAM_TIED_NOTES, ON_THE_THIRD_LINE);
    private static final ReportedChange NO_PLACE_FIRST_REPORTED =
        change(ChangeReason.General.BEAM_NOT_BEAMABLE, null);
    private static final ReportedChange FIRST_TWO_LINES =
        change(ChangeReason.General.BEAM_TOO_FEW_NOTES, FROM_THE_FIRST_LINE_TO_THE_SECOND);
    private static final ReportedChange THIRD_LINE_SECOND_REPORTED =
        change(ChangeReason.General.BEAM_UNBEAMABLE_ELEMENT, ON_THE_THIRD_LINE);
    private static final ReportedChange NO_PLACE_SECOND_REPORTED =
        change(ChangeReason.General.ENDPOINT_DELETED, null);
    private static final ReportedChange ONLY_THE_FIRST_LINE =
        change(ChangeReason.General.REPLACED, ON_THE_FIRST_LINE);
    private static final ReportedChange AN_ELEMENT_OF_THE_SECOND_LINE =
        change(ChangeReason.General.BEAMED_NOTE_TOO_CLOSE, ON_AN_ELEMENT_OF_THE_SECOND_LINE);

    /**
     * Changes in report order. The report order is not the row order: it mixes places and no
     * places, and puts a later line before an earlier one.
     */
    private static final ChangeReport MIXED_CHANGES = new ChangeReport(List.of(
        THIRD_LINE_FIRST_REPORTED,
        AN_ELEMENT_OF_THE_SECOND_LINE,
        NO_PLACE_FIRST_REPORTED,
        FIRST_TWO_LINES,
        THIRD_LINE_SECOND_REPORTED,
        NO_PLACE_SECOND_REPORTED,
        ONLY_THE_FIRST_LINE
    ));

    /** The changes of {@link #MIXED_CHANGES} in the order their rows must take. */
    private static final List<ReportedChange> MIXED_CHANGES_IN_ROW_ORDER = List.of(
        NO_PLACE_FIRST_REPORTED,
        NO_PLACE_SECOND_REPORTED,
        FIRST_TWO_LINES,
        ONLY_THE_FIRST_LINE,
        AN_ELEMENT_OF_THE_SECOND_LINE,
        THIRD_LINE_FIRST_REPORTED,
        THIRD_LINE_SECOND_REPORTED
    );

    private record LocationCase(String description, @Nullable ReportedPlace where, @Nullable String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    @Test
    void testEveryChangeRowComesBeforeEveryLintRow() {
        var song = songWithFindings();
        var rows = ReportRows.from(lintReportOf(song), MIXED_CHANGES).rows();
        var changeRowCount = MIXED_CHANGES.changes().size();

        assertThat(rows).as("the song has findings").hasSizeGreaterThan(changeRowCount);
        assertThat(rows.subList(0, changeRowCount)).hasOnlyElementsOfType(ChangeRow.class);
        assertThat(rows.subList(changeRowCount, rows.size())).hasOnlyElementsOfType(LintRow.class);
    }

    @Test
    void testChangeRowsWithNoPlaceComeFirstThenByFirstLineAndTiesKeepTheReportOrder() {
        var song = EditRelay.blankSong(SongFactory.TEST_LINE_WIDTH);
        var rows = ReportRows.from(lintReportOf(song), MIXED_CHANGES).rows();
        var changes = rows.stream().map(row -> ((ChangeRow) row).change()).toList();

        assertThat(changes).containsExactlyElementsOf(MIXED_CHANGES_IN_ROW_ORDER);
    }

    @Test
    void testLintRowsKeepTheOrderOfTheLintReport() {
        var song = songWithFindings();
        var lintReport = lintReportOf(song);
        var findingMarks = lintReport.findings().stream().map(LintFinding::mark).toList();
        var rowMarks = lintRowsOf(lintReport).stream().map(LintRow::mark).toList();

        assertThat(findingMarks).as("the song has more than one finding").hasSizeGreaterThan(1);
        assertThat(rowMarks).containsExactlyElementsOf(findingMarks);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("changeLocationCases")
    void testAChangeRowNamesThePlaceOfItsChangeCountedFromOne(LocationCase testCase) {
        var row = new ChangeRow(change(ChangeReason.General.REPLACED, testCase.where()));

        assertThat(row.location()).isEqualTo(testCase.expected());
    }

    static Stream<LocationCase> changeLocationCases() {
        return Stream.of(
            new LocationCase("a change with no place names none", null, null),
            new LocationCase("a change on one line names that line",
                ON_THE_THIRD_LINE, Strings.REPORT_LOCATION_LINE.format( ON_THE_THIRD_LINE.firstLineNumber())),
            new LocationCase("a change over several lines names the first and the last",
                FROM_THE_FIRST_LINE_TO_THE_SECOND,
                Strings.REPORT_LOCATION_LINE_RANGE.format(
                    FROM_THE_FIRST_LINE_TO_THE_SECOND.firstLineNumber(),
                    FROM_THE_FIRST_LINE_TO_THE_SECOND.lastLineNumber())),
            new LocationCase("a change on an element names the element and its line",
                ON_AN_ELEMENT_OF_THE_SECOND_LINE, locationOf(ON_AN_ELEMENT_OF_THE_SECOND_LINE))
        );
    }

    @Test
    void testALintRowNamesTheLineAndElementOfItsFindingsPlaceCountedFromOne() {
        var song = songWithFindings();
        var lintRows = lintRowsOf(lintReportOf(song));

        assertThat(lintRows).as("the song has findings").isNotEmpty();

        for (var row : lintRows) {
            var place = row.finding().location();
            var expected = locationOf(place);

            assertThat(row.location()).as("the row of the finding at %s", place).isEqualTo(expected);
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
        return new Linter(song).getReport(Script.LATIN);
    }

    private static List<LintRow> lintRowsOf(LintReport lintReport) {
        return ReportRows.from(lintReport, ChangeReport.EMPTY).rows().stream()
                         .<LintRow>mapMulti((row, sink) -> {
                             if (row instanceof LintRow lintRow) {
                                 sink.accept(lintRow);
                             }
                         })
                         .toList();
    }

    private static String locationOf(ElementLocation location) {
        return Strings.REPORT_LOCATION_ELEMENT.format( location.lineNumber(), location.elementNumber());
    }

    private static ReportedChange change(ChangeReason reason, @Nullable ReportedPlace where) {
        return new ReportedChange(ChangeHeading.BEAMS_REMOVED, reason, where);
    }
}
