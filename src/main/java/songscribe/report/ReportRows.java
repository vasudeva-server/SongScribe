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

import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

import songscribe.dom.ChangeReport;
import songscribe.dom.ReportedChange;
import songscribe.dom.ReportedPlace;
import songscribe.lint.LintReport;
import songscribe.report.ReportRow.ChangeRow;
import songscribe.report.ReportRow.LintRow;

/**
 * The report of a song to the user, as rows in reading order: what the song changed on its own
 * during the most recent edit, undo, redo or load, and what is wrong with the song now.
 */
public final class ReportRows {

    private static final Comparator<ReportedChange> CHANGE_ORDER = Comparator.comparing(
        ReportedChange::where, Comparator.nullsFirst(Comparator.comparingInt(ReportedPlace::firstLineIndex)));

    private final List<ReportRow> rows;

    private ReportRows(List<ReportRow> rows) {
        this.rows = List.copyOf(rows);
    }

    /**
     * @param changes the report of the most recent edit, undo, redo or load of the song
     * @return a {@link ChangeRow} for each change in {@code changes} and a {@link LintRow} for each
     *         finding in {@code lintReport}
     * @invariant every change row comes before every lint row
     * @invariant the change rows of changes with no place come first, and the others follow in
     *            ascending order of their first line
     * @invariant change rows that this order does not separate keep the order of {@code changes}
     * @invariant the lint rows keep the order of {@code lintReport}
     */
    public static ReportRows from(LintReport lintReport, ChangeReport changes) {
        var rows = new ArrayList<ReportRow>();

        // Stream.sorted is stable on an ordered stream.
        changes.changes().stream().sorted(CHANGE_ORDER).map(ChangeRow::new).forEach(rows::add);

        for (var finding : lintReport.findings()) {
            rows.add(new LintRow(finding));
        }

        return new ReportRows(rows);
    }

    /**
     * @return the rows; the list cannot be modified
     */
    public List<ReportRow> rows() {
        return rows;
    }
}
