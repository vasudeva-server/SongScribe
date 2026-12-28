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

package songscribe.ui.action;

import java.awt.Font;
import java.awt.event.ActionEvent;
import java.util.ArrayList;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Predicate;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.KeyStroke;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.dom.ElementChange;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.OpName;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.font.MusescoreIconFont;
import songscribe.message.HandlerPriority;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.CommandAvailabilityDidChangeNotification;
import songscribe.ui.ComponentKeyBinding;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.ToolTip;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.ScoreViewController;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.EntryChoices;
import songscribe.ui.edit.GraceEntry;
import songscribe.ui.edit.InsertionPointMode;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.PlaybackController;
import songscribe.util.GraphicUtils;

/** Base class for all application actions. */
public abstract class UIAction extends AbstractAction {

    /** A property of an action that decides when it is enabled. */
    public enum Flag {
        /**
         * The action is off in rest mode. While elements are selected, it is off instead when the
         * selection holds a rest.
         */
        DISABLE_IN_REST_MODE,
        DISABLE_WHEN_PLAYING,
        DISABLE_WHEN_EDITING_TEXT,
        DISABLE_WHEN_BAR_SELECTED,
        DISABLE_WHEN_SONG_EMPTY,
        /**
         * Keeps the action enabled while {@link GraceEntry#isInProgress()}. An action lacking
         * it is disabled during a grace note entry, because one that inserts, removes or replaces an
         * element, replays undo, or replaces or serializes the document invalidates what the
         * entry holds. An action carrying it states beside it why it is safe.
         */
        ENABLED_DURING_GRACE_ENTRY,
        DISABLE_IN_SELECT_MODE,
        OPENS_DIALOG,
        DISABLE_WHEN_MIDI_UNAVAILABLE,
        DISABLE_WHEN_GRACE_DURATION_SELECTED,
        /**
         * Keeps the action enabled while {@link InsertionPointMode#isInProgress()}. An action
         * lacking it, the placing operation's own included, is off until the placement is made or
         * abandoned, because an action that changes the song invalidates the index that the
         * placement tracks, and one that starts a placement can do so only while none is pending.
         * An action carrying it states beside it why it is safe.
         */
        ENABLED_DURING_PLACEMENT
    }

    /** An action with a checked state. */
    public interface Selectable {
        boolean isSelected();

        void setSelected(boolean selected);
    }

    /**
     * An action that acts on elements of type {@code E}, and whose checked state can show whether
     * a run of elements already has what the action gives.
     */
    public interface Reflectable<E extends StaffElement> extends Selectable {
        /**
         * Returns {@code null} when this action does not act on the element at all.
         */
        @Nullable E admit(StaffElement element);

        /**
         * @param element an element {@link #admit} returned
         */
        boolean matchesElement(E element);

        /**
         * @param element the element at {@code index} in {@code line}, one {@link #admit} returned
         */
        default boolean canToggle(Line line, int index, E element) {
            return true;
        }

        /**
         * @return true when this action admits at least one element of {@code elementRange} and
         *     can toggle every one it admits
         */
        default boolean appliesTo(ElementRangeInLine elementRange) {
            var line = elementRange.line();

            return holdsForEveryAdmitted(
                elementRange, admitted -> canToggle(line, admitted.index(), admitted.element()));
        }

        /**
         * @return true when this action admits at least one element of {@code elementRange} and
         *     every one it admits matches
         */
        default boolean describes(ElementRangeInLine elementRange) {
            return holdsForEveryAdmitted(elementRange, admitted -> matchesElement(admitted.element()));
        }

        private boolean holdsForEveryAdmitted(
            ElementRangeInLine elementRange, Predicate<? super Admitted<E>> test) {

            var admitted = admittedOf(elementRange);

            return !admitted.isEmpty() && admitted.stream().allMatch(test);
        }

