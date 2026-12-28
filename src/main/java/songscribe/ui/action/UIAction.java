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
import java.util.Arrays;
import java.util.List;
import java.util.TreeMap;
import java.util.function.Predicate;
import javax.swing.AbstractAction;
import javax.swing.AbstractButton;
import javax.swing.Icon;
import javax.swing.KeyStroke;

import net.engio.mbassy.listener.Handler;
import org.jspecify.annotations.Nullable;

import songscribe.binding.Bindings;
import songscribe.dom.ElementChange;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.OpName;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.font.MusescoreIconFont;
import songscribe.message.HandlerPriority;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.BarWasSelectedNotification;
import songscribe.message.notification.DialogVisibilityDidChangeNotification;
import songscribe.message.notification.DurationWasSelectedNotification;
import songscribe.message.notification.GraceEntryDidChangeNotification;
import songscribe.message.notification.InsertionPointModeDidChangeNotification;
import songscribe.message.notification.LintInputsDidChangeNotification;
import songscribe.message.notification.ModeDidChangeNotification;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.PlaybackStateDidChangeNotification;
import songscribe.message.notification.RestModeDidChangeNotification;
import songscribe.message.notification.TextEditingDidChangeNotification;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.ComponentKeyBinding;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.ToolTip;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.ScoreViewController;
import songscribe.ui.edit.EditModeManager;
import songscribe.ui.edit.GraceEntry;
import songscribe.ui.edit.InsertionPointMode;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.PlaybackController;
import songscribe.util.GraphicUtils;

/**
 * Base class for all application actions. Subclasses override
 * {@link #performAction(ActionEvent)}, never {@link #actionPerformed(ActionEvent)}.
 *
 * <p>The undo op-name is captured only by a modification bracket opened synchronously during
 * dispatch (a modal dialog qualifies). A bracket opened off-stack ({@code invokeLater},
 * {@code Timer}, {@code SwingWorker}) declares its name with the labeled
 * {@code withModification(String, Runnable)} overload instead.
 */
public class UIAction extends AbstractAction {

    public enum Flag {
        NONE(0),
        REQUIRES_EMPTY_SELECTION(1),
        REQUIRES_SELECTION(1 << 1),
        REQUIRES_SINGLE_SELECTION(1 << 2),
        REQUIRES_OPTIONAL_SINGLE_SELECTION(1 << 3),
        REQUIRES_MULTIPLE_SELECTION(1 << 4),
        REQUIRES_OPTIONAL_MULTIPLE_SELECTION(1 << 5),
        DISABLE_IN_REST_MODE(1 << 6),
        DISABLE_WHEN_PLAYING(1 << 7),
        DISABLE_WHEN_EDITING_TEXT(1 << 8),
        DISABLE_WHEN_BAR_SELECTED(1 << 9),
        ENABLE_WHEN_DURATION_SELECTED(1 << 10),
        DISABLE_WHEN_SONG_EMPTY(1 << 11),
        /**
         * Keeps the action enabled while {@link GraceEntry#isInProgress()}. An action lacking
         * it is disabled during a grace note entry, because one that inserts, removes or replaces an
         * element, replays undo, or replaces or serializes the document invalidates what the
         * entry holds. An action carrying it states beside it why it is safe.
         */
        ENABLED_DURING_GRACE_ENTRY(1 << 12),
        DISABLE_IN_SELECT_MODE(1 << 13),
        OPENS_DIALOG(1 << 14),
        DISABLE_WHEN_MIDI_UNAVAILABLE(1 << 15),
        DISABLE_WHEN_LINE_SELECTED(1 << 16),
        DISABLE_WHEN_GRACE_DURATION_SELECTED(1 << 17),
        ENABLE_WHEN_LINE_SELECTED(1 << 18),
        REQUIRES_ANNOTATABLE_ELEMENT(1 << 19),
        DISABLE_WHEN_PLAYBACK_BLOCKED(1 << 20),
        /**
         * Keeps the action enabled while {@link InsertionPointMode#isInProgress()}. An action
         * lacking it, the placing operation's own included, is off until the placement is made or
         * abandoned, because an action that changes the song invalidates the index that the
         * placement tracks, and one that starts a placement can do so only while none is pending.
         * An action carrying it states beside it why it is safe.
         */
        ENABLED_DURING_PLACEMENT(1 << 21);

        private final int value;

        Flag(int value) {
            this.value = value;
        }

        public int getValue() {
            return value;
        }
    }

    public interface Selectable {
        boolean isSelected();

