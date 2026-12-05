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

import org.jspecify.annotations.Nullable;

import songscribe.lint.LintMark;

/**
 * One row of the Messages panel, as the user reads it.
 */
public sealed interface ReportRow permits ReportRow.ChangeRow, ReportRow.LintRow {

    String heading();

    /** {@code null} when it names none. */
    @Nullable String location();

    String description();

    /**
     * A change the song made on its own.
     *
     * @param location {@code null} for a change with no place
     */
    record ChangeRow(String heading, @Nullable String location, String description) implements ReportRow { }

    /**
     * A lint finding.
     *
     * @param mark the mark of the finding in the score
     */
    record LintRow(String heading, String location, String description, LintMark mark) implements ReportRow { }
}
