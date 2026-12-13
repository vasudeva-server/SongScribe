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

/**
 * The entries of a {@link ChangeReport} under one heading, for tests that assert what a load or an
 * edit reported.
 */
public final class ReportedChanges {

    private ReportedChanges() {
    }

    /** The line each entry under {@code heading} names, in the order recorded. */
    public static List<LineRange> linesReportedUnder(ChangeReport report, ChangeHeading heading) {
        return under(report, heading).map(ReportedChange::where).toList();
    }

    /** The text of the reason each entry under {@code heading} gives, in the order recorded. */
    public static List<String> reasonsReportedUnder(ChangeReport report, ChangeHeading heading) {
        return under(report, heading).map(change -> change.reason().text()).toList();
    }

    private static Stream<ReportedChange> under(ChangeReport report, ChangeHeading heading) {
        return report.changes().stream().filter(change -> change.heading() == heading);
    }
}