        void setSelected(boolean selected);
    }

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

    @FunctionalInterface
    public interface AppMenuAction {
        /**
         * A title prefix, matched with {@code startsWith}: "About" matches "About SongScribe".
         */
        String getNativeMenuTitle();
    }

    public enum Toggle {
        APPLY,
        REMOVE;

        public static Toggle of(boolean selected) {
            return selected ? APPLY : REMOVE;
        }
    }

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
                    element, writeFor(line, admitted.index(), element, toggle)));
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
     * Always widens: a replacement can be any element type, so its extent is unrelated to the
     * one it displaces.
     */
    public interface ElementReplaceable<E extends StaffElement> extends WidensColumn<E> {
        /**
         * @param element an element {@link #admit} returned
         */
        StaffElement createReplacement(E element);

        @Override
        default SelectionActionApplier.@Nullable Plan plan(ElementRangeInLine elementRange, Toggle toggle) {
            if (toggle == Toggle.REMOVE) {
                return null;
            }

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

    private record FontIcon(String text, Font font) {}

    private final MainFrame mainFrame;

    private int flags = 0;

    /**
     * {@code null} if the action declares no static name.
     */
    private @Nullable OpName undoOpName = null;

    private final MessageSubscription subscription;

    private final Bindings preferenceBindings = new Bindings();

    public UIAction(MainFrame mainFrame, ActionPresentation presentation, Flag... flags) {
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

        setFlags(flags);
        subscription = new MessageSubscription(this);

        if (hasFlag(Flag.DISABLE_WHEN_PLAYBACK_BLOCKED)) {
            preferenceBindings.onNotify(
                Prefs.property(PrefsKey.PLAY_WITH_REPEATS), this::updateEnabledState);
        }
    }

    /**
     * The action's enabled state no longer follows the app afterwards, so the action must not be
     * used again.
     */
    protected final void endSubscription() {
        subscription.dispose();
        preferenceBindings.dispose();
    }

    protected static Flag[] withFlags(Flag[] base, Flag... extra) {
        var merged = Arrays.copyOf(base, base.length + extra.length);
        System.arraycopy(extra, 0, merged, base.length, extra.length);
        return merged;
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

    public void setFlags(Flag... flags) {
        for (var flag : flags) {
            this.flags |= flag.getValue();
        }

        // We assume setFlags is called in the constructor. If any flags
        // require a selection, we assume there is no selection and disable
        // the action.
        if (
            hasFlag(Flag.REQUIRES_SELECTION) ||
                hasFlag(Flag.REQUIRES_SINGLE_SELECTION) ||
                hasFlag(Flag.REQUIRES_MULTIPLE_SELECTION) ||
                hasFlag(Flag.DISABLE_WHEN_SONG_EMPTY)
        ) {
            setEnabled(false);
        }
    }

    public boolean hasFlag(Flag flag) {
        return (flags & flag.getValue()) != 0;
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

    public @Nullable String getName() {
        return (String) getValue(NAME);
    }

    public void setName(String name) {
        putValue(NAME, name);
    }

    public @Nullable String getActionCommand() {
        return (String) getValue(ACTION_COMMAND_KEY);
    }

    public @Nullable KeyStroke getAccelerator() {
        return (KeyStroke) getValue(ACCELERATOR_KEY);
    }

    public boolean perform(@Nullable Object source) {
        actionPerformed(
            new ActionEvent(
                (source != null) ? source : this,
                ActionEvent.ACTION_PERFORMED,
                getActionCommand()
            )
        );
        return true;
    }

    /**
     * @param undoOpName the name of the undo step this action makes; {@code null} gives the step
     *     the name given around the action, if any, else the name of its main change
     */
    protected void setUndoOpName(@Nullable OpName undoOpName) {
        this.undoOpName = undoOpName;
    }

    public @Nullable OpName getUndoOpName() {
        return undoOpName;
    }

    /**
     * Does nothing while the user drags notes, because undo does not know about their move until
     * the release.
     */
    @Override
    public void actionPerformed(ActionEvent e) {
        var scoreView = getScoreView();

        if (scoreView.isDraggingNotes()) {
            return;
        }

        scoreView.getUndoHistory().withPendingOpName(getUndoOpName(), () -> performAction(e));

        if (this instanceof Reflectable<?>) {
            scoreView.getActionReflector().describeSelectionAgain();
        }
    }

    protected void performAction(ActionEvent e) {
    }

    public boolean updateEnabledState() {
        // If an action is going to be enabled based on a single flag,
        // we have to check the entire context to see if the action can in fact be enabled.
        var scoreView = getScoreView();
        var activeSelection = hasSelectedElements();
        var enable =
            enableFromInsertionPointMode() &&
                enableInSelectMode(scoreView) &&
                enableFromTextEditingState() &&
                enableFromPlaybackState() &&
                enableFromPlaybackBlock() &&
                enableFromMidiState() &&
                enableFromDialogVisibility() &&
                enableFromGraceEntry() &&
                enableInRestMode(activeSelection) &&
                enableFromSelectionSize(scoreView) &&
                enableFromBarSelection(activeSelection) &&
                enableFromSelection(activeSelection, scoreView) &&
                enableFromDurationSelection(activeSelection) &&
                enableFromLineSelection(scoreView) &&
                enableFromSongState() &&
                enableFromOwnRule();
        setEnabled(enable);
        return enable;
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void modeDidChange(ModeDidChangeNotification message) {
        updateEnabledState();
    }

    protected boolean enableInSelectMode(ScoreView score) {
        return (
            !hasFlag(Flag.DISABLE_IN_SELECT_MODE) ||
                !score.isInSelectMode()
        );
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void musicSelectionDidChange(
        MusicSelectionDidChangeNotification message
    ) {
        updateEnabledState();
    }

    /**
     * For a selected line, {@link Flag#ENABLE_WHEN_LINE_SELECTED} answers true, whatever number of
     * elements the action needs.
     */
    protected boolean enableFromSelectionSize(ScoreView score) {
        if (hasFlag(Flag.ENABLE_WHEN_LINE_SELECTED)
                && score.getSelectionCoordinator().isLineSelected()) {
            return true;
        }

        var size = score.getRangeSize();

        if (hasFlag(Flag.REQUIRES_SELECTION)) {
            return size > 0;
        }

        if (hasFlag(Flag.REQUIRES_EMPTY_SELECTION)) {
            return size == 0;
        }

        if (hasFlag(Flag.REQUIRES_SINGLE_SELECTION)) {
            return size == 1;
        }

        if (hasFlag(Flag.REQUIRES_OPTIONAL_SINGLE_SELECTION)) {
            return size <= 1;
        }

        if (hasFlag(Flag.REQUIRES_MULTIPLE_SELECTION)) {
            return size > 1;
        }

        return (
            !hasFlag(Flag.REQUIRES_OPTIONAL_MULTIPLE_SELECTION) ||
                (size == 0) ||
                (size > 1)
        );
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void restModeDidChange(RestModeDidChangeNotification message) {
        updateEnabledState();
    }

    protected boolean enableInRestMode(boolean activeSelection) {
        if (!hasFlag(Flag.DISABLE_IN_REST_MODE)) {
            return true;
        }

        // While elements are selected, the Rest button describes them, and it can still describe
        // the selection before this one.
        return activeSelection
            ? !getScoreView().getSelectionCoordinator().selectionHasRests()
            : !Actions.REST_ACTION.isSelected();
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void playbackStateDidChange(PlaybackStateDidChangeNotification message) {
        updateEnabledState();
    }

    protected boolean enableFromPlaybackState() {
        return !hasFlag(Flag.DISABLE_WHEN_PLAYING) || !PlaybackController.isPlaying();
    }

    /**
     * Reads the preference, not the playback controller, so the answer does not depend on which
     * observer of the preference runs first.
     */
    protected boolean enableFromPlaybackBlock() {
        return !hasFlag(Flag.DISABLE_WHEN_PLAYBACK_BLOCKED)
            || PlaybackController.isPlaying()
            || !Prefs.get(PrefsKey.PLAY_WITH_REPEATS)
            || !getScoreView().getLintReport().blocksPlaybackWithRepeats();
    }

    protected boolean enableFromMidiState() {
        return !hasFlag(Flag.DISABLE_WHEN_MIDI_UNAVAILABLE) || MidiController.isAvailable();
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void dialogVisibilityDidChange(DialogVisibilityDidChangeNotification message) {
        if (hasFlag(Flag.OPENS_DIALOG)) {
            updateEnabledState();
        }
    }

    private boolean enableFromDialogVisibility() {
        return !hasFlag(Flag.OPENS_DIALOG) || !getMainFrame().visibleDialogs().any();
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void graceEntryDidChange(GraceEntryDidChangeNotification message) {
        updateEnabledState();
    }

    protected boolean enableFromGraceEntry() {
        return hasFlag(Flag.ENABLED_DURING_GRACE_ENTRY) || !EditModeManager.getGraceEntry().isInProgress();
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void insertionPointModeDidChange(InsertionPointModeDidChangeNotification message) {
        updateEnabledState();
    }

    protected boolean enableFromInsertionPointMode() {
        return hasFlag(Flag.ENABLED_DURING_PLACEMENT) || !EditModeManager.getInsertionPointMode().isInProgress();
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void textEditingDidChange(TextEditingDidChangeNotification message) {
        updateEnabledState();
    }

    protected boolean enableFromTextEditingState() {
        return (
            !hasFlag(Flag.DISABLE_WHEN_EDITING_TEXT) || !mainFrame.isEditingText()
        );
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    protected void barWasSelected(BarWasSelectedNotification message) {
        updateEnabledState();
    }

    protected boolean enableFromBarSelection(boolean activeSelection) {
        //noinspection SimplifiableIfStatement
        if (activeSelection) {
            return true;
        }

        return (
            !hasFlag(Flag.DISABLE_WHEN_BAR_SELECTED) ||
                !Actions.NON_DURATION_ACTION_GROUP.anySelected()
        );
    }

    protected boolean enableFromSelection(boolean activeSelection, ScoreView scoreView) {
        if (!activeSelection) {
            return true;
        }

        var coordinator = scoreView.getSelectionCoordinator();

        if (this instanceof Reflectable<?> reflectable) {
            var elementRange = coordinator.getSelectedElementRange();

            return elementRange != null && reflectable.appliesTo(elementRange);
        }

        if (hasFlag(Flag.DISABLE_WHEN_BAR_SELECTED)) {
            return coordinator.selectionHasDurations();
        }

        //noinspection SimplifiableIfStatement
        if (hasFlag(Flag.REQUIRES_ANNOTATABLE_ELEMENT)) {
            return coordinator.selectionCanCarryAnnotation();
        }

        return true;
    }

    /** For a selected line, {@link Flag#DISABLE_WHEN_LINE_SELECTED} answers false. */
    protected boolean enableFromLineSelection(ScoreView scoreView) {
        return (
            !hasFlag(Flag.DISABLE_WHEN_LINE_SELECTED) ||
                !scoreView.getSelectionCoordinator().isLineSelected()
        );
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void durationWasSelected(DurationWasSelectedNotification message) {
        updateEnabledState();
    }

    @SuppressWarnings("ObjectEquality")
    protected boolean enableFromDurationSelection(boolean activeSelection) {
        if (activeSelection) {
            return true;
        }

        if (!hasFlag(Flag.ENABLE_WHEN_DURATION_SELECTED)) {
            return true;
        }

        var duration = Actions.DURATION_ACTION_GROUP.getSelected();

        // A grace note is always a single undotted pitched note, so rests and dots cannot
        // apply to it. Accidentals and articulations can, and stay enabled so the grace
        // note can be decorated before it is placed.
        return !(hasFlag(Flag.DISABLE_WHEN_GRACE_DURATION_SELECTED)
            && (duration == Actions.GRACE_EIGHTH_NOTE_ACTION));
    }

    @Handler(priority = HandlerPriority.MEDIUM)
    public void lintInputsDidChange(LintInputsDidChangeNotification message) {
        updateEnabledState();
    }

    protected SelectionActionApplier.Outcome applyToSelectionIfActive() {
        if (!(this instanceof SelectionApplicable<?> applicable)) {
            return SelectionActionApplier.Outcome.NO_ELEMENTS_SELECTED;
        }

        var score = getScoreView();
        var elementRange = score.getSelectionCoordinator().getSelectedElementRange();

        if (elementRange == null) {
            return SelectionActionApplier.Outcome.NO_ELEMENTS_SELECTED;
        }

        return SelectionActionApplier.apply(
            score, elementRange, applicable, Toggle.of(applicable.isSelected()));
    }

    private boolean hasSelectedElements() {
        return getScoreView()
            .getSelectionCoordinator()
            .hasSelectedElements();
    }

    /**
     * The last check, so it runs only when every flag allows the action: the action's own rule
     * for whether it is enabled. Answers {@code true} unless a subclass overrides it.
     *
     * @implSpec An override states the action's own rule over the score, the selection or the
     *     document, and changes nothing. It may assume the checks above it have passed.
     */
    protected boolean enableFromOwnRule() {
        return true;
    }

    protected boolean enableFromSongState() {
        if (!hasFlag(Flag.DISABLE_WHEN_SONG_EMPTY)) {
            return true;
        }

        return !getSong().isEmpty();
    }
}
