/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.dom;

import java.util.List;
import java.util.stream.Stream;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The entries of a {@link ChangeReport} under one heading, for tests that assert what a load or an
 * edit reported.
 */
public final class ReportedChanges {

    /** A report of one change, for a test that needs a report that is not empty. */
    public static final ChangeReport ONE_CHANGE = new ChangeReport(
        List.of(new ReportedChange(ChangeHeading.BEAMS_REMOVED, ChangeReason.General.BEAM_TIED_NOTES, null)));

    private ReportedChanges() {
    }

    /** The place of a change that starts and ends on line {@code lineIndex}. */
    public static LineRange onLine(int lineIndex) {
        return new LineRange(lineIndex, lineIndex);
    }

    /**
     * Asserts that {@code reports} is one report of one entry, under {@code heading} and for
     * {@code reason}.
     *
     * @param reports the entries of each report delivered
     */
    public static void assertOnlyEntry(
        List<List<ReportedChange>> reports, ChangeHeading heading, ChangeReason reason
    ) {
        assertThat(reports).singleElement().satisfies(entries ->
            assertThat(entries).singleElement().satisfies(entry -> {
                assertThat(entry.heading()).isEqualTo(heading);
                assertThat(entry.reason()).isEqualTo(reason);
            }));
    }

    /** The place each entry under {@code heading} names, in the order recorded. */
    public static List<ReportedPlace> placesReportedUnder(ChangeReport report, ChangeHeading heading) {
        return under(report, heading).map(ReportedChange::where).toList();
    }

    /** The reason each entry under {@code heading} gives, in the order recorded. */
    public static List<ChangeReason> reasonsReportedUnder(ChangeReport report, ChangeHeading heading) {
        return under(report, heading).map(ReportedChange::reason).toList();
    }

    private static Stream<ReportedChange> under(ChangeReport report, ChangeHeading heading) {
        return report.changes().stream().filter(change -> change.heading() == heading);
    }
}
