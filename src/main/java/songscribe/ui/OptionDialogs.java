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

package songscribe.ui;

import java.awt.Component;
import java.awt.Container;
import java.awt.Dimension;
import java.awt.Frame;
import java.awt.GraphicsEnvironment;
import java.awt.KeyboardFocusManager;
import java.awt.Window;
import java.util.List;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.JLabel;
import javax.swing.JOptionPane;

import org.jspecify.annotations.Nullable;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import songscribe.Strings;

/**
 * The alerts of the application, which the user acknowledges, and its choice dialogs, which the
 * user answers with one button.
 *
 * <p>A dialog is suppressed while the environment is headless, or after
 * {@code setSuppressDialogs(true)}: no window is shown. A suppressed choice dialog answers its
 * {@link Choice#suppressedAnswer()}.
 *
 * <p>An error alert that is shown beeps, and the message of every alert is logged at the level of
 * its kind, so a caller does neither.
 *
 * <p><strong>A title and a button label are {@code Strings} keys, not text.</strong> A key is a
 * {@code String}, so passing literal text compiles and then fails to resolve. The exception takes
 * already-resolved text: the fatal error message.
 *
 * <p>A {@code null} parent stands for the active window, or for the application's frame when no
 * window is active. Only when neither is on screen is a dialog centered on the screen.
 */
public final class OptionDialogs {

    private static final Logger LOG = LoggerFactory.getLogger(OptionDialogs.class);

    private static final String FATAL_ERROR_TITLE = "Fatal Error";

    // Extra width added to each JOptionPane message label so FlatLaf's fractional/LCD
    // glyph ink, which extends past the integer advance width, is never clipped.
    private static final int MESSAGE_LABEL_CLIP_PAD = 8;

    private static boolean suppressDialogs = false;

    private OptionDialogs() {}

    public static void setSuppressDialogs(boolean suppress) {
        suppressDialogs = suppress;
    }

    public static void showInfoMessage(@Nullable Component parent, Strings.PlainKey titleKey, LocalizedMessage message) {
        showMessageDialog(parent, AlertText.resolve(titleKey, message), Alert.INFORMATION);
    }

    public static void showErrorMessage(@Nullable Component parent, Strings.PlainKey titleKey, LocalizedMessage message) {
        showMessageDialog(parent, AlertText.resolve(titleKey, message), Alert.ERROR);
    }

    /**
     * Takes resolved text and resolves nothing itself, because a fatal error can be that the
     * string resources are missing.
     */
    public static void showFatalErrorMessage(String message) {
        showMessageDialog(null, new AlertText(FATAL_ERROR_TITLE, message), Alert.ERROR);
    }

    public static void showWarningMessage(@Nullable Component parent, Strings.PlainKey titleKey, LocalizedMessage message) {
        showMessageDialog(parent, AlertText.resolve(titleKey, message), Alert.WARNING);
    }

    /**
     * @return the answer of the action pressed, {@link Choice#cancelAnswer()} if Cancel was pressed
     *     or the window was dismissed, or {@link Choice#suppressedAnswer()} if the dialog is
     *     suppressed
     */
    public static <A> A showChoiceDialog(@Nullable Component parent, Choice<A> choice) {
        var title = choice.titleKey().get();
        var message = choice.message().resolve();
        LOG.trace("{}", message);

        if (isSuppressed()) {
            return choice.suppressedAnswer();
        }

        var actions = Stream.concat(Stream.of(choice.firstAction()), choice.otherActions().stream()).toList();
        var options = Stream.concat(actions.stream().map(Button::labelKey), Stream.of(Strings.BUTTON_CANCEL))
            .map(labelKey -> new Option(labelKey.get()))
            .toArray(Option[]::new);
        var defaultIndex = switch (choice.defaultButton()) {
            case FIRST_ACTION -> 0;
            case CANCEL -> options.length - 1;
        };
        var pane = new JOptionPane(
            message,
            choice.messageType().value,
            JOptionPane.DEFAULT_OPTION,
            null,
            options,
            options[defaultIndex]
        );
        showOptionPane(pane, parent, title);

        var pressed = pane.getValue();

        for (var i = 0; i < actions.size(); i++) {
            if (options[i] == pressed) {
                return actions.get(i).answer();
            }
        }

        return choice.cancelAnswer();
    }

    private static void showMessageDialog(@Nullable Component parent, AlertText text, Alert alert) {
        alert.log.accept(text.message());

        if (isSuppressed()) {
            return;
        }

        if (alert.beeps) {
            UIUtils.beep();
        }

        var pane = new JOptionPane(text.message(), alert.icon);
        showOptionPane(pane, parent, text.title());
    }

    private static @Nullable Window defaultParent() {
        var active = KeyboardFocusManager.getCurrentKeyboardFocusManager().getActiveWindow();

        if (active != null) {
            return active;
        }

        for (var frame : Frame.getFrames()) {
            if (frame.isShowing()) {
                return frame;
            }
        }

        return null;
    }