        default List<Admitted<E>> admittedOf(ElementRangeInLine elementRange) {
            var line = elementRange.line();
            var bounds = elementRange.range();
            var admitted = new ArrayList<Admitted<E>>();

            for (var i = bounds.begin(); i <= bounds.end(); i++) {
                var element = admit(line.getElement(i));

                if (element != null) {
                    admitted.add(new Admitted<>(element, i));
                }
            }

            return admitted;
        }

        /**
         * An element of a line that an action acts on.
         *
         * @param index the index of the element in its line
         */
        record Admitted<E extends StaffElement>(E element, int index) {}
    }

    /**
     * A reflectable action that, while no element is selected, chooses what the next click enters.
     */
    public interface EntryChooser<E extends StaffElement> extends Reflectable<E> {
        boolean isChosenIn(EntryChoices choices);

        /**
         * @return {@code choices} with this action's choice made or taken away
         */
        EntryChoices chosenIn(EntryChoices choices, Toggle toggle);

        /** Call it only while no element is selected, after the check mark has its new state. */
        default void choose() {
            var entryState = EditModeManager.getEntryState();
            entryState.choose(chosenIn(entryState.choices(), Toggle.of(isSelected())));
        }
    }

    /** An action that also answers an item of the application menu that the platform provides. */
    @FunctionalInterface
    public interface AppMenuAction {
        /**
         * A title prefix, matched with {@code startsWith}: "About" matches "About SongScribe".
         */
        String getNativeMenuTitle();
    }

    /**
     * Whether an application to a selection gives the elements what the action stands for, or
     * takes it away.
     */
    public enum Toggle {
        APPLY,
        REMOVE;

        public static Toggle of(boolean selected) {
            return selected ? APPLY : REMOVE;
        }
    }

    /** A reflectable action that can be applied to a run of selected elements. */
    public interface SelectionApplicable<E extends StaffElement> extends Reflectable<E> {
        /**
         * Mutates nothing.
         *
         * @return the plan, or {@code null} when the action changes no element of
         *     {@code elementRange}
         */
        SelectionActionApplier.@Nullable Plan plan(ElementRangeInLine elementRange, Toggle toggle);

        default boolean widensColumn() {
            return false;
        }
    }

    /** An action that changes the elements it acts on and leaves each of them in its place. */
    public interface ElementModifiable<E extends StaffElement> extends SelectionApplicable<E> {
        /**
         * Mutates nothing.
         *
         * @param element the element at {@code index} in {@code line}, one {@link #admit} returned
         */
        ElementWrite<? super E> writeFor(Line line, int index, E element, Toggle toggle);

        @Override
        default SelectionActionApplier.@Nullable Plan plan(ElementRangeInLine elementRange, Toggle toggle) {
            var line = elementRange.line();
            var writes = new ArrayList<SelectionActionApplier.Plan.PlannedWrite<?>>();

            for (var admitted : admittedOf(elementRange)) {
                var element = admitted.element();
                writes.add(new SelectionActionApplier.Plan.PlannedWrite<>(
                    element, admitted.index(), writeFor(line, admitted.index(), element, toggle)));
            }

            return SelectionActionApplier.Plan.Writing.of(line, writes);
        }
    }

    /**
     * A reflectable action whose change can make the column it touches wider, so applying it to a
     * selection is refused when the line no longer fits. An action that only stacks vertically
     * above or below the note does not implement this.
     */
    public interface WidensColumn<E extends StaffElement> extends SelectionApplicable<E> {
        @Override
        default boolean widensColumn() {
            return true;
        }
    }

    /**
     * An action that puts a new element in the place of each element it acts on. It always widens:
     * a replacement can be any element type, so its extent is unrelated to the one it displaces.
     */
    public interface ElementReplaceable<E extends StaffElement> extends WidensColumn<E> {
        /**
         * @param element an element {@link #admit} returned
         */
        StaffElement createReplacement(E element);

