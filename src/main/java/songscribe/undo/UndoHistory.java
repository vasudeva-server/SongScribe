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
import java.util.List;
import java.util.function.Consumer;
import java.util.function.Supplier;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;
import songscribe.dom.Beam;
import songscribe.dom.ChangeReport;
import songscribe.dom.DeliveredEdit;
import songscribe.dom.Ending;
import songscribe.dom.Hairpin;
import songscribe.dom.Span;
import songscribe.dom.Trill;
import songscribe.dom.Tuplet;
import songscribe.lifecycle.Disposable;
import songscribe.message.Message;
import songscribe.message.MessageCenter;
import songscribe.message.MessageSubscription;
import songscribe.message.mutation.ElementDeletion;
import songscribe.message.mutation.ElementInsertion;
import songscribe.message.mutation.ElementModification;
import songscribe.message.mutation.ElementReplacement;
import songscribe.message.mutation.FontChange;
import songscribe.message.mutation.LayoutChange;
import songscribe.message.mutation.LineDeletion;
import songscribe.message.mutation.LineInsertion;
import songscribe.message.mutation.LineKeyChange;
import songscribe.message.mutation.LineLayoutChange;
import songscribe.message.mutation.LyricsChange;
import songscribe.message.mutation.MetadataChange;
import songscribe.message.mutation.MetadataField;
import songscribe.message.mutation.Mutation;
import songscribe.message.mutation.SpanAddition;
import songscribe.message.mutation.SpanRemoval;
import songscribe.message.mutation.TieAddition;
import songscribe.message.mutation.TieRemoval;
import songscribe.message.notification.DocumentWasSavedNotification;
import songscribe.message.notification.SongWasEditedNotification;
import songscribe.message.notification.UndoStateDidChangeNotification;

/**
 * The undo and redo steps of one song, and whether the song differs from its file.
 *
 * <ul>
 *   <li>One bracket, one step: whoever opens the outermost bracket decides what counts as one
 *       edit.
 *   <li>Clean is a position, not a content comparison: the song is clean exactly while the last
 *       step not undone is the one that was last at the latest save (or at the load, when the load
 *       left the song as its file holds it). Reaching an identical song by another route does not
 *       make it clean.
 * </ul>
 *
 * <p>EDT only, by contract; no synchronization.
 *
 * <p>A history takes a step from every edit that any song delivers until it is disposed, so its
 * owner disposes it before it makes the history of the next song.
 */
public final class UndoHistory implements Disposable {

    private static final Logger LOG = LoggerFactory.getLogger(UndoHistory.class);

    /**
     * The most undo steps retained. A push past it evicts the oldest step; if the song was clean
     * only before that step, it can no longer return to clean.
     */
    private static final int UNDO_STACK_MAX_DEPTH = 50;

    /** Compared by identity, so a step doubles as the clean marker. */
    private record UndoStep(DeliveredEdit edit, String opName) {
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

    private final MessageSubscription subscription;

    private final Deque<UndoStep> undoStack = new ArrayDeque<>();
    private final Deque<UndoStep> redoStack = new ArrayDeque<>();

    private CleanPosition cleanPosition;

    private @Nullable String pendingOpName = null;

    /**
     * @param loadReport what the load of the song changed, or {@link ChangeReport#EMPTY} for a song
     *                   that no file holds. A song that its load changed differs from its file,
     *                   so it is modified until it is saved
     */
    public UndoHistory(ChangeReport loadReport) {
        cleanPosition = loadReport.isEmpty()
            ? new CleanPosition.BeforeEveryStep()
            : new CleanPosition.Unreachable();
        subscription = new MessageSubscription(this);
    }

    @Override
    public void dispose() {
        subscription.dispose();
    }

