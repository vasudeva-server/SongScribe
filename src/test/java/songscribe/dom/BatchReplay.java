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

import net.engio.mbassy.listener.Handler;

import songscribe.message.MessageSubscription;
import songscribe.message.mutation.Mutation;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.message.notification.SongWasEditedNotification;

/**
 * Takes the edits a song keeps and the batches and reports that the class's bus delivers, for a
 * test that undoes or redoes an edit, or reads its batch or its report.
 */
public final class BatchReplay {

    private BatchReplay() {
    }

    /**
     * Takes the batch of each edit, undo and redo that the class's bus delivers, for a test that
     * has no song yet. The caller disposes it.
     */
    public static final class MutationRecorder {
        private final List<List<Mutation>> mutationLists = new ArrayList<>();
        private final MessageSubscription subscription = new MessageSubscription(this);

        @Handler
        void songDidChange(SongDidChangeNotification notification) {
            mutationLists.add(notification.getBatch().mutations());
        }

        /** The batches delivered since this recorder was made, replays included, in delivery order. */
        List<List<Mutation>> mutationLists() {
            return mutationLists;
        }

        public void dispose() {
            subscription.dispose();
        }
    }

    /**
     * Takes each edit that its song keeps, and what {@link MutationRecorder} takes. The caller
     * disposes it.
     */
    public static final class BatchRecorder {
        private final List<DeliveredEdit> edits = new ArrayList<>();
        private final MutationRecorder mutations;

        /**
         * @param song a song with no recorder yet ({@link Song#recordEditsWith})
         */
        public BatchRecorder(Song song) {
            song.recordEditsWith((edit, _) -> edits.add(edit));
            mutations = new MutationRecorder();
        }

        /** The edits the song kept since this recorder was made, in delivery order. */
        public List<DeliveredEdit> edits() {
            return edits;
        }

        List<List<Mutation>> mutationLists() {
            return mutations.mutationLists();
        }

        public void dispose() {
            mutations.dispose();
        }

        /**
         * Runs {@code body} with a recorder made for {@code song}, and disposes the recorder when
         * the body returns or throws.
         *
         * @param song a song with no recorder yet ({@link Song#recordEditsWith})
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

    /**
     * Takes the change report of each edit that the class's bus delivers, in delivery order. The
     * caller disposes it.
     */
    public static final class ReportRecorder {
        private final List<ChangeReport> allReports = new ArrayList<>();
        private final MessageSubscription subscription = new MessageSubscription(this);

        @Handler
        void songWasEdited(SongWasEditedNotification notification) {
            allReports.add(notification.getReport());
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
            whileRecording(reports -> {
                line.getSong().withModification(() -> edit.accept(line));
                verdict.accept(reports);
            });
        }

        /** Every report delivered since this recorder was made, empty ones included. */
        List<ChangeReport> allReports() {
            return allReports;
        }

        void dispose() {
            subscription.dispose();
        }

        /**
         * Runs {@code body} with a recorder made for it, and disposes the recorder when the body
         * returns or throws.
         *
         * @param body the edit and its assertions; reads the reports through the recorder it is
         *             handed
         */
        public static void whileRecording(Consumer<ReportRecorder> body) {
            var recorder = new ReportRecorder();

            try {
                body.accept(recorder);
            } finally {
                recorder.dispose();
            }
        }
    }

}