        @Override
        default SelectionActionApplier.@Nullable Plan plan(ElementRangeInLine elementRange, Toggle toggle) {
            var newElements = new TreeMap<Integer, StaffElement>();

            for (var admitted : admittedOf(elementRange)) {
                newElements.put(admitted.index(), createReplacement(admitted.element()));
            }

            if (newElements.isEmpty()) {
                return null;
            }

            var line = elementRange.line();
            var replacement = new ElementChange.Replacement(line, newElements);

            return new SelectionActionApplier.Plan.Replacing(replacement);
        }
    }

    private static final String FONT_ICON_KEY = "font-icon";

    /** An icon that is a glyph of a font, which Swing's {@link Icon} does not hold. */
    private record FontIcon(String text, Font font) {}

    private final MainFrame mainFrame;

    private final AvailabilityRules rules;

    private final MessageSubscription subscription;

    /**
     * The action is off when it is built. The code that builds it must call
     * {@link #updateEnabledState} after the constructor of its class returns. An action that is not
     * evaluated stays off until the next {@link CommandAvailabilityDidChangeNotification}.
     */
    protected UIAction(MainFrame mainFrame, ActionPresentation presentation, AvailabilityRules rules) {
        super(presentation.name());
        this.mainFrame = mainFrame;
        putValue(ACTION_COMMAND_KEY, presentation.actionCommand());
        putValue(SHORT_DESCRIPTION, presentation.tooltip());
        var icon = presentation.icon();

        if (icon != null) {
            setIcon(icon);
        }

        var accelerator = presentation.accelerator();

        if (accelerator != null) {
            putValue(ACCELERATOR_KEY, accelerator);
            bindKeystroke(accelerator);
        }

        this.rules = rules;
        setEnabled(false);
        subscription = new MessageSubscription(this);
    }

    /**
     * The action's enabled state no longer follows the app afterwards, so the action must not be
     * used again.
     */
    protected final void endSubscription() {
        subscription.dispose();
    }

    protected MainFrame getMainFrame() {
        return mainFrame;
    }

    protected ScoreView getScoreView() {
        return mainFrame.getScoreView();
    }

    protected ScoreViewController getScoreViewController() {
        return mainFrame.getScoreViewController();
    }

    protected MusicEditOperations getMusicEditOperations() {
        return mainFrame.getMusicEditOperations();
    }

    protected Song getSong() {
        return mainFrame.getScoreView().getSong();
    }

    private boolean hasFlag(Flag flag) {
        return rules.flags().contains(flag);
    }

    protected final void setIcon(ActionPresentation.Icon actionIcon) {
        // The value under FONT_ICON_KEY changes last: a button redraws its icon at that change,
        // and must then find the other kind already in its new state.
        switch (actionIcon) {
            case ActionPresentation.Icon.Glyph glyph -> {
                var font = MusescoreIconFont.font().deriveFont((float) glyph.fontSize());
                putValue(LARGE_ICON_KEY, null);
                putValue(FONT_ICON_KEY, new FontIcon(glyph.text(), font));
            }
            case ActionPresentation.Icon.Svg svg ->
                putDrawnIcon(GraphicUtils.getScaledThemedSVGIcon(svg.fileName(), svg.scaledSize()));
            case ActionPresentation.Icon.Image image -> putDrawnIcon(image.image());
        }
    }

    private void putDrawnIcon(Icon icon) {
        putValue(LARGE_ICON_KEY, icon);
        putValue(FONT_ICON_KEY, null);
    }

    /** The call does not make this the action of {@code button}. */
    public void configureButton(AbstractButton button) {
        configureButtonWithoutToolTip(button);
        ToolTip.describe(button, this);
    }

    /**
     * For a button that has a tooltip of its own. The call does not make this the action of
     * {@code button}.
     */
    public void configureButtonWithoutToolTip(AbstractButton button) {
        showIcon(button);

        var selected = (Boolean) getValue(SELECTED_KEY);

        if (selected != null) {
            button.setSelected(selected);
        }

        button.setEnabled(isEnabled());
        button.setActionCommand(getActionCommand());
        button.setName(getActionCommand());
    }

