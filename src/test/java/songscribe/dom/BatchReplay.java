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

import java.util.ArrayList;
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Function;

import org.jspecify.annotations.Nullable;

import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.MutationBatch;

/**
 * Takes the edits a song keeps and the batches and reports that it delivers, for a test that undoes
 * or redoes an edit, or reads its batch or its report. Each recorder takes a song that
 * {@link EditRelay} opened.
 */
public final class BatchReplay {

    private BatchReplay() {
    }

    /**
     * Takes each edit that its song keeps, and the batch of each edit, undo and redo. The caller
     * disposes it.
     */
    public static final class BatchRecorder implements EditListener {
        private final List<DeliveredEdit> edits = new ArrayList<>();
        private final List<List<Mutation>> mutationLists = new ArrayList<>();
        private final EditRelay relay;

        public BatchRecorder(Song song) {
            relay = EditRelay.of(song);
            relay.attach(this);
        }

        @Override
        public void refused() {
        }

        @Override
        public void replayed(Song song, MutationBatch batch) {
            mutationLists.add(batch.mutations());
        }

        @Override
        public void edited(DeliveredEdit edit, ChangeReport report, @Nullable OpName label) {
            mutationLists.add(edit.batch().mutations());
            edits.add(edit);
        }

        /** The edits the song kept since this recorder was made, in delivery order. */
        public List<DeliveredEdit> edits() {
            return edits;
        }

        /** The batches delivered since this recorder was made, replays included, in delivery order. */
        List<List<Mutation>> mutationLists() {
            return mutationLists;
        }

        public void dispose() {
            relay.detach(this);
        }

        /**
         * Runs {@code body} with a recorder made for {@code song}, and disposes the recorder when
         * the body returns or throws.
         *
         * @param body the edit and its assertions
         */
        public static void whileRecording(Song song, Consumer<BatchRecorder> body) {
            readWhileRecording(song, recorder -> {
                body.accept(recorder);
                return true;
            });
        }

        /**
         * {@link #whileRecording} for a body that answers what it read.
         *
         * @return what {@code body} answers
         */
        public static <T> T readWhileRecording(Song song, Function<BatchRecorder, T> body) {
            var recorder = new BatchRecorder(song);

            try {
                return body.apply(recorder);
            } finally {
                recorder.dispose();
            }
        }
    }

    /** Takes the change report of each edit that its song keeps, in delivery order. */
    public static final class ReportRecorder implements EditListener {
        private final List<ChangeReport> allReports = new ArrayList<>();

        @Override
        public void refused() {
        }

        @Override
        public void replayed(Song song, MutationBatch batch) {
        }

        @Override
        public void edited(DeliveredEdit edit, ChangeReport report, @Nullable OpName label) {
            allReports.add(report);
        }

        /** The entries of each non-empty report delivered since this recorder was made. */
        public List<List<ReportedChange>> reports() {
            return allReports.stream()
                .filter(report -> !report.isEmpty())
                .map(ChangeReport::changes)
                .toList();
        }

        /** The entries of every report delivered since this recorder was made, in delivery order. */
        public List<ReportedChange> entries() {
            return reports().stream().flatMap(List::stream).toList();
        }

        /**
         * Makes {@code edit} to {@code line} inside a modification bracket of its song, then hands
         * the reports the edit delivered to {@code verdict}.
         */
        static void whileEditing(Line line, Consumer<? super Line> edit, Consumer<ReportRecorder> verdict) {
            whileRecording(line.getSong(), reports -> {
                line.getSong().withModification(() -> edit.accept(line));
                verdict.accept(reports);
            });
        }

        /** Every report delivered since this recorder was made, empty ones included. */
        List<ChangeReport> allReports() {
            return allReports;
        }

        /**
         * Runs {@code body} with a recorder made for {@code song}, and disposes the recorder when
         * the body returns or throws.
         *
         * @param body the edit and its assertions; reads the reports through the recorder it is
         *             handed
         */
        public static void whileRecording(Song song, Consumer<ReportRecorder> body) {
            var recorder = new ReportRecorder();
            var relay = EditRelay.of(song);
            relay.attach(recorder);

            try {
                body.accept(recorder);
            } finally {
                relay.detach(recorder);
            }
        }
    }

}
