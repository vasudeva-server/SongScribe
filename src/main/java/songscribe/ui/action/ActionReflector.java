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
import java.util.function.Supplier;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementRangeInLine;
import songscribe.dom.StaffElement;
import songscribe.message.HandlerPriority;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.ui.selection.Selection;
import songscribe.ui.selection.SelectionCoordinator;

/**
 * Keeps the toolbar actions in step with what the score describes: the selection, or in grace
 * mode the host note.
 * <p>
 * While the actions describe a selection, the user's choices are saved, and they come back when
 * the selection goes.
 * <p>
 * An instance lives for the process and cannot be disposed.
 */
public final class ActionReflector {

    private final SelectionCoordinator coordinator;

    private final Supplier<List<UIAction>> actions;

    /** Null while the actions show the user's choices. */
    private @Nullable Map<UIAction.Reflectable<?>, Boolean> savedChoices = null;

    @Nullable
    private ElementRangeInLine lastReflectedElementRange = null;

    /** What the selection does to the actions. */
    private sealed interface Effect {

        /** The user's choices are saved, and the actions describe the run. */
        record DescribeRun(ElementRangeInLine run) implements Effect {}

        /** The user's choices are saved, and every action is off. */
        record TurnOff() implements Effect {}

        /** The user's choices come back. */
        record Restore() implements Effect {}
    }

    /**
     * @param actions read on each use, because the list is still empty when the reflector is
     *                constructed
     */
    public ActionReflector(SelectionCoordinator coordinator, Supplier<List<UIAction>> actions) {
        this.coordinator = coordinator;
        this.actions = actions;
        MessageSubscription.addProcessListener(this);
    }

    private List<UIAction.Reflectable<?>> getReflectableActions() {
        return actions.get().stream()
            .filter(UIAction.Reflectable.class::isInstance)
            .<UIAction.Reflectable<?>>map(action -> (UIAction.Reflectable<?>) action)
            .toList();
    }

    private void saveChoices() {
        if (savedChoices != null) {
            return;
        }

        var choices = new IdentityHashMap<UIAction.Reflectable<?>, Boolean>();

        for (var reflectable : getReflectableActions()) {
            choices.put(reflectable, reflectable.isSelected());
        }

        savedChoices = choices;
    }

    private void restoreChoices() {
        if (savedChoices == null) {
            return;
        }

        savedChoices.forEach(UIAction.Selectable::setSelected);
        savedChoices = null;
    }

    private Effect effectOfSelection() {
        return switch (coordinator.selection()) {
            case null -> new Effect.Restore();
            case Selection.Range range -> new Effect.DescribeRun(range.elementRange());
            case Selection.WholeLine _ -> new Effect.TurnOff();
            case Selection.Target _ -> new Effect.Restore();
        };
    }

    /**
     * Runs before every handler that works out the enabled state of an action, because with
     * nothing selected that state depends on which buttons the user chose. {@code TupletAction}
     * has one at {@link HandlerPriority#HIGH}.
     */
    @Handler(priority = HandlerPriority.ABOVE_HIGH)
    public void musicSelectionDidChangeSaveRestoreActionStates(MusicSelectionDidChangeNotification message) {
        switch (effectOfSelection()) {
            case Effect.DescribeRun _, Effect.TurnOff _ -> saveChoices();
            case Effect.Restore _ -> restoreChoices();
        }
    }

    @Handler
    public void musicSelectionDidChangeReflectSelection(MusicSelectionDidChangeNotification message) {
        triggerReflection();
    }

    @Handler
    public void songDidChange(SongDidChangeNotification message) {
        // A range equal to the last reflected one may no longer describe the same content: an undo
        // can change the elements and keep the range.
        lastReflectedElementRange = null;

        var elementRange = coordinator.getSelectedElementRange();

        if (elementRange != null && message.getBatch().linesTouched().contains(elementRange.line())) {
            triggerReflection();
        }
    }

    /**
     * Call it when a button changed and neither the selection nor the song did, or the buttons
     * keep showing what the selected elements do not have.
     */
    public void describeSelectionAgain() {
        lastReflectedElementRange = null;
        triggerReflection();
    }

    private void triggerReflection() {
        switch (effectOfSelection()) {
            case Effect.DescribeRun(var run) -> {
                if (!run.equals(lastReflectedElementRange)) {
                    lastReflectedElementRange = run;
                    reflect(run);
                }
            }

            case Effect.TurnOff _ -> {
                lastReflectedElementRange = null;
                turnOffActions();
            }

            case Effect.Restore _ -> lastReflectedElementRange = null;
        }
    }

    private void turnOffActions() {
        for (var reflectable : getReflectableActions()) {
            reflectable.setSelected(false);
        }
    }

    /**
     * What the actions then show becomes the user's choice. Call it only while no element or line
     * is selected.
     *
     * @param element an element on a line
     */
    public void reflectElement(StaffElement element) {
        var line = element.requireParentLine();
        reflect(ElementRangeInLine.single(line, line.getElementIndex(element)));
    }

    private void reflect(ElementRangeInLine elementRange) {
        for (var reflectable : getReflectableActions()) {
            reflectable.setSelected(reflectable.describes(elementRange));
        }
    }
}