    /**
     * A button whose action is a {@code UIAction} must call this from its
     * {@code actionPropertyChanged}, because Swing carries neither the font icon nor the app's
     * tooltip to a button.
     */
    public void showPropertyChange(AbstractButton button, String propertyName) {
        if (propertyName.equals(FONT_ICON_KEY)) {
            configureButton(button);
        } else if (propertyName.equals(SHORT_DESCRIPTION)) {
            ToolTip.describe(button, this);
        }
    }

    private void showIcon(AbstractButton button) {
        var fontIcon = (FontIcon) getValue(FONT_ICON_KEY);

        if (fontIcon != null) {
            button.setFont(fontIcon.font());
            button.setText(fontIcon.text());
            button.setIcon(null);
        } else {
            var icon = (Icon) getValue(LARGE_ICON_KEY);

            if (icon != null) {
                button.setIcon(icon);
                button.setText(null);
            }
        }
    }

    final void bindKeystroke(KeyStroke keyStroke) {
        new ComponentKeyBinding(ComponentKeyBinding.Scope.IN_FOCUSED_WINDOW, keyStroke, this, this)
            .bindTo(mainFrame.getRootPane());
    }

    protected void setName(String name) {
        putValue(NAME, name);
    }

    public @Nullable String getActionCommand() {
        return (String) getValue(ACTION_COMMAND_KEY);
    }

    public @Nullable KeyStroke getAccelerator() {
        return (KeyStroke) getValue(ACCELERATOR_KEY);
    }

    /**
     * Performs the action also while it is disabled.
     *
     * @param source the control that the user operated, or what stands for it: a
     *     {@link SelectableUIAction} tells a keyboard shortcut from a click by it
     */
    public void perform(Object source) {
        actionPerformed(new ActionEvent(source, ActionEvent.ACTION_PERFORMED, getActionCommand()));
    }

    /**
     * The name reaches only an edit that is made before {@link #performAction} returns, which
     * includes an edit made from a modal dialog that it shows. An edit that is made later, such as
     * from {@code invokeLater}, a {@code Timer} or a {@code SwingWorker}, is given its name where it
     * is made, with {@link Song#withModification(OpName, Runnable)}.
     *
     * @return the name of the undo step this action makes; {@code null} gives the step the name
     *     given around the action, if any, else the name of its main change
     */
    public @Nullable OpName getUndoOpName() {
        return null;
    }

    /**
     * Does nothing while the user drags notes, because undo does not know about their move until
     * the release.
     */
    @Override
    public final void actionPerformed(ActionEvent e) {
        var scoreView = getScoreView();

        if (scoreView.isDraggingNotes()) {
            return;
        }

        scoreView.getUndoHistory().withPendingOpName(getUndoOpName(), () -> performAction(e));

        if (this instanceof Reflectable<?>) {
            scoreView.getActionReflector().describeSelectionAgain();
        }
    }

    protected abstract void performAction(ActionEvent e);

