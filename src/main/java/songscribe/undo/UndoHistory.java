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

package songscribe.undo;

import java.util.ArrayDeque;
import java.util.Deque;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.dom.ChangeReport;
import songscribe.dom.DeliveredEdit;
import songscribe.dom.EditListener;
import songscribe.dom.OpName;
import songscribe.dom.Song;
import songscribe.message.MessageCenter;
import songscribe.message.mutation.MutationBatch;
import songscribe.message.notification.DocumentWasSavedNotification;
import songscribe.message.notification.EditWasRefusedNotification;
import songscribe.message.notification.EditWasReplayedNotification;
import songscribe.message.notification.SongWasEditedNotification;
import songscribe.message.notification.UndoStateDidChangeNotification;

/**
 * The undo and redo steps of one song, and whether the song differs from its file.
 *
 * <p>It posts each outcome of the song's edits on the bus. A song that is opened with another
 * listener announces nothing to the application.
 *
 * <ul>
 *   <li>One bracket, one step: whoever opens the outermost bracket decides what counts as one
 *       edit.
 *   <li>Clean is a position, not a content comparison: the song is clean exactly while the last
 *       step not undone is the one that was last at the latest save (or at the load, when the load
 *       left the song as its file holds it). Reaching an identical song by another route does not
 *       make it clean.
 *   <li>At most {@value #UNDO_STACK_MAX_DEPTH} steps are kept. An edit beyond that drops the
 *       oldest step, and a song whose latest save came before a dropped step stays modified until
 *       it is saved.
 * </ul>
 *
 * <p>EDT only, by contract; no synchronization.
 */
public final class UndoHistory implements EditListener {

    /** The most edits that undo can take back. */
    public static final int UNDO_STACK_MAX_DEPTH = 50;

    private static final Logger LOG = LoggerFactory.getLogger(UndoHistory.class);

    /** Compared by identity, so a step doubles as the clean marker. */
    private record UndoStep(DeliveredEdit edit, OpName opName) {
    }

    private sealed interface CleanPosition {

        record BeforeEveryStep() implements CleanPosition {
        }

        record After(UndoStep step) implements CleanPosition {
        }

        /** The song stays modified until it is saved. */
        record Unreachable() implements CleanPosition {
        }
    }

    private record LabelKeys(Strings.PlainKey plain, Strings.UnaryKey<String> labeled) {

        static final LabelKeys UNDO = new LabelKeys(Strings.ACTION_EDIT_UNDO, Strings.ACTION_EDIT_UNDO_LABELED);
        static final LabelKeys REDO = new LabelKeys(Strings.ACTION_EDIT_REDO, Strings.ACTION_EDIT_REDO_LABELED);
    }

    private final Deque<UndoStep> undoStack = new ArrayDeque<>();
    private final Deque<UndoStep> redoStack = new ArrayDeque<>();

    private final MessageCenter messageCenter;

    private CleanPosition cleanPosition;

    private @Nullable OpName pendingOpName = null;

    /**
     * The history takes the steps of the one song that is opened with it as its
     * {@link EditListener}.
     *
     * @param loadReport what the load of the song changed, or {@link ChangeReport#EMPTY} for a song
     *                   that no file holds. A song that its load changed differs from its file,
     *                   so it is modified until it is saved
     */
    public UndoHistory(ChangeReport loadReport, MessageCenter messageCenter) {
        this.messageCenter = messageCenter;
        cleanPosition = loadReport.isEmpty()
            ? new CleanPosition.BeforeEveryStep()
            : new CleanPosition.Unreachable();
    }

    @Override
    public void refused() {
        messageCenter.post(new EditWasRefusedNotification());
    }

    @Override
    public void replayed(Song song, MutationBatch batch) {
        messageCenter.post(new EditWasReplayedNotification(song, batch));
    }

    @Override
    public void edited(DeliveredEdit edit, ChangeReport report, @Nullable OpName label) {
        messageCenter.post(
            new SongWasEditedNotification(edit.song(), edit.batch(), report, edit.lostLineStart()));

        // After the post: a handler of the notification that reads the selection range runs before
        // any reader of the history, and the history's own notification refreshes those readers.
        record(edit, label);
    }