    /**
     * Runs at {@link Message#HIGH_PRIORITY} so that lower-priority subscribers reading
     * {@link #canUndo()} or {@link #undoLabel()} see the step already pushed.
     */
    @Handler(priority = Message.HIGH_PRIORITY)
    public void songWasEdited(SongWasEditedNotification message) {
        undoStack.push(new UndoStep(message.getEdit(), resolveOpName(message)));
        redoStack.clear();

        if (undoStack.size() > UNDO_STACK_MAX_DEPTH) {
            var evicted = undoStack.removeLast();

            // The empty stack now stands for the position after the evicted step.
            cleanPosition = switch (cleanPosition) {
                case CleanPosition.BeforeEveryStep _, CleanPosition.Unreachable _ -> new CleanPosition.Unreachable();
                case CleanPosition.After(var step) when step == evicted -> new CleanPosition.BeforeEveryStep();
                case CleanPosition.After after -> after;
            };
        }

        MessageCenter.post(new UndoStateDidChangeNotification());
    }

    /**
     * The notification must arrive before the edit returns to its caller. Otherwise the pending name
     * belongs to a different edit.
     */
    private String resolveOpName(SongWasEditedNotification message) {
        var label = message.getOpName();

        if (label != null) {
            return label;
        }

        return pendingOpName != null ? pendingOpName : opName(dominantMutation(message.getMutations()));
    }

    /**
     * Never throws: a failed replay clears both stacks and forces the song modified.
     */
    public void undo() {
        replayTop(undoStack, DeliveredEdit::undo, redoStack::push);
    }

    /** Never throws, as {@link #undo()}. */
    public void redo() {
        replayTop(redoStack, DeliveredEdit::redo, undoStack::push);
    }

    private void replayTop(Deque<UndoStep> source, Consumer<DeliveredEdit> replay, Consumer<UndoStep> destination) {
        var step = source.peek();

        if (step == null) {
            return;
        }

        try {
            replay.accept(step.edit());

            source.pop();
            destination.accept(step);
        } catch (RuntimeException e) {
            handleReplayFailure(step, e);
        }

        MessageCenter.post(new UndoStateDidChangeNotification());
    }

    /** A replay exception is an engine bug that leaves the model mid-step, desynced from both stacks. */
    private void handleReplayFailure(UndoStep step, RuntimeException e) {
        LOG.error("Undo/redo replay failed; clearing history. Step mutations: {}", step.edit().mutations(), e);
        undoStack.clear();
        redoStack.clear();
        cleanPosition = new CleanPosition.Unreachable();
    }

    /**
     * @param opName the name of the step of each edit in {@code body} that has no label of its own,
     *               or {@code null} to name the step from its changes
     */
    public void withPendingOpName(@Nullable String opName, Runnable body) {
        withPendingOpNameResult(opName, () -> {
            body.run();
            return null;
        });
    }

