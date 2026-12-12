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

import songscribe.message.Message;
import songscribe.message.MessageCenter;
import songscribe.message.mutation.Mutation;
import songscribe.message.notification.EditWasRefusedNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.undo.UndoController;

/**
 * The recording policy of a song open for editing: bracket, suspension and replay modes, each
 * depth-counted so nesting is safe. A replay judges nothing, so an undo or a redo always delivers
 * an empty report.
 *
 * <p>Suspension and replay are not interchangeable: suspension records nothing, so it leaves no
 * undo entry, no modified flag and no report, while a replay still records, and only stops the
 * companion side-work its batch already carries. The outermost bracket alone decides what counts
 * as one edit.
 *
 * <p>EDT-only; no synchronization.
 */
final class EditSession extends ModificationSession {

    private static final FontTarget NO_FONTS = fonts -> {
        throw new IllegalStateException("a refused edit changed the document fonts, which the song does not hold");
    };

    private final Song song;

    // Modification bracket depth counter. Mutations and reported changes are accumulated
    // while > 0 and flushed as a single SongDidChangeNotification when depth returns to 0.
    private int modificationDepth = 0;

    // Suspension depth counter. While > 0, mutations apply but nothing is recorded:
    // applyChange runs the mutator without requiring an open bracket, and report records
    // nothing. Test setup and grace mode hold it to populate lines without recording undo
    // history.
    private int suspensionDepth = 0;

    // While on, undo/redo is mechanically re-applying a recorded mutation batch: mutations are
    // still recorded into the open bracket, but companion side-work (auto-maintenance, span
    // invalidation, merging) is suppressed and the Line terminal guards are bypassed, because
    // the recorded batch already contains every change.
    private final NestingCounter replayMode = new NestingCounter();

    // Non-null exactly while a bracket is open.
    private @Nullable OpenEdit openEdit = null;

    private final ModificationRules rules = new ModificationRules();

    private static final class OpenEdit {

        // The explicit bracket label, or the Tier-A pending op-name held by UndoController,
        // resolved when the outermost bracket opened; null selects the type-based label.
        private final @Nullable String opName;

        // Mutable: each removal a modification rule records is appended while the rules run.
        private final List<Mutation> batch = new ArrayList<>();

        private final ChangeReport.Builder report;

        private final List<Runnable> followUps = new ArrayList<>();

        private EditOutcome outcome = EditOutcome.ACCEPTED;

        OpenEdit(Song song, @Nullable String opName) {
            this.opName = opName;
            this.report = new ChangeReport.Builder(song);
        }
    }

    EditSession(Song song) {
        this.song = song;
    }

    @Override
    boolean isModifying() {
        return modificationDepth > 0;
    }

    @Override
    boolean isMutationTrackingSuspended() {
        return suspensionDepth > 0;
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
    void withoutMutationTracking(Runnable body) {
        withoutMutationTrackingResult(asSupplier(body));
    }

    @Override
    <T extends @Nullable Object> T withoutMutationTrackingResult(Supplier<T> body) {
        suspensionDepth++;

        try {
            return body.get();
        } finally {
            suspensionDepth--;
        }
    }

    /**
     * Companion side-work must not re-run, because the replayed batch already carries it, and
     * the {@link Line} terminal guards must accept the intermediate states a replay passes
     * through.
     */
    @Override
    void replay(Runnable body) {
        replayMode.during(() -> inBracket(null, body));
    }

    private void beginModification(@Nullable String explicitLabel) {
        if (modificationDepth == 0) {
            // explicitLabel is the Tier-B name that the caller of the bracket gave;
            // otherwise the Tier-A name that UIAction.actionPerformed left pending in UndoController.
            openEdit = new OpenEdit(song, explicitLabel != null ? explicitLabel : UndoController.getPendingOpName());
        }

        modificationDepth++;
    }

    /**
     * The one statement of when the modification rules ({@link ModificationRules}) run and the
     * metronome marks are settled ({@link MetronomeMarks#settle}): once per edit, just before the
     * outermost bracket closes, so the removals they record undo with the edit. Neither happens on
     * an empty batch (so never while tracking is suspended), inside a replay, or when the body
     * threw, because that edit stopped part way. The marks come after the rules, because a rule can
     * delete an element that holds a mark, or one that stands before it.
     */
    private EditOutcome endModification() {
        var edit = requireOpenEdit("endModification");

        try {
            if (modificationDepth == 1 && !edit.batch.isEmpty() && owesRules()) {
                // A copy: each removal a rule records is appended to the live batch.
                rules.apply(song, List.copyOf(edit.batch), edit.report);

                if (MetronomeMarks.settle(song) != null) {
                    refuse(edit);
                }
            }
        } finally {
            closeBracket();
        }

        return edit.outcome;
    }

    /**
     * Runs with the bracket still open, so the reversal is recorded into the batch that a refused
     * edit discards.
     */
    private void refuse(OpenEdit edit) {
        MutationReplayer.undoBatch(song, NO_FONTS, List.copyOf(edit.batch));
        edit.outcome = EditOutcome.REFUSED;
    }

    private void closeBracket() {
        var edit = requireOpenEdit("closeBracket");
        modificationDepth--;

        if (modificationDepth == 0) {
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

        edit.followUps.forEach(Runnable::run);

        if (edit.batch.isEmpty()) {
            return;
        }

        song.setModified(true);
        // Wrap-and-transfer ownership: the notification constructor stores the list
        // directly, and the edit holding the only other reference has been dropped, so
        // wrapping once here spares the notification a defensive copy.
        var mutations = Collections.unmodifiableList(edit.batch);
        MessageCenter.post(new SongDidChangeNotification(mutations, song, edit.report.build(), edit.opName));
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
    private EditOutcome inBracket(@Nullable String explicitLabel, Runnable body) {
        beginModification(explicitLabel);

        try {
            body.run();
        } catch (Throwable thrown) {
            closeBracket();
            throw thrown;
        }

        return endModification();
    }

    private static Supplier<@Nullable Void> asSupplier(Runnable body) {
        return () -> {
            body.run();
            return null;
        };
    }

    /**
     * The mutations that subscribers make in response coalesce into one
     * {@link SongDidChangeNotification}.
     */
    @Override
    void postWithModification(Message message) {
        withModification(() -> MessageCenter.post(message));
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
