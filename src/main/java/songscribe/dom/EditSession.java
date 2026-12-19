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
import java.util.Set;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.message.MessageCenter;
import songscribe.message.mutation.ElementField;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.MutationBatch;
import songscribe.message.notification.EditWasRefusedNotification;
import songscribe.message.notification.EditWasReplayedNotification;
import songscribe.message.notification.SongWasEditedNotification;

/**
 * The recording policy of a song open for editing: bracket, suspension and replay modes, each
 * depth-counted so nesting is safe.
 *
 * <p>Suspension and replay are not interchangeable: suspension records nothing, so it leaves no
 * undo entry and no report, while a replay still records, and only stops the companion side-work
 * its batch already carries. The outermost bracket alone decides what counts as one edit.
 *
 * <p>EDT-only; no synchronization.
 */
final class EditSession extends ModificationSession {

    private final Song song;

    private final MutationReplayer replayer;

    private final NestingCounter suspension = new NestingCounter();

    private final NestingCounter replayMode = new NestingCounter();

    private @Nullable OpenEdit openEdit = null;

    private final ModificationRules rules = new ModificationRules();

    private static final class OpenEdit {

        private final @Nullable OpName label;

        // Mutable: each removal a modification rule records is appended while the rules run.
        private final List<Mutation> batch = new ArrayList<>();

        private final ChangeReport.Builder report;

        private final List<Runnable> followUps = new ArrayList<>();

        private EditOutcome outcome = EditOutcome.ACCEPTED;

        private int depth = 0;

        OpenEdit(@Nullable OpName label) {
            this.label = label;
            this.report = new ChangeReport.Builder();
        }
    }

    EditSession(Song song) {
        this.song = song;
        this.replayer = new MutationReplayer(song);
    }

    Song song() {
        return song;
    }

    private boolean isModifying() {
        return openEdit != null;
    }

    @Override
    boolean isReplaying() {
        return replayMode.isOn();
    }

    private boolean recordsChanges() {
        return !suspension.isOn();
    }

    @Override
    boolean repairsItself() {
        return recordsChanges() && !isReplaying();
    }

    @Override
    void withoutMutationTracking(Runnable body) {
        suspension.during(body);
    }

    /**
     * The bracket closes while replay mode is on, so undo and redo do not judge the song a
     * second time.
     */
    private void replay(Runnable body) {
        replayMode.during(() -> inBracket(null, body));
    }

    void undo(DeliveredEdit edit) {
        replay(() -> replayer.undo(edit.batch().mutations()));
    }

    void redo(DeliveredEdit edit) {
        replay(() -> replayer.redo(edit.batch().mutations()));
    }

    private OpenEdit beginModification(@Nullable OpName label) {
        var edit = openEdit;

        if (edit == null) {
            edit = new OpenEdit(label);
            openEdit = edit;
        }

        edit.depth++;
        return edit;
    }

    /**
     * The metronome marks are settled after the rules, because a rule can delete an element that
     * holds a mark, or one that stands before it.
     */
    private EditOutcome endModification(OpenEdit edit) {
        try {
            if (edit.depth == 1 && !edit.batch.isEmpty() && owesRules()) {
                // A copy: each removal a rule records is appended to the live batch.
                rules.apply(song, List.copyOf(edit.batch));

                if (MetronomeMarks.settle(song) != null) {
                    refuse(edit);
                }
            }
        } finally {
            closeBracket(edit);
        }

        return edit.outcome;
    }

    /**
     * Runs with the bracket still open, so the reversal is recorded into the batch that a refused
     * edit discards.
     */
    private void refuse(OpenEdit edit) {
        // A copy: the reversal is appended to the live batch.
        var recorded = List.copyOf(edit.batch);
        replay(() -> replayer.undo(recorded));
        edit.outcome = EditOutcome.REFUSED;
    }

    private void closeBracket(OpenEdit edit) {
        edit.depth--;

        if (edit.depth == 0) {
            openEdit = null;
            deliver(edit);
        }
    }

    /**
     * Runs also when the body or a rule throws, so no change stays in the song without an undo
     * step.
     */
    private void deliver(OpenEdit edit) {
        if (edit.outcome == EditOutcome.REFUSED) {
            MessageCenter.post(new EditWasRefusedNotification());
            return;
        }

        var batch = MutationBatch.of(edit.batch);

        // Before the follow-ups, so that one that compares revisions sees that the song changed.
        if (batch != null) {
            song.advanceRevision();
        }

        edit.followUps.forEach(Runnable::run);

        if (batch == null) {
            return;
        }

        if (isReplaying()) {
            MessageCenter.post(new EditWasReplayedNotification(song, batch));
            return;
        }

        var delivered = new DeliveredEdit(this, batch);
        MessageCenter.post(new SongWasEditedNotification(song, batch, edit.report.build()));

        // After the post: a handler of the notification that reads the selection range runs before
        // any reader of the history, and the history's own notification refreshes those readers.
        song.record(delivered, edit.label);
    }

    private boolean owesRules() {
        return !isReplaying();
    }

    private OpenEdit requireOpenEdit(String operation) {
        var edit = openEdit;

        if (edit == null) {
            throw new IllegalStateException(operation + " called outside a modification bracket");
        }

        return edit;
    }

    @Override
    void withModification(Runnable body) {
        inBracket(null, body);
    }

    @Override
    void withModification(OpName label, Runnable body) {
        inBracket(label, body);
    }

    @Override
    EditOutcome edit(@Nullable OpName label, Runnable body) {
        if (isModifying()) {
            throw new IllegalStateException("an edit was started inside an open modification bracket");
        }

        return inBracket(label, body);
    }

    @Override
    <T> EditAnswer<T> editForResult(Supplier<T> body) {
        var refused = new EditAnswer.Refused<T>();
        var answer = new AtomicReference<EditAnswer<T>>(refused);
        var outcome = edit(null, () -> answer.set(new EditAnswer.Accepted<>(body.get())));

        return switch (outcome) {
            case ACCEPTED -> answer.get();
            case REFUSED -> refused;
        };
    }

    @Override
    void whenAccepted(Runnable followUp) {
        var edit = openEdit;

        if (edit == null) {
            followUp.run();
        } else {
            edit.followUps.add(followUp);
        }
    }

    /**
     * A body that throws closes the bracket, and no rule can replace its exception with one of
     * its own.
     */
    private EditOutcome inBracket(@Nullable OpName label, Runnable body) {
        var edit = beginModification(label);

        try {
            body.run();
        } catch (Throwable thrown) {
            closeBracket(edit);
            throw thrown;
        }

        return endModification(edit);
    }

    @Override
    void applyChange(Mutation mutation, Runnable mutator) {
        if (!recordsChanges()) {
            mutator.run();
            return;
        }

        var edit = requireOpenEdit("applyChange");
        mutator.run();
        edit.batch.add(mutation);
    }

    @Override
    ElementWriteRecord beginWrite(Line line, int index, StaffElement element, Set<ElementField> fields) {
        if (!recordsChanges()) {
            return ElementWriteRecord.UNRECORDED;
        }

        var edit = requireOpenEdit("beginWrite");
        var pending = ElementModification.begin(line, index, element, fields);

        return recorded -> {
            var modification = pending.finish();
            edit.batch.add(modification);
            recorded.accept(modification);
        };
    }

    @Override
    void report(RecordedChange change) {
        if (!recordsChanges()) {
            return;
        }

        requireOpenEdit("report").report.record(change);
    }
}