    /**
     * @return whether the action is now enabled
     */
    public boolean updateEnabledState() {
        // If an action is going to be enabled based on a single flag,
        // we have to check the entire context to see if the action can in fact be enabled.
        var scoreView = getScoreView();
        var elementRange = scoreView.getSelectionCoordinator().getSelectedElementRange();
        var activeSelection = elementRange != null;
        var enable =
            enableFromInsertionPointMode() &&
                enableInSelectMode(scoreView) &&
                enableFromTextEditingState() &&
                enableFromPlaybackState() &&
                enableFromMidiState() &&
                enableFromDialogVisibility() &&
                enableFromGraceEntry() &&
                enableInRestMode(activeSelection) &&
                enableFromSelectedElements(scoreView) &&
                enableFromBarSelection(activeSelection) &&
                (elementRange == null || enableFromSelection(elementRange, scoreView)) &&
                enableFromDurationSelection(activeSelection) &&
                enableFromSongState() &&
                enableFromOwnRule();
        setEnabled(enable);
        return enable;
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void commandAvailabilityDidChange(CommandAvailabilityDidChangeNotification message) {
        updateEnabledState();
    }

    private boolean enableInSelectMode(ScoreView score) {
        return (
            !hasFlag(Flag.DISABLE_IN_SELECT_MODE) ||
                !score.isInSelectMode()
        );
    }

    private boolean enableFromSelectedElements(ScoreView score) {
        return rules.acceptsSelection(
            score.getSelectionCoordinator().isLineSelected(), score.getRangeSize());
    }

    private boolean enableInRestMode(boolean activeSelection) {
        if (!hasFlag(Flag.DISABLE_IN_REST_MODE)) {
            return true;
        }

        return activeSelection
            ? !getScoreView().getSelectionCoordinator().selectionHasRests()
            : !EditModeManager.getEntryState().choices().restMode();
    }

    private boolean enableFromPlaybackState() {
        return !hasFlag(Flag.DISABLE_WHEN_PLAYING) || !PlaybackController.isPlaying();
    }

    private boolean enableFromMidiState() {
        return !hasFlag(Flag.DISABLE_WHEN_MIDI_UNAVAILABLE) || MidiController.isAvailable();
    }

    private boolean enableFromDialogVisibility() {
        return !hasFlag(Flag.OPENS_DIALOG) || !getMainFrame().visibleDialogs().any();
    }

    private boolean enableFromGraceEntry() {
        return hasFlag(Flag.ENABLED_DURING_GRACE_ENTRY) || !EditModeManager.getGraceEntry().isInProgress();
    }

    private boolean enableFromInsertionPointMode() {
        return hasFlag(Flag.ENABLED_DURING_PLACEMENT) || !EditModeManager.getInsertionPointMode().isInProgress();
    }

    private boolean enableFromTextEditingState() {
        return (
            !hasFlag(Flag.DISABLE_WHEN_EDITING_TEXT) || !mainFrame.isEditingText()
        );
    }

    private boolean enableFromBarSelection(boolean activeSelection) {
        //noinspection SimplifiableIfStatement
        if (activeSelection) {
            return true;
        }

        return (
            !hasFlag(Flag.DISABLE_WHEN_BAR_SELECTED) ||
                !EditModeManager.getEntryState().choices().type().isNonDuration()
        );
    }

    protected boolean enableFromSelection(ElementRangeInLine elementRange, ScoreView scoreView) {
        if (this instanceof Reflectable<?> reflectable) {
            return reflectable.appliesTo(elementRange);
        }

        return !hasFlag(Flag.DISABLE_WHEN_BAR_SELECTED)
            || scoreView.getSelectionCoordinator().selectionHasDurations();
    }

    private boolean enableFromDurationSelection(boolean activeSelection) {
        // A grace note is always a single undotted pitched note, so rests and dots cannot
        // apply to it. Accidentals and articulations can, and stay enabled so the grace
        // note can be decorated before it is placed.
        return activeSelection
            || !hasFlag(Flag.DISABLE_WHEN_GRACE_DURATION_SELECTED)
            || EditModeManager.getEntryState().choices().type() != ElementType.GRACE_QUAVER;
    }

    /**
     * Every other rule of the action already allows it when this is called, so an override can rely
     * on them.
     *
     * @implSpec An override states the rule over the score, the selection or the document, and
     *     changes nothing.
     */
    protected boolean enableFromOwnRule() {
        return true;
    }

    private boolean enableFromSongState() {
        if (!hasFlag(Flag.DISABLE_WHEN_SONG_EMPTY)) {
            return true;
        }

        return !getSong().isEmpty();
    }
}
