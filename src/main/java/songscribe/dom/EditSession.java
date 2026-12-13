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
import java.util.Collections;
import java.util.List;
import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Supplier;

import org.jspecify.annotations.Nullable;

import songscribe.message.MessageCenter;
import songscribe.message.mutation.Mutation;
import songscribe.message.notification.EditWasRefusedNotification;
import songscribe.message.notification.SongDidChangeNotification;

/**
 * The recording policy of a song open for editing: bracket, suspension and replay modes, each
 * depth-counted so nesting is safe. A replay judges nothing, so an undo or a redo always delivers
 * an empty report.
 *
 * <p>Suspension and replay are not interchangeable: suspension records nothing, so it leaves no
 * undo entry and no report, while a replay still records, and only stops the companion side-work
 * its batch already carries. The outermost bracket alone decides what counts as one edit.
 *
 * <p>EDT-only; no synchronization.
 */
final class EditSession extends ModificationSession {

    private final Song song;

    // While on, mutations apply but nothing is recorded: applyChange runs the mutator without
    // requiring an open bracket, and report records nothing. Test setup and grace mode hold it
    // to populate lines without recording undo history.
    private final NestingCounter suspension = new NestingCounter();

    // While on, undo/redo is mechanically re-applying a recorded mutation batch: mutations are
    // still recorded into the open bracket, but companion side-work (auto-maintenance, span
    // invalidation, merging) is suppressed and the Line terminal guards are bypassed, because
    // the recorded batch already contains every change.
    private final NestingCounter replayMode = new NestingCounter();

    // Non-null exactly while a bracket is open.
    private @Nullable OpenEdit openEdit = null;

    private final ModificationRules rules = new ModificationRules();

    private static final class OpenEdit {

        private final @Nullable String label;

        // Mutable: each removal a modification rule records is appended while the rules run.
        private final List<Mutation> batch = new ArrayList<>();

        private final ChangeReport.Builder report;

        private final List<Runnable> followUps = new ArrayList<>();

        private EditOutcome outcome = EditOutcome.ACCEPTED;

        private int depth = 0;

        OpenEdit(Song song, @Nullable String label) {
            this.label = label;
            this.report = new ChangeReport.Builder(song);
        }
    }

    EditSession(Song song) {
        this.song = song;
    }

    @Override
    boolean isModifying() {
        return openEdit != null;
    }

    @Override
    boolean isMutationTrackingSuspended() {
        return suspension.isOn();
    }

    @Override
    boolean isReplaying() {
        return replayMode.isOn();
    }

    @Override
    boolean enforcesEditInvariants() {
        return !isMutationTrackingSuspended();
    }

    @Override
    boolean repairsItself() {
        return enforcesEditInvariants() && !isReplaying();
    }

    @Override
    void withoutMutationTracking(Runnable body) {
        suspension.during(body);
    }

    /**
     * Companion side-work must not re-run, because the replayed batch already carries it, and
     * the {@link Line} terminal guards must accept the intermediate states a replay passes
     * through.
     *
     * <p>The bracket closes while replay mode is still in force, so no modification rule runs over
     * the replayed batch, which already carries every removal the rules made when it was first
     * recorded. Replay mode outside and the bracket inside is what keeps undo and redo from
     * judging the song a second time.
     */
    private void replay(Runnable body) {
        replayMode.during(() -> inBracket(null, body));
    }

    void undo(DeliveredEdit edit) {
        replay(() -> MutationReplayer.undoBatch(song, edit.mutations()));
    }

    void redo(DeliveredEdit edit) {
        replay(() -> MutationReplayer.redoBatch(song, edit.mutations()));
    }

    private OpenEdit beginModification(@Nullable String label) {
        var edit = openEdit;

        if (edit == null) {
            edit = new OpenEdit(song, label);
            openEdit = edit;
        }

        edit.depth++;
        return edit;
    }

    /**
     * The one statement of when the modification rules ({@link ModificationRules}) run and the
     * metronome marks are settled ({@link MetronomeMarks#settle}): once per edit, just before the
     * outermost bracket closes, so the removals they record undo with the edit. Neither happens on
     * an empty batch (so never while tracking is suspended), inside a replay, or when the body
     * threw, because that edit stopped part way. The marks come after the rules, because a rule can
     * delete an element that holds a mark, or one that stands before it.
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
        replay(() -> MutationReplayer.undoBatch(song, recorded));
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
     * The one place an edit is delivered. A non-empty report never comes with an empty batch,
     * because the report travels with the batch. Runs even when the body or a rule throws, so no
     * batch or report outlives its bracket.
     */
    private void deliver(OpenEdit edit) {
        if (edit.outcome == EditOutcome.REFUSED) {
            MessageCenter.post(new EditWasRefusedNotification());
            return;
        }

        var changedTheSong = !edit.batch.isEmpty();

        // Before the follow-ups, so that one that compares revisions sees that the song changed.
        if (changedTheSong) {
            song.advanceRevision();
        }

        edit.followUps.forEach(Runnable::run);

        if (!changedTheSong) {
            return;
        }

        // Wrap-and-transfer ownership: the DeliveredEdit constructor stores the list
        // directly, and the open edit holding the only other reference has been dropped, so
        // wrapping once here spares the delivered edit a defensive copy.
        var delivered = new DeliveredEdit(this, Collections.unmodifiableList(edit.batch));
        MessageCenter.post(new SongDidChangeNotification(delivered, song, edit.report.build(), edit.label));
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
    void withModification(String label, Runnable body) {
        inBracket(label, body);
    }

    @Override
    EditOutcome edit(@Nullable String label, Runnable body) {
        if (isModifying()) {
            throw new IllegalStateException("an edit was started inside an open modification bracket");
        }

        return inBracket(label, body);
    }

    @Override
    <T> EditAnswer<T> editForResult(@Nullable String label, Supplier<T> body) {
        var refused = new EditAnswer.Refused<T>();
        var answer = new AtomicReference<EditAnswer<T>>(refused);
        var outcome = edit(label, () -> answer.set(new EditAnswer.Accepted<>(body.get())));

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
    private EditOutcome inBracket(@Nullable String label, Runnable body) {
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
        // Suspended tracking: the state change applies but nothing is recorded, so no
        // SongDidChangeNotification fires. Suspension also lifts the bracket requirement below.
        if (isMutationTrackingSuspended()) {
            mutator.run();
            return;
        }

        var edit = requireOpenEdit("applyChange");
        mutator.run();
        edit.batch.add(mutation);
    }

    @Override
    void report(RecordedChange change) {
        if (isMutationTrackingSuspended()) {
            return;
        }

        requireOpenEdit("report").report.record(change);
    }
}
