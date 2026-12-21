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

import java.util.ArrayList;
import java.util.List;

import org.jspecify.annotations.Nullable;

/**
 * The changes the song made on its own during one edit or one load, in the order they were
 * recorded, for the user to be told about.
 *
 * @param changes the entries, in the order recorded
 * @invariant {@link #changes()} holds every recorded entry exactly once, in the order recorded
 * @invariant {@link #changes()} is unmodifiable and never changes
 */
public record ChangeReport(List<ReportedChange> changes) {

    public static final ChangeReport EMPTY = new ChangeReport(List.of());

    public ChangeReport {
        changes = List.copyOf(changes);
    }

    public boolean isEmpty() {
        return changes.isEmpty();
    }

    /**
     * The collector of one edit's or one load's report: the only place a change is recorded.
     *
     * <p>EDT-only, like the model it reports on; no locking.
     */
    public static final class Builder {

        private final List<RecordedChange> changes = new ArrayList<>();

        /**
         * @effects {@code change} becomes the last entry of the report {@link #build()} returns;
         *     an entry recorded twice appears twice, not merged
         */
        public void record(RecordedChange change) {
            changes.add(change);
        }

        /**
         * Every line and every element that a recorded entry names is still in the song.
         *
         * @return a report holding one {@link ReportedChange} per recorded entry, in the order
         *     recorded, each naming its lines, or its element and that element's line, by their
         *     indices in the song as it is when this method runs; entries recorded into this
         *     builder afterwards do not reach it
         * @invariant an entry recorded with no place has no {@link ReportedPlace}
         */
        public ChangeReport build() {
            var reported = new ArrayList<ReportedChange>(changes.size());

            for (var change : changes) {
                reported.add(new ReportedChange(change.heading(), change.reason(), resolve(change.where())));
            }

            return new ChangeReport(reported);
        }

        private static @Nullable ReportedPlace resolve(@Nullable ChangePlace where) {
            return switch (where) {
                case null -> null;
                case ChangeLines lines -> new LineRange(lines.first().index(), lines.last().index());
                case ElementInLine element -> element.element().location();
            };
        }
    }
}
