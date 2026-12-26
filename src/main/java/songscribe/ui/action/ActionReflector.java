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

package songscribe.ui.action;

import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Predicate;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementRangeInLine;
import songscribe.dom.StaffElement;
import songscribe.hit.HitTarget;
import songscribe.message.HandlerPriority;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.ui.component.ScoreView;
import songscribe.ui.selection.Selection;
import songscribe.ui.selection.SelectionCoordinator;

/**
 * Keeps the toolbar actions in step with the score's selection.
 * <p>
 * While something is selected, the actions describe the selection rather than the user's
 * standing choices, so their states are saved as a selection becomes active and restored when
 * it goes away.
 */
public final class ActionReflector {

    private final ScoreView scoreView;

    private final SelectionCoordinator coordinator;

    private final Map<UIAction, ActionState> savedActionStates = new IdentityHashMap<>();

    @Nullable
    private ElementRangeInLine lastReflectedElementRange = null;

    private record ActionState(boolean selected, boolean enabled) {}

    /** What the selection does to the actions. */
    private sealed interface Effect {

        /** The user's choices are saved, and the actions describe the run. */
        record DescribeRun(ElementRangeInLine run) implements Effect {}

        /** The user's choices are saved, and every action is off. */
        record TurnOff() implements Effect {}

        /** The user's choices are saved, and the actions stay as they are. */
        record Freeze() implements Effect {}

        /** The user's choices come back. */
        record Restore() implements Effect {}
    }

    public ActionReflector(ScoreView scoreView, SelectionCoordinator coordinator) {
        this.scoreView = scoreView;
        this.coordinator = coordinator;
        MessageSubscription.addProcessListener(this);
    }

    private <T> List<T> collectActions(Class<? extends T> type, Predicate<? super UIAction> filter) {
        return Actions.allActions().stream()
            .filter(action -> filter.test(action) && type.isInstance(action))
            .<T>map(type::cast)
            .toList();
    }

    private List<UIAction.Reflectable<?>> getReflectableActions() {
        // A class literal names only the raw interface, so discovery cannot see each
        // implementor's type argument. No use needs it: none passes an element of that type.
        @SuppressWarnings("unchecked")
        var discovered =
            (List<UIAction.Reflectable<?>>) (List<?>) collectActions(
                UIAction.Reflectable.class,
                action -> true
            );

        return discovered;
    }

    /**
     * Includes non-reflectable actions with DISABLE_WHEN_BAR_SELECTED, whose enabled state
     * may change due to mutual exclusivity.
     */
    private List<UIAction> getManagedActions() {
        return collectActions(
            UIAction.class,
            action -> action instanceof UIAction.Reflectable
                || action.hasFlag(UIAction.Flag.DISABLE_WHEN_BAR_SELECTED)
        );
    }

    public void saveActionStates() {
        if (!savedActionStates.isEmpty()) {
            return;
        }

        for (var action : getManagedActions()) {
            var selected = (action instanceof UIAction.Selectable selectable)
                && selectable.isSelected();
            savedActionStates.put(action, new ActionState(selected, action.isEnabled()));
        }
    }

    private void restoreActionStates() {
        for (var entry : savedActionStates.entrySet()) {
            var action = entry.getKey();
            var state = entry.getValue();

            if (action instanceof UIAction.Selectable selectable) {
                selectable.setSelected(state.selected());
            }

            action.setEnabled(state.enabled());
        }

        savedActionStates.clear();
    }

    /**
     * The restore after a mutation such as a delete: saved enabled states are stale and
     * re-derived, saved selected states are the user's intent and are kept. Discarding them
     * would latch both duration action groups empty for the rest of the session.
     */
    public void restoreSelectedActionStates() {
        for (var entry : savedActionStates.entrySet()) {
            if (entry.getKey() instanceof UIAction.Selectable selectable) {
                selectable.setSelected(entry.getValue().selected());
            }
        }

        savedActionStates.clear();
    }

