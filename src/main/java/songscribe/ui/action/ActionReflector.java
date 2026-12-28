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

import java.util.List;
import java.util.function.Predicate;
import java.util.function.Supplier;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementRangeInLine;
import songscribe.dom.StaffElement;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.EntryStateDidChangeNotification;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.EntryChoices;
import songscribe.ui.selection.Selection;
import songscribe.ui.selection.SelectionCoordinator;

/**
 * Keeps the toolbar actions in step with the score. While a run of elements is selected, an action
 * is on when it describes the run. While a whole line is selected, every action is off. Otherwise an
 * action is on when what the next click enters has what the action gives.
 * <p>
 * An instance lives for the process and cannot be disposed.
 */
public final class ActionReflector {

    private final SelectionCoordinator coordinator;

    private final Supplier<List<UIAction>> actions;

    @Nullable
    private ElementRangeInLine lastReflectedElementRange = null;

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

    @Handler
    public void musicSelectionDidChange(MusicSelectionDidChangeNotification message) {
        triggerReflection();
    }

    @Handler
    public void entryStateDidChange(EntryStateDidChangeNotification message) {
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
        switch (coordinator.selection()) {
            case Selection.Range range -> {
                var run = range.elementRange();

                if (!run.equals(lastReflectedElementRange)) {
                    lastReflectedElementRange = run;
                    selectActionsThat(reflectable -> reflectable.describes(run));
                }
            }

            case Selection.WholeLine _ -> {
                lastReflectedElementRange = null;
                selectActionsThat(_ -> false);
            }

            case Selection.Target _ -> showEntryChoices();
            case null -> showEntryChoices();
        }
    }

    private void showEntryChoices() {
        lastReflectedElementRange = null;
        var choices = EditModeManager.getEntryState().choices();

        selectActionsThat(reflectable ->
            reflectable instanceof UIAction.EntryChooser<?> chooser && chooser.isChosenIn(choices));
    }

    private void selectActionsThat(Predicate<UIAction.Reflectable<?>> test) {
        for (var reflectable : getReflectableActions()) {
            reflectable.setSelected(test.test(reflectable));
        }
    }

    /**
     * What the next click enters becomes what {@code element} has. Call it only while no element
     * and no line is selected.
     *
     * @param element an element on a line
     */
    public void takeChoicesFrom(StaffElement element) {
        var line = element.requireParentLine();
        var run = ElementRangeInLine.single(line, line.getElementIndex(element));
        var choices = EntryChoices.DEFAULT;

        for (var reflectable : getReflectableActions()) {
            if (reflectable instanceof UIAction.EntryChooser<?> chooser && chooser.describes(run)) {
                choices = chooser.chosenIn(choices, UIAction.Toggle.APPLY);
            }
        }

        EditModeManager.getEntryState().choose(choices);
    }
}