    private void record(DeliveredEdit edit, @Nullable OpName label) {
        undoStack.push(new UndoStep(edit, resolveOpName(edit, label)));
        clearRedoStack();

        if (undoStack.size() > UNDO_STACK_MAX_DEPTH) {
            var evicted = undoStack.removeLast();

            // The empty stack now stands for the position after the evicted step.
            cleanPosition = switch (cleanPosition) {
                case CleanPosition.BeforeEveryStep _, CleanPosition.Unreachable _ -> new CleanPosition.Unreachable();
                case CleanPosition.After(var step) when step == evicted -> new CleanPosition.BeforeEveryStep();
                case CleanPosition.After after -> after;
            };
        }

        messageCenter.post(new UndoStateDidChangeNotification());
    }

    private OpName resolveOpName(DeliveredEdit edit, @Nullable OpName label) {
        if (label != null) {
            return label;
        }

        return pendingOpName != null ? pendingOpName : OpNames.changesName(edit.batch());
    }

    /** A clean position never names a step that no stack holds. */
    private void clearRedoStack() {
        if (cleanPosition instanceof CleanPosition.After(var cleanStep)
            && redoStack.stream().anyMatch(step -> step == cleanStep)) {
            cleanPosition = new CleanPosition.Unreachable();
        }

        redoStack.clear();
    }

    /**
     * Requires {@link #canUndo()}. A failed replay does not throw: it clears both stacks and forces
     * the song modified.
     */
    public void undo() {
        replayTop(undoStack, DeliveredEdit::undo, redoStack::push);
    }

    /** Requires {@link #canRedo()}, and a failed replay does not throw, as {@link #undo()}. */
    public void redo() {
        replayTop(redoStack, DeliveredEdit::redo, undoStack::push);
    }

    private void replayTop(Deque<UndoStep> source, Consumer<DeliveredEdit> replay, Consumer<UndoStep> destination) {
        var step = source.element();

        try {
            replay.accept(step.edit());

            source.pop();
            destination.accept(step);
        } catch (RuntimeException e) {
            handleReplayFailure(step, e);
        }

        messageCenter.post(new UndoStateDidChangeNotification());
    }

    /** A replay exception is an engine bug that leaves the model mid-step, desynced from both stacks. */
    private void handleReplayFailure(UndoStep step, RuntimeException e) {
        LOG.error("Undo/redo replay failed; clearing history. Step mutations: {}", step.edit().batch(), e);
        undoStack.clear();
        redoStack.clear();
        cleanPosition = new CleanPosition.Unreachable();
    }

    /**
     * @param opName the name of the step of each edit in {@code body} that has no label of its own,
     *               or {@code null} to keep the name given around this call, if any, else to name the
     *               step from its changes
     */
    public void withPendingOpName(@Nullable OpName opName, Runnable body) {
        var priorOpName = pendingOpName;
        pendingOpName = opName != null ? opName : priorOpName;

        try {
            body.run();
        } finally {
            pendingOpName = priorOpName;
        }
    }

    public boolean isModified() {
        return switch (cleanPosition) {
            case CleanPosition.BeforeEveryStep _ -> !undoStack.isEmpty();
            case CleanPosition.After(var step) -> step != undoStack.peek();
            case CleanPosition.Unreachable _ -> true;
        };
    }

    /**
     * Call it after the document's file is set to the file that was written: a subscriber of
     * {@link DocumentWasSavedNotification} reads the file when the message arrives.
     *
     * @effects {@link #isModified()} is {@code false}
     * @effects posts one {@link DocumentWasSavedNotification}
     */
    public void markSaved() {
        var lastStep = undoStack.peek();
        cleanPosition = lastStep == null
            ? new CleanPosition.BeforeEveryStep()
            : new CleanPosition.After(lastStep);
        messageCenter.post(new DocumentWasSavedNotification());
    }

    public boolean canUndo() {
        return !undoStack.isEmpty();
    }

    public boolean canRedo() {
        return !redoStack.isEmpty();
    }

    /**
     * Names the step that {@link #undo()} takes back: the label that its edit gave; else the name
     * given to {@link #withPendingOpName} around the edit; else a name for what the edit changed.
     *
     * @return the text of the Undo command, which names no step when there is none
     */
    public String undoLabel() {
        return composeLabel(undoStack, LabelKeys.UNDO);
    }

    /** As {@link #undoLabel()}, for the step that {@link #redo()} makes again. */
    public String redoLabel() {
        return composeLabel(redoStack, LabelKeys.REDO);
    }

    private String composeLabel(Deque<UndoStep> stack, LabelKeys keys) {
        var step = stack.peek();

        if (step == null) {
            return keys.plain().get();
        }

        return keys.labeled().format(step.opName().text());
    }
}
