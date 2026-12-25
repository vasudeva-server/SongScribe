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

import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;

/**
 * Where {@link ChangeReport.Builder#build()} says a change was made: the line and element indices
 * of the song as it stands when the report is built, not as it stood when the change was recorded.
 */
class ChangeReportResolutionTest extends UnitTest {

    private static final String NO_NOTES = "";

    private static final int FIRST_LINE = 0;

    private static final int SECOND_LINE = 1;

    private static final int THIRD_LINE = 2;

    private static final int SECOND_ELEMENT = 1;

    /**
     * @param recordedFirst the index, in the fixture, of the first line the change names
     * @param recordedLast the index, in the fixture, of the last line the change names
     * @param edit what the song undergoes between the recording and the build
     */
    private record ResolutionCase(
        String description, int recordedFirst, int recordedLast, Consumer<Song> edit, LineRange expected
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<ResolutionCase> resolutionCases() {
        return Stream.of(
            new ResolutionCase(
                "a line inserted in front of the recorded line moves the index up",
                FIRST_LINE, FIRST_LINE,
                song -> song.insertEmptyLine(FIRST_LINE),
                ReportedChanges.onLine(SECOND_LINE)),
            new ResolutionCase(
                "a line removed in front of the recorded line moves the index down",
                SECOND_LINE, SECOND_LINE,
                song -> song.deleteLine(FIRST_LINE),
                ReportedChanges.onLine(FIRST_LINE)),
            new ResolutionCase(
                "a line inserted in front of two recorded lines moves both indices up",
                FIRST_LINE, SECOND_LINE,
                song -> song.insertEmptyLine(FIRST_LINE),
                new LineRange(SECOND_LINE, THIRD_LINE)));
    }

    @ParameterizedTest
    @MethodSource("resolutionCases")
    void testAnEntryReportsTheIndicesOfItsLinesAtBuildTime(ResolutionCase testCase) {
        var song = songOfEmptyLines();
        var builder = new ChangeReport.Builder();
        var where = new ChangeLines(song.getLine(testCase.recordedFirst()), song.getLine(testCase.recordedLast()));

        builder.record(RecordedChange.tieRemoved(Tie.Judgment.Reason.NOT_HELD, where));
        song.withoutMutationTracking(() -> testCase.edit().accept(song));

        var reported = builder.build().changes();

        assertThat(reported).singleElement()
            .extracting(ReportedChange::where)
            .isEqualTo(testCase.expected());
    }

    @Test
    void testAnEntryOnAnElementReportsTheIndicesOfTheElementAndItsLineAtBuildTime() {
        var song = SongFactory.buildSong(line -> {
            line.append(crotchet());
            line.append(crotchet());
        });
        var builder = new ChangeReport.Builder();

        builder.record(RecordedChange.noteMovedBack(
            ElementInLine.at(song.getLine(FIRST_LINE), SECOND_ELEMENT), NoteOffsetLimits.Cause.BEAM));
        song.withoutMutationTracking(() -> song.insertEmptyLine(FIRST_LINE));

        var reported = builder.build().changes();

        assertThat(reported).singleElement()
            .extracting(ReportedChange::where)
            .isEqualTo(new ElementLocation(SECOND_LINE, SECOND_ELEMENT));
    }

    @Test
    void testAnEntryWithNoPlaceHasNoLineRange() {
        var builder = new ChangeReport.Builder();

        builder.record(RecordedChange.accidentalsConverted());

        var reported = builder.build().changes();

        assertThat(reported).singleElement()
            .extracting(ReportedChange::where)
            .isNull();
    }

    private static Song songOfEmptyLines() {
        return SongFactory.compactSong(Key.NO_ACCIDENTALS, NO_NOTES, NO_NOTES);
    }
}