    /**
     * The restore for a mode that disables every action lacking {@code flag}, such as grace mode
     * with {@link UIAction.Flag#ENABLED_IN_GRACE_MODE}: each such action gets back the enabled
     * state it had when the states were saved. Selection is not restored, because the mode does
     * not change the selection of an action it disables, and a selection it does change, such as
     * the duration group's, is the user's current choice.
     */
    public void restoreEnabledStatesLackingFlag(UIAction.Flag flag) {
        for (var entry : savedActionStates.entrySet()) {
            var action = entry.getKey();

            if (!action.hasFlag(flag)) {
                action.setEnabled(entry.getValue().enabled());
            }
        }

        savedActionStates.clear();
    }

    private Effect effectOfSelection() {
        return switch (coordinator.selection()) {
            case null -> new Effect.Restore();
            case Selection.Range range -> new Effect.DescribeRun(range.elementRange());
            case Selection.WholeLine _ -> new Effect.TurnOff();
            case Selection.Target(_, HitTarget.Lyric _) -> new Effect.Restore();
            case Selection.Target _ -> new Effect.Freeze();
        };
    }

    @Handler(priority = HandlerPriority.HIGH)
    public void musicSelectionDidChangeSaveRestoreActionStates(MusicSelectionDidChangeNotification message) {
        switch (effectOfSelection()) {
            case Effect.DescribeRun(var run) -> {
                if (!run.equals(lastReflectedElementRange)) {
                    saveActionStates();
                }
            }

            case Effect.TurnOff _, Effect.Freeze _ -> saveActionStates();
            case Effect.Restore _ -> restoreActionStates();
        }
    }

    /** Fires at {@link HandlerPriority#LOW} so it runs after all UIAction handlers. */
    @Handler
    public void musicSelectionDidChangeReflectSelection(MusicSelectionDidChangeNotification message) {
        triggerReflection();
    }

    @Handler(priority = HandlerPriority.HIGH)
    public void songDidChangeInvalidateReflectionGuard(SongDidChangeNotification message) {
        // A range equal to the last reflected one may no longer describe the same content: an undo
        // can change the elements and keep the range.
        lastReflectedElementRange = null;
    }

    @Handler
    public void songDidChangeReflectSelection(SongDidChangeNotification message) {
        var elementRange = coordinator.getSelectedElementRange();

        if (elementRange == null) {
            return;
        }

        if (!message.getBatch().linesTouched().contains(elementRange.line())) {
            return;
        }

        triggerReflection();
    }

    private void triggerReflection() {
        switch (effectOfSelection()) {
            case Effect.DescribeRun(var run) -> {
                if (!run.equals(lastReflectedElementRange)) {
                    lastReflectedElementRange = run;
                    reflect(run.elements());
                }
            }

            case Effect.TurnOff _ -> {
                lastReflectedElementRange = null;
                turnOffActions();
            }

            case Effect.Freeze _, Effect.Restore _ -> lastReflectedElementRange = null;
        }
    }

    private void turnOffActions() {
        for (var reflectable : getReflectableActions()) {
            reflectable.setSelected(false);
        }

        updateGraceNoteActionEnabled(false);
    }

    public void reflectElement(StaffElement element) {
        reflect(List.of(element));
    }

    private void reflect(List<StaffElement> elements) {
        for (var reflectable : getReflectableActions()) {
            reflectable.setSelected(reflectable.describes(elements));
        }

        updateGraceNoteActionEnabled(elements.stream().anyMatch(element -> element.getType().isGraceNote()));
    }

    private void updateGraceNoteActionEnabled(boolean hasGraceNote) {
        // A grace note can only be inserted, not applied to existing notes.
        Actions.GRACE_EIGHTH_NOTE_ACTION.setEnabled(!scoreView.isInSelectMode() && hasGraceNote);
    }
}