    private static void showOptionPane(JOptionPane pane, @Nullable Component parent, String title) {
        // Pad the message labels BEFORE the dialog is created. createDialog packs the pane
        // exactly once, at whatever the labels then prefer, so padding here folds the clip
        // compensation into that single pack. Padding after createDialog instead would need
        // a second pack, which races the not-yet-settled native peer and clips the widest
        // label the first time such a dialog is shown in the session.
        padMessageLabels(pane);

        var owner = parent != null ? parent : defaultParent();
        var dialog = pane.createDialog(owner, title);

        DialogWindows.addCloseKeys(dialog);
        DialogWindows.position(dialog, owner);
        var membership = VisibleDialogs.newMembership();
        membership.open();

        try {
            dialog.setVisible(true);
        } finally {
            dialog.dispose();
            membership.close();
        }
    }

    /**
     * FlatLaf's subpixel glyph ink extends past the integer advance width that BasicLabelUI
     * sizes the labels to, clipping the last character. A measurement cannot reliably recover
     * that overhang on HiDPI, so the padding is a small fixed amount.
     */
    private static void padMessageLabels(Container container) {
        for (var component : container.getComponents()) {
            if (component instanceof JLabel label) {
                var text = label.getText();

                // Skip icon-only labels (null/empty text), which need no padding.
                if (text != null && !text.isEmpty()) {
                    var current = label.getPreferredSize();
                    var padded = new Dimension(current.width + MESSAGE_LABEL_CLIP_PAD, current.height);

                    label.setPreferredSize(padded);
                    label.setMinimumSize(padded);

                    // The message area is a vertical BoxLayout, which clamps each child's
                    // width to its maximum size; without this the label stays at its old
                    // width even though the Box grew. invalidate busts the layout's cached
                    // sizes so the subsequent pack picks up the new width.
                    label.setMaximumSize(padded);
                    label.invalidate();
                }
            }

            if (component instanceof Container child) {
                padMessageLabels(child);
            }
        }
    }

    private static boolean isSuppressed() {
        return GraphicsEnvironment.isHeadless() || suppressDialogs;
    }

    /** A button of a choice dialog that does something, and the answer that pressing it gives. */
    public record Button<A>(Strings.PlainKey labelKey, A answer) {}

    /** The button of a choice dialog that pressing Return presses. */
    public enum DefaultButton {
        FIRST_ACTION,
        CANCEL
    }

    /**
     * The content of a question that the user answers with one button. Every question has a Cancel
     * button besides its actions, so no action is one. Pressing Cancel and dismissing the window
     * both answer {@code cancelAnswer}.
     *
     * <p>The actions stand in their stated order, then Cancel, and Cancel is on the same side in
     * every question.
     */
    public record Choice<A>(
        Strings.PlainKey titleKey,
        LocalizedMessage message,
        MessageType messageType,
        Button<A> firstAction,
        List<Button<A>> otherActions,
        A cancelAnswer,
        DefaultButton defaultButton,
        A suppressedAnswer
    ) {
        public Choice {
            otherActions = List.copyOf(otherActions);
        }

        /**
         * The action is the default button.
         *
         * @return the question, which answers {@code true} for the action
         */
        public static Choice<Boolean> actionOrCancel(ActionOrCancel content) {
            return new Choice<>(
                content.titleKey(),
                content.message(),
                content.messageType(),
                new Button<>(content.actionKey(), true),
                List.of(),
                false,
                DefaultButton.FIRST_ACTION,
                content.suppressedAnswer()
            );
        }
    }

    /**
     * The content of a question that does one action or cancels it.
     *
     * @param actionKey the key of the label of the action's button
     * @param suppressedAnswer {@code true} to do the action where the dialog is suppressed
     */
    public record ActionOrCancel(
        Strings.PlainKey titleKey,
        LocalizedMessage message,
        MessageType messageType,
        Strings.PlainKey actionKey,
        boolean suppressedAnswer
    ) {}

    /** The icon of a choice dialog. */
    public enum MessageType {
        WARNING(JOptionPane.WARNING_MESSAGE),
        QUESTION(JOptionPane.QUESTION_MESSAGE);

        private final int value;

        MessageType(int value) {
            this.value = value;
        }
    }

    /** The resolved text of an alert. */
    private record AlertText(String title, String message) {

        private static AlertText resolve(Strings.PlainKey titleKey, LocalizedMessage message) {
            return new AlertText(titleKey.get(), message.resolve());
        }
    }

    /** The kind of a message that the user acknowledges. */
    private enum Alert {
        INFORMATION(JOptionPane.INFORMATION_MESSAGE, LOG::trace, false),
        WARNING(JOptionPane.WARNING_MESSAGE, LOG::warn, false),
        ERROR(JOptionPane.ERROR_MESSAGE, LOG::error, true);

        private final int icon;
        private final Consumer<String> log;
        private final boolean beeps;

        Alert(int icon, Consumer<String> log, boolean beeps) {
            this.icon = icon;
            this.log = log;
            this.beeps = beeps;
        }
    }

    /**
     * A button of a choice dialog's {@code JOptionPane}.
     *
     * <p>{@code JOptionPane} labels the button with {@code toString()}, and reports the pressed
     * button as the object itself. It is not a record, so that two equal labels stay two objects.
     */
    private static final class Option {

        private final String label;

        private Option(String label) {
            this.label = label;
        }

        @Override
        public String toString() {
            return label;
        }
    }
}