    /**
     * @param opName as for {@link #withPendingOpName}
     */
    public <T> T withPendingOpNameResult(@Nullable String opName, Supplier<T> body) {
        var priorOpName = pendingOpName;
        pendingOpName = opName;

        try {
            return body.get();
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
     * The song was written to its file.
     *
     * @effects {@link #isModified()} is {@code false}
     * @effects posts one {@link DocumentWasSavedNotification}
     */
    public void markSaved() {
        var lastStep = undoStack.peek();
        cleanPosition = lastStep == null
            ? new CleanPosition.BeforeEveryStep()
            : new CleanPosition.After(lastStep);
        MessageCenter.post(new DocumentWasSavedNotification());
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
        return composeLabel(undoStack, Strings.ACTION_EDIT_UNDO, Strings.ACTION_EDIT_UNDO_LABELED);
    }

    /** As {@link #undoLabel()}, for the step that {@link #redo()} makes again. */
    public String redoLabel() {
        return composeLabel(redoStack, Strings.ACTION_EDIT_REDO, Strings.ACTION_EDIT_REDO_LABELED);
    }

    private String composeLabel(Deque<UndoStep> stack, String plainKey, String labeledKey) {
        var step = stack.peek();

        if (step == null) {
            return Strings.get(plainKey);
        }

        return Strings.get(labeledKey, step.opName());
    }

    /** Declared weakest first: a later constant outranks an earlier one. */
    private enum LabelPrecedence {
        SPAN_OR_TIE,
        PROPERTY,
        ELEMENT,
        LINE
    }

    private static LabelPrecedence precedenceOf(Mutation mutation) {
        return switch (mutation) {
            case LineInsertion _, LineDeletion _ -> LabelPrecedence.LINE;
            case ElementInsertion _, ElementDeletion _, ElementReplacement _, ElementModification _ ->
                LabelPrecedence.ELEMENT;

            case MetadataChange _, LayoutChange _, LineKeyChange _, LineLayoutChange _, LyricsChange _,
                 FontChange _ -> LabelPrecedence.PROPERTY;

            case SpanAddition _, SpanRemoval _, TieAddition _, TieRemoval _ -> LabelPrecedence.SPAN_OR_TIE;
        };
    }

    /** Callers pass a non-empty step. */
    private static Mutation dominantMutation(List<? extends Mutation> step) {
        Mutation dominant = step.getFirst();

        for (var mutation : step) {
            if (precedenceOf(mutation).compareTo(precedenceOf(dominant)) > 0) {
                dominant = mutation;
            }
        }

        return dominant;
    }

    private static String opName(Mutation dominant) {
        return switch (dominant) {
            case ElementInsertion _ -> Strings.get(Strings.ACTION_EDIT_OP_ADD_NOTE);
            case ElementDeletion deletion ->
                Strings.get(Strings.ACTION_EDIT_OP_DELETE_NOTE, deletion.range().size());

            case ElementReplacement _ -> Strings.get(Strings.ACTION_EDIT_OP_REPLACE_NOTE);
            case ElementModification _ -> Strings.get(Strings.ACTION_EDIT_OP_EDIT_NOTE);
            case LineInsertion _ -> Strings.get(Strings.ACTION_EDIT_OP_ADD_LINE);
            case LineDeletion _ -> Strings.get(Strings.ACTION_EDIT_OP_DELETE_LINE);
            case LineKeyChange _ -> Strings.get(Strings.ACTION_EDIT_OP_CHANGE_KEY);
            case LineLayoutChange _, LayoutChange _ -> Strings.get(Strings.ACTION_EDIT_OP_CHANGE_LAYOUT);
            case TieAddition _, TieRemoval _ -> Strings.get(Strings.ACTION_EDIT_OP_TIE);
            case SpanAddition addition -> Strings.get(spanOpNameKey(addition.span()));
            case SpanRemoval removal -> Strings.get(spanOpNameKey(removal.span()));
            case MetadataChange metadataChange -> Strings.get(metadataOpNameKey(metadataChange.field()));
            case FontChange _ -> Strings.get(Strings.ACTION_EDIT_OP_CHANGE_FONTS);
            case LyricsChange _ -> Strings.get(Strings.ACTION_EDIT_OP_EDIT_LYRICS);
        };
    }

    private static String spanOpNameKey(Span<?> span) {
        return switch (span) {
            case Beam _ -> Strings.ACTION_EDIT_OP_BEAMING;
            case Tuplet _ -> Strings.ACTION_EDIT_OP_TUPLET;
            case Hairpin hairpin -> switch (hairpin.getKind()) {
                case CRESCENDO -> Strings.ACTION_EDIT_OP_CRESCENDO;
                case DIMINUENDO -> Strings.ACTION_EDIT_OP_DIMINUENDO;
            };
            case Trill _ -> Strings.ACTION_EDIT_OP_TRILL;
            case Ending _ -> Strings.ACTION_EDIT_OP_ENDING;
        };
    }

    private static String metadataOpNameKey(MetadataField field) {
        return switch (field) {
            case SONG_METADATA -> Strings.ACTION_EDIT_OP_CHANGE_ATTRIBUTION;
            case TEMPO -> Strings.ACTION_EDIT_OP_CHANGE_TEMPO;
            case FOOTNOTES -> Strings.ACTION_EDIT_OP_CHANGE_FOOTNOTES;
        };
    }
}
