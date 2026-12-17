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

    /**
     * A change the song made on its own.
     */
    record ChangeRow(ReportedChange change) implements ReportRow {

        @Override
        public String heading() {
            return change.heading().text();
        }

        @Override
        public @Nullable String location() {
            var where = change.where();
            return where == null ? null : lineLocation(where);
        }

        @Override
        public String description() {
            return change.reason().text();
        }

        private static String lineLocation(LineRange range) {
            var first = range.firstIndex() + 1;
            var last = range.lastIndex() + 1;

            if (first == last) {
                return Strings.get(Strings.REPORT_LOCATION_LINE, first);
            }

            return Strings.get(Strings.REPORT_LOCATION_LINE_RANGE, first, last);
        }
    }

    /**
     * A lint finding.
     */
    final class LintRow implements ReportRow {

        private final LintFinding finding;

        // Taken when the row is built, because a later edit can remove the element from its song,
        // and StaffElement.location() then throws.
        private final ElementLocation place;

        private LintRow(LintFinding finding, ElementLocation place) {
            this.finding = finding;
            this.place = place;
        }

        /**
         * @param finding a finding of the current lint report of its song, so that its element is in a
         *                line of the song; {@code StaffElement.location()} throws for an element that is
         *                not
         */
        static LintRow of(LintFinding finding) {
            return new LintRow(finding, finding.element().location());
        }

        @Override
        public String location() {
            // Indices are 0-based in the model and shown 1-based, as the user counts them.
            return Strings.get(Strings.REPORT_LOCATION_ELEMENT, place.lineIndex() + 1, place.elementIndex() + 1);
        }

        @Override
        public String heading() {
            return finding.heading().text();
        }

        @Override
        public String description() {
            return finding.description();
        }

        public LintMark mark() {
            return finding.mark();
        }
    }
}
