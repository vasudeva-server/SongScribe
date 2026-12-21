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

import songscribe.Strings;
import songscribe.dom.ElementLocation;
import songscribe.dom.LineRange;
import songscribe.dom.ReportedChange;
import songscribe.lint.LintFinding;
import songscribe.lint.LintMark;

/**
 * One row of the Messages panel, as the user reads it.
 */
public sealed interface ReportRow permits ReportRow.ChangeRow, ReportRow.LintRow {

    String heading();

    /** {@code null} when it names none. */
    @Nullable String location();

    String description();

    private static String elementLocation(ElementLocation place) {
        return Strings.get(Strings.REPORT_LOCATION_ELEMENT, place.lineNumber(), place.elementNumber());
    }

    /**
     * A change the song made on its own.
     */
    record ChangeRow(ReportedChange change) implements ReportRow {

        @Override
        public String heading() {
            return change.heading().text();
        }

        /**
         * @return {@code null} for a change with no place; otherwise the change's element and its
         *         line, or the change's line, or its first and last lines when it covers more
         *         than one, counted from 1
         */
        @Override
        public @Nullable String location() {
            return switch (change.where()) {
                case null -> null;
                case LineRange range -> lineLocation(range);
                case ElementLocation place -> elementLocation(place);
            };
        }

        @Override
        public String description() {
            return change.reason().text();
        }

        private static String lineLocation(LineRange range) {
            var first = range.firstLineNumber();
            var last = range.lastLineNumber();

            if (first == last) {
                return Strings.get(Strings.REPORT_LOCATION_LINE, first);
            }

            return Strings.get(Strings.REPORT_LOCATION_LINE_RANGE, first, last);
        }
    }

    /**
     * A lint finding.
     */
    record LintRow(LintFinding finding) implements ReportRow {

        /**
         * @return the line and the element of its finding's place, counted from 1
         */
        @Override
        public String location() {
            return elementLocation(finding.location());
        }

        @Override
        public String heading() {
            return finding.heading().text();
        }

        @Override
        public String description() {
            return finding.description();
        }

        /**
         * @return the mark of this row's finding
         */
        public LintMark mark() {
            return finding.mark();
        }
    }
}
