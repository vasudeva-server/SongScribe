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

package songscribe.e2e;

import java.awt.Component;
import java.awt.Desktop;
import java.awt.Frame;
import java.awt.GraphicsConfiguration;
import java.awt.KeyboardFocusManager;
import java.awt.Point;
import java.awt.Rectangle;
import java.awt.Toolkit;
import java.awt.desktop.AppForegroundEvent;
import java.awt.desktop.AppForegroundListener;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicBoolean;
import java.util.function.Predicate;
import javax.swing.AbstractButton;
import javax.swing.Action;
import javax.swing.JMenu;
import javax.swing.JMenuItem;
import javax.swing.KeyStroke;
import javax.swing.MenuElement;
import javax.swing.SwingUtilities;

import org.assertj.swing.core.BasicRobot;
import org.assertj.swing.core.GenericTypeMatcher;
import org.assertj.swing.core.Robot;
import org.assertj.swing.edt.FailOnThreadViolationRepaintManager;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.exception.ComponentLookupException;
import org.assertj.swing.fixture.FrameFixture;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.jspecify.annotations.Nullable;
import org.slf4j.LoggerFactory;

import songscribe.dom.Dots;
import songscribe.dom.ElementType;
import songscribe.message.MessageCenter;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.ui.OptionDialogs;
import songscribe.ui.UIUtils;
import songscribe.ui.action.Actions;
import songscribe.ui.action.AnnotationAction;
import songscribe.ui.action.BeatChangeAction;
import songscribe.ui.action.DotAction;
import songscribe.ui.action.ElementTypeAction;
import songscribe.ui.action.GraceNoteAction;
import songscribe.ui.action.KeyChangeAction;
import songscribe.ui.action.TempoChangeAction;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.BarlinePopupButton;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.MainFrameAccess;
import songscribe.ui.component.SongDocument;
import songscribe.ui.edit.EntryChoices;
import songscribe.ui.playback.MidiController;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;

/**
 * Drives the application as a whole: its main window, the mouse and the keyboard, and its toolbar
 * and menu commands.
 * <p>
 * Call a method of any driver that answers a live window component or song object, such as
 * {@code ScoreDriver.song()}, on the event thread, unless the driver says otherwise, because the
 * test can otherwise read a half-changed song. Every other method moves to that thread itself,
 * except {@link #mainFrame()}, {@link #actions()} and the methods that answer one of its commands.
 * <p>
 * The start of the application is attempted once for the process, with the first driver. When it
 * succeeds, the main window lives and MIDI stays open for the rest of the run. When it does not,
 * the creation of every driver fails, with the first failure as the cause.
 * <p>
 * Each driver holds the robot's screen lock until {@link #cleanUp}, and the next driver cannot be
 * created before then.
 */
final class AppDriver {

    /** A driver must exist, because the main window is built with the first one. */
    static MainFrame mainFrame() {
        return requireStarted().frame();
    }

    /** A driver must exist, because the main window is built with the first one. */
    static Actions actions() {
        return AppDriver.mainFrame().getActions();
    }

    static GraceNoteAction graceEighthNoteAction() {
        return onlyOfType(actions().durationActionGroup.getActions(), GraceNoteAction.class);
    }

    static ElementTypeAction eighthNoteAction() {
        return durationActionOf(ElementType.QUAVER);
    }

    static ElementTypeAction quarterNoteAction() {
        return durationActionOf(ElementType.CROTCHET);
    }

    static ElementTypeAction halfNoteAction() {
        return durationActionOf(ElementType.MINIM);
    }

    private static ElementTypeAction durationActionOf(ElementType type) {
        return chosenIn(actions().durationActionGroup.getActions(), EntryChoices.DEFAULT.withType(type));
    }

    static DotAction doubleDotAction() {
        return chosenIn(actions().dotActionGroup.getActions(), EntryChoices.DEFAULT.withDots(Dots.TWO));
    }

    static TempoChangeAction tempoChangeAction() {
        return onlyOfType(actions().staffAnnotationActions, TempoChangeAction.class);
    }

    static BeatChangeAction beatChangeAction() {
        return onlyOfType(actions().staffAnnotationActions, BeatChangeAction.class);
    }

    static AnnotationAction annotationAction() {
        return onlyOfType(actions().staffAnnotationActions, AnnotationAction.class);
    }

    static KeyChangeAction keyChangeAction() {
        return onlyOfType(actions().staffAnnotationActions, KeyChangeAction.class);
    }

    static <A extends UIAction.EntryChooser<?>> A chosenIn(List<A> actions, EntryChoices choices) {
        return actions.stream()
            .filter(action -> action.isChosenIn(choices))
            .findFirst()
            .orElseThrow(() -> new AssertionError("no command of the list is chosen in " + choices));
    }

    private static <A extends UIAction> A onlyOfType(List<? super A> family, Class<A> type) {
        return family.stream()
            .filter(type::isInstance)
            .map(type::cast)
            .findFirst()
            .orElseThrow();
    }

    private static final int DOUBLE_CLICK = 2;

    private static final int TRIPLE_CLICK = 3;

    private static final int BASE_ACTION_DELAY_MS = ResultTracker.DEBUG_MODE ? 250 : 10;

    private static final int SCRIPT_TIMEOUT_SECONDS = 30;

    private static final long MIDI_OPEN_TIMEOUT_SECONDS = 30;

    private static final int APPLICATION_SWITCH_TIMEOUT_MS = 10_000;

    private static final int POPUP_TIMEOUT_MS = 5_000;

    /**
     * A click that comes as soon as the Finder closes its windows brings this application to the
     * front, but does not give it the keyboard focus.
     */
    private static final int FINDER_SETTLE_DELAY_MS = 1_000;

    /**
     * The test JVM is a plain process with no bundle, so a script finds it by this id:
     * {@code tell application} knows only an application that has a bundle.
     */
    private static final String PROCESS_ID = Long.toString(ProcessHandle.current().pid());

    /** The argument is the process id. */
    private static final String BRING_PROCESS_TO_FRONT_SCRIPT = """
        on run argv
            tell application "System Events"
                set frontmost of (first process whose unix id is ((item 1 of argv) as integer)) to true
            end tell
        end run
        """;

    /** The delay gives the application in front the time to lose the focus. */
    private static final String SWITCH_TO_FINDER_STEP = """
        tell application "Finder" to activate
        delay 1
        """;

    private static final String SWITCH_TO_FINDER_AND_BACK_SCRIPT = """
        tell application "System Events"
            set frontPID to unix id of first application process whose frontmost is true
        end tell
        """ + SWITCH_TO_FINDER_STEP + """
        tell application "System Events"
            set frontmost of first application process whose unix id is frontPID to true
        end tell
        """;

    /**
     * The switch brings the Finder's windows in front of this application, where one can cover the
     * point that the test clicks, so the script closes them.
     */
    private static final String SWITCH_TO_FINDER_WITHOUT_WINDOWS_SCRIPT = SWITCH_TO_FINDER_STEP + """
        tell application "Finder" to close every window
        """;

    /**
     * The arguments are the process id and the start of the item's title. The application menu is
     * the second item of the menu bar, after the Apple menu.
     */
    private static final String SELECT_APPLICATION_MENU_ITEM_SCRIPT = """
        on run argv
            tell application "System Events"
                tell (first process whose unix id is ((item 1 of argv) as integer))
                    click (first menu item of menu 1 of menu bar item 2 of menu bar 1 ¬
                        whose name starts with (item 2 of argv))
                end tell
            end tell
        end run
        """;

    /** The arguments are those of {@link #SELECT_APPLICATION_MENU_ITEM_SCRIPT}. */
    private static final String READ_APPLICATION_MENU_ITEM_ENABLED_SCRIPT = """
        on run argv
            tell application "System Events"
                tell (first process whose unix id is ((item 1 of argv) as integer))
                    return enabled of (first menu item of menu 1 of menu bar item 2 of menu bar 1 ¬
                        whose name starts with (item 2 of argv))
                end tell
            end tell
        end run
        """;

    /**
     * The argument is the process id. The panel is the front window, and its name field is in the
     * window or in its split view. The script does not search the whole panel, because a list of
     * the files of a folder takes it longer than {@link #SCRIPT_TIMEOUT_SECONDS}. It closes the
     * panel with Escape (key code 53) also when it finds no name, because an open panel blocks the
     * event thread.
     */
    private static final String CANCEL_SAVE_PANEL_SCRIPT = """
        on run argv
            tell application "System Events"
                set theProcess to first process whose unix id is ((item 1 of argv) as integer)
                set frontmost of theProcess to true
                set lastSeen to "none"
                set deadline to (current date) + 15
                repeat while (current date) < deadline
                    try
                        with timeout of 3 seconds
                            set thePanel to window 1 of theProcess
                            set theFields to text fields of thePanel
                            if theFields is {} then set theFields to text fields of splitter group 1 of thePanel
                            repeat with theField in theFields
                                if value of attribute "AXIdentifier" of theField is "saveAsNameTextField" then
                                    set theName to value of theField
                                    key code 53
                                    return theName
                                end if
                            end repeat
                            set lastSeen to (name of thePanel as text) & ", " & (count of theFields) & " text fields"
                        end timeout
                    on error theMessage
                        set lastSeen to theMessage
                    end try
                    delay 0.5
                end repeat
                key code 53
                error "No save panel with a name field. Last: " & lastSeen
            end tell
        end run
        """;

    /**
     * The argument is the process id. macOS names the open panel by its accessibility identifier.
     * The panel can be listed before it takes keys, so the script sends Escape (key code 53) until
     * the panel is gone. It sends one also when it never finds the panel, because an open panel
     * blocks the event thread.
     */
    private static final String CANCEL_OPEN_PANEL_SCRIPT = """
        on run argv
            tell application "System Events"
                set theProcess to first process whose unix id is ((item 1 of argv) as integer)
                set frontmost of theProcess to true
                set wasSeen to false
                set lastError to "none"
                set deadline to (current date) + 15
                repeat while (current date) < deadline
                    try
                        with timeout of 3 seconds
                            set isOpen to false
                            repeat with theWindow in windows of theProcess
                                try
                                    if value of attribute "AXIdentifier" of theWindow is "open-panel" then set isOpen to true
                                end try
                            end repeat
                            if isOpen then
                                set wasSeen to true
                                key code 53
                            else if wasSeen then
                                return "closed"
                            end if
                        end timeout
                    on error theMessage
                        set lastError to theMessage
                    end try
                    delay 0.5
                end repeat
                key code 53
                error "The open panel did not appear or did not close. Seen: " & wasSeen & ". Last error: " & lastError
            end tell
        end run
        """;

    private static final int WINDOW_RESTORE_TIMEOUT_MS = 5_000;

    /** The result of the one attempt to start the application. */
    private sealed interface StartResult {

        /** The main window is on the screen, and MIDI is open. */
        record Started(MainFrame frame, Rectangle startBounds) implements StartResult {}

        record Failed(Throwable failure) implements StartResult {}
    }

    /** {@code null} means that no driver has been created. */
    private static @Nullable StartResult startResult = null;

    private final Robot robot;
    private final FrameFixture window;

    AppDriver() {
        startOnce();
        var frame = AppDriver.mainFrame();

        robot = BasicRobot.robotWithCurrentAwtHierarchy();
        window = new FrameFixture(robot, frame);
    }

    private static StartResult.Started requireStarted() {
        return switch (startResult) {
            case null -> throw new IllegalStateException("no driver has built the main window");
            case StartResult.Started started -> started;
            case StartResult.Failed(var failure) ->
                throw new IllegalStateException("The application did not start", failure);
        };
    }

    /** The bus of the one application that this process starts. */
    static final MessageCenter MESSAGE_CENTER = new MessageCenter();

    private static synchronized void startOnce() {
        if (startResult != null) {
            return;
        }

        try {
            startResult = start();
        } catch (Throwable failure) {
            startResult = new StartResult.Failed(failure);
        }
    }

    private static StartResult.Started start() {
        OptionDialogs.enableDialogs();
        FailOnThreadViolationRepaintManager.install();
        OpenDialogGuard.install();

        var midiReady = MidiController.openMidiAsync(MESSAGE_CENTER,
            error -> LoggerFactory.getLogger(AppDriver.class).warn("Startup error: {}", error));

        var frame = readOnEventThread(
            () -> MainFrameAccess.buildMainWindow(MESSAGE_CENTER)
        );

        // The log window takes the theme only after the theme starts, and it stays behind the main
        // window only if it shows first.
        ResultTracker.showRunLog();

        requireMidi(midiReady);
        GuiActionRunner.execute(() -> MainFrameAccess.showWindow(frame));

        return new StartResult.Started(frame, readOnEventThread(frame::getBounds));
    }

    private static void requireMidi(CountDownLatch midiReady) {
        try {
            assertThat(midiReady.await(MIDI_OPEN_TIMEOUT_SECONDS, TimeUnit.SECONDS))
                .as("MIDI initialization ends")
                .isTrue();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted while MIDI opens", e);
        }

        assertThat(readOnEventThread(MidiController::isAvailable)).as("the sequencer is open").isTrue();
    }

    /**
     * Returns the main window to the size and the place it had when it was built, out of the window
     * zoom. The window lives for the whole run, so a method that zoomed, moved or resized it leaves
     * that to every later method, and the size of the score's view depends on it.
     */
    void restoreWindow() {
        var started = requireStarted();
        var frame = started.frame();
        var startBounds = started.startBounds();

        GuiActionRunner.execute(() -> {
            if (frame.getExtendedState() != Frame.NORMAL) {
                frame.setExtendedState(Frame.NORMAL);
            }
        });
        robot.waitForIdle();
        GuiActionRunner.execute(() -> frame.setBounds(startBounds));

        // macOS ends the window zoom after setExtendedState returns, and can then move the window
        // to the bounds it had before the zoom.
        Pause.pause(new Condition("the main window returns to its start bounds " + startBounds) {
            @Override
            public boolean test() {
                return readOnEventThread(() -> {
                    if (frame.getBounds().equals(startBounds)) {
                        return true;
                    }

                    frame.setBounds(startBounds);
                    return false;
                });
            }
        }, Timeout.timeout(WINDOW_RESTORE_TIMEOUT_MS));
        pause();
    }

    void lowerWindowToItsMinimumHeight() {
        var frame = requireStarted().frame();
        GuiActionRunner.execute(() -> {
            frame.setSize(frame.getWidth(), frame.getMinimumSize().height);
            frame.validate();
        });
        robot.waitForIdle();
        pause();
    }

    /** The driver cannot be used afterwards. */
    void cleanUp() {
        // The main window lives for the whole run. FrameFixture.cleanUp disposes every window the
        // robot sees (AssertJ Swing BasicRobot.cleanUp), and nothing shows the main window again.
        robot.cleanUpWithoutDisposingWindows();
    }

    Robot robot() {
        return robot;
    }

    FrameFixture window() {
        return window;
    }

    /**
     * The delay is longer in slow mode, which can change between two tests.
     */
    void pause() {
        var delayMs = ResultTracker.isSlowMode() ? ResultTracker.SLOW_DELAY_MS : BASE_ACTION_DELAY_MS;

        if (delayMs > 0) {
            robot.waitForIdle();

            try {
                Thread.sleep(delayMs);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }

    void clickAt(Point screenPoint) {
        ensureInFront();
        pressAndRelease(screenPoint);
    }

    /**
     * A click while the About window shows, with this application in front. {@link #clickAt} would
     * wait for the glass pane to go down, and the About window holds it up until this click.
     */
    void clickOutsideAboutAt(Point screenPoint) {
        pressAndRelease(screenPoint);
    }

    /**
     * A double-click whose first click closes a dialog, an alert or the About window.
     * {@link #doubleClickAt} would first wait for the main window to be active and to take clicks,
     * and the open window prevents that until this click.
     */
    void doubleClickInPresentStateAt(Point screenPoint) {
        clickRepeatedlyInPresentStateAt(screenPoint, DOUBLE_CLICK);
    }

    /** A click in the state that the application is in, which a switch to another application needs. */
    private void pressAndRelease(Point screenPoint) {
        robot.pressMouse(screenPoint, LEFT_BUTTON);
        pause();
        robot.releaseMouseButtons();
        pause();
    }

    void drag(Point from, Point to) {
        ensureInFront();
        robot.pressMouse(from, LEFT_BUTTON);
        pause();
        robot.moveMouse(to);
        pause();
        robot.releaseMouseButtons();
        pause();
    }

    void doubleClickAt(Point screenPoint) {
        clickRepeatedlyAt(screenPoint, DOUBLE_CLICK);
    }

    void tripleClickAt(Point screenPoint) {
        clickRepeatedlyAt(screenPoint, TRIPLE_CLICK);
    }

    private void clickRepeatedlyAt(Point screenPoint, int clickCount) {
        ensureInFront();
        clickRepeatedlyInPresentStateAt(screenPoint, clickCount);
    }

    private void clickRepeatedlyInPresentStateAt(Point screenPoint, int clickCount) {
        robot.click(screenPoint, LEFT_BUTTON, clickCount);
        pause();
    }

    /**
     * The click is synthetic, because the robot does not reliably carry keyboard modifiers.
     */
    void shiftClickAt(Point screenPoint) {
        dispatchSyntheticClick(screenPoint, ClickModifiers.heldThroughout(InputEvent.SHIFT_DOWN_MASK));
    }

    /**
     * A click with no Shift at the press and Shift at the release. It is synthetic, as in
     * {@link #shiftClickAt}.
     */
    void clickWithShiftAfterPressAt(Point screenPoint) {
        dispatchSyntheticClick(screenPoint, new ClickModifiers(0, InputEvent.SHIFT_DOWN_MASK));
    }

    /**
     * Holds the menu shortcut key (Command on macOS). The click is synthetic, as in
     * {@link #shiftClickAt}.
     */
    void menuShortcutClickAt(Point screenPoint) {
        dispatchSyntheticClick(screenPoint, ClickModifiers.heldThroughout(UIUtils.MENU_SHORTCUT_MASK));
    }

    /** The masks of the keys that are down at the press of a click, and at its release. */
    private record ClickModifiers(int atPress, int atRelease) {

        static ClickModifiers heldThroughout(int mask) {
            return new ClickModifiers(mask, mask);
        }
    }

    private void dispatchSyntheticClick(Point screenPoint, ClickModifiers clickModifiers) {
        GuiActionRunner.execute(() -> {
            var component = UIUtils.deepestComponentAtScreenPoint(AppDriver.mainFrame().getRootPane(), screenPoint);

            if (component == null) {
                throw new IllegalStateException(
                    "No component under the synthetic click at " + screenPoint);
            }

            var local = new Point(screenPoint);
            SwingUtilities.convertPointFromScreen(local, component);
            dispatchSyntheticClickOn(component, local, clickModifiers);
        });

        pause();
    }

    private static void dispatchSyntheticClickOn(Component component, Point point, ClickModifiers clickModifiers) {
        var now = System.currentTimeMillis();

        for (var id : new int[]{
            MouseEvent.MOUSE_PRESSED,
            MouseEvent.MOUSE_RELEASED,
            MouseEvent.MOUSE_CLICKED}) {
            // AWT reports the button as down in the press only, and an open dialog postpones every change of its
            // size while an event says that a button is down.
            var modifiers = id == MouseEvent.MOUSE_PRESSED
                ? clickModifiers.atPress() | InputEvent.BUTTON1_DOWN_MASK
                : clickModifiers.atRelease();
            component.dispatchEvent(new MouseEvent(
                component, id, now, modifiers,
                point.x, point.y, 1, false,
                MouseEvent.BUTTON1));
        }
    }

    /**
     * Runs on the calling thread, which must be the event thread. When the key opens an alert, the alert holds the
     * thread until it closes, so queue the call, as {@link DialogDriver#awaitAlert(Runnable)} does.
     */
    void sendKey(Component target, KeyStroke keyStroke) {
        // The shortcut of an action can be a character, which has no key code.
        if (keyStroke.getKeyEventType() == KeyEvent.KEY_TYPED) {
            sendCharacter(target, keyStroke.getKeyChar());
            return;
        }

        var now = System.currentTimeMillis();

        for (var id : new int[]{KeyEvent.KEY_PRESSED, KeyEvent.KEY_RELEASED}) {
            target.dispatchEvent(new KeyEvent(
                target, id, now, keyStroke.getModifiers(), keyStroke.getKeyCode(), KeyEvent.CHAR_UNDEFINED));
        }
    }

    /**
     * Runs on the calling thread, which must be the event thread. When the character opens an alert, the alert holds
     * the thread until it closes, so queue the call, as {@link DialogDriver#awaitAlert(Runnable)}
     * does.
     */
    void sendCharacter(Component target, char character) {
        target.dispatchEvent(new KeyEvent(
            target, KeyEvent.KEY_TYPED, System.currentTimeMillis(), 0, KeyEvent.VK_UNDEFINED, character));
    }

    /**
     * Sends the logical key code, because the robot's {@code pressAndReleaseKey} maps key codes to physical keys, which
     * produces the wrong characters on a non-QWERTY keyboard layout.
     */
    void pressKey(KeyStroke keyStroke) {
        GuiActionRunner.execute(() -> {
            var target = ScoreDriver.scoreView();
            target.requestFocusInWindow();
            sendKey(target, keyStroke);
        });
        pause();
    }

    void pressShortcut(UIAction action) {
        pressKey(requireShortcutOf(action));
    }

    KeyStroke requireShortcutOf(UIAction action) {
        var keyStroke = (KeyStroke) action.getValue(Action.ACCELERATOR_KEY);
        assertThat(keyStroke).as(action.getValue(Action.NAME) + " has a keyboard shortcut").isNotNull();

        return keyStroke;
    }

    /** The component name of a toolbar button is its action command. */
    private AbstractButton findButtonByName(String name) {
        return robot.finder().find(new GenericTypeMatcher<>(AbstractButton.class) {
            @Override
            protected boolean isMatching(AbstractButton button) {
                return name.equals(button.getName());
            }
        });
    }

    /**
     * @param action has a button of its own in a toolbar. Run an action that has none, such as
     *     Key Change, with {@link #clickMenuItem(UIAction)}, and a barline with
     *     {@link #clickBarlineButton}.
     */
    void clickToolbarButton(UIAction action) {
        click(requireButtonOf(action));
    }

    void click(Component component) {
        ensureInFront();
        robot.click(component);
        pause();
    }

    /**
     * @param action one of {@link Actions#barlineActions}
     */
    void clickBarlineButton(UIAction action) {
        var name = commandOf(action);
        openPopup(
            robot.finder().findByType(BarlinePopupButton.class),
            descriptionOf(action),
            button -> name.equals(button.getName()));
        robot.click(requireButtonOf(action));
        pause();
    }

    /**
     * @param description names the expected item in the failure when the popup does not show it
     */
    void openPopup(AbstractButton opener, String description, Predicate<AbstractButton> isExpectedItem) {
        // A popup that opens while another application is in front closes when the active window
        // changes.
        ensureInFront();
        robot.click(opener);
        awaitItemInPopup(description, isExpectedItem);
    }

    /**
     * Another application can take the front at any time, with an alert of its own for example.
     * The glass pane then takes the next click, and nothing reports it.
     */
    private void ensureInFront() {
        if (!isInFront()) {
            bringToFront();
            awaitReturn();
        }
    }

    private static boolean isInFront() {
        return readOnEventThread(() -> AppDriver.mainFrame().isActive()) && !isActivationClickSuppressed();
    }

    /** The robot can return from a click before the popup that the click opens is on the screen. */
    private void awaitItemInPopup(String description, Predicate<AbstractButton> isExpectedItem) {
        Pause.pause(new Condition("the popup shows the item of " + description) {
            @Override
            public boolean test() {
                return showingComponentsOf(AbstractButton.class).stream().anyMatch(isExpectedItem);
            }

            @Override
            protected String descriptionAddendum() {
                return isInFront()
                    ? " (the main window is in front and takes clicks)"
                    : " (the main window is not in front, or its glass pane takes the clicks)";
            }
        }, Timeout.timeout(POPUP_TIMEOUT_MS));
        pause();
    }

    AbstractButton requireButtonOf(UIAction action) {
        try {
            return findButtonByName(commandOf(action));
        } catch (ComponentLookupException e) {
            throw new IllegalArgumentException("No toolbar button found for " + descriptionOf(action), e);
        }
    }

    boolean isButtonSelected(UIAction action) {
        var button = requireButtonOf(action);

        return readOnEventThread(button::isSelected);
    }

    static String commandOf(UIAction action) {
        var command = action.getActionCommand();
        assertThat(command).as("the command of " + descriptionOf(action)).isNotNull();

        return command;
    }

    /**
     * No parent menu opens, so a menu that fills itself when it opens is not filled. Call
     * {@link #fillMenu} for that one first.
     * <p>
     * A command that opens a modal dialog returns only when the dialog closes, so run that one
     * through {@link DialogDriver}.
     */
    void clickMenuItem(UIAction action) {
        clickMenuItem(descriptionOf(action), isItemOf(action));
    }

    /**
     * @param description names the item in the failure when no item matches
     */
    void clickMenuItem(String description, Predicate<JMenuItem> matches) {
        GuiActionRunner.execute(menuItemClick(description, matches)::run);
        pause();
    }

    /**
     * Fails at once when the menu bar has no item for {@code action}. Do not call it on the event
     * thread.
     *
     * @return the click, to run on the event thread
     */
    Runnable menuItemClick(UIAction action) {
        return menuItemClick(descriptionOf(action), isItemOf(action));
    }

    /**
     * @param description names the item in the failure when no item matches
     */
    Runnable menuItemClick(String description, Predicate<JMenuItem> matches) {
        // AssertJ Swing's menu traversal waits up to 10 s for the event queue to idle after each menu level.
        return requireMenuItem(description, matches)::doClick;
    }

    boolean isMenuItemChecked(UIAction action) {
        var item = requireMenuItem(descriptionOf(action), isItemOf(action));

        return AppDriver.readOnEventThread(item::isSelected);
    }

    /**
     * A menu that builds its items when it opens has none of them before this, so the other menu
     * methods fail to find them. No popup shows, and the items stay until the menu next opens.
     */
    void fillMenu(String title) {
        var menu = requireMenuItem("menu " + title, item -> item instanceof JMenu && title.equals(item.getText()));

        // The listeners of a JMenu run when its selected state changes, as when the user opens it.
        GuiActionRunner.execute(() -> {
            menu.setSelected(true);
            menu.setSelected(false);
        });
    }

    /** @param description names the item in the failure when no item matches */
    boolean isMenuItemEnabled(String description, Predicate<JMenuItem> matches) {
        var item = requireMenuItem(description, matches);

        return AppDriver.readOnEventThread(item::isEnabled);
    }

    /**
     * The part of the configuration's screen that the menu bar and the Dock leave free. Call it on
     * the event thread.
     */
    static Rectangle usableScreenBounds(GraphicsConfiguration configuration) {
        var bounds = configuration.getBounds();
        var insets = Toolkit.getDefaultToolkit().getScreenInsets(configuration);

        return new Rectangle(bounds.x + insets.left, bounds.y + insets.top,
            bounds.width - insets.left - insets.right, bounds.height - insets.top - insets.bottom);
    }

    /**
     * A read for which null is a real answer uses
     * {@link GuiActionRunner#execute(Callable)} instead.
     */
    static <T> T readOnEventThread(Callable<T> read) {
        var result = GuiActionRunner.execute(read);

        if (result == null) {
            throw new AssertionError("a read on the event thread answered null");
        }

        return result;
    }

    <T extends Component> Collection<T> showingComponentsOf(Class<T> type) {
        return robot().finder().findAll(new GenericTypeMatcher<>(type, true) {
            @Override
            protected boolean isMatching(T candidate) {
                return true;
            }
        });
    }

    private static String descriptionOf(UIAction action) {
        return "action " + action.getValue(Action.NAME);
    }

    private static Predicate<JMenuItem> isItemOf(UIAction action) {
        return item -> item.getAction() == action;
    }

    private static JMenuItem requireMenuItem(String description, Predicate<JMenuItem> matches) {
        var item = GuiActionRunner.execute(() -> findMenuItem(AppDriver.mainFrame().getJMenuBar(), matches));

        if (item == null) {
            throw new IllegalArgumentException("No JMenuItem found for " + description);
        }

        return item;
    }

    /**
     * It reads a live menu, so call it on the event thread.
     *
     * @return the first item below {@code parent}, depth first, that {@code matches} accepts, or
     *     {@code null} when none does
     */
    private static @Nullable JMenuItem findMenuItem(MenuElement parent, Predicate<JMenuItem> matches) {
        for (var element : parent.getSubElements()) {
            if (element instanceof JMenuItem item && matches.test(item)) {
                return item;
            }

            var found = findMenuItem(element, matches);

            if (found != null) {
                return found;
            }
        }

        return null;
    }

    /**
     * Selects an item of the application menu in the native menu bar. Do not call it on the event
     * thread, which the selection needs. The selection can still be on its way to the event thread
     * when this returns.
     *
     * @param titlePrefix the start of the item's title; macOS ends the title of some items with
     *     the name of the process
     */
    void selectApplicationMenuItem(String titlePrefix) {
        bringToFront();
        runOsascript(SELECT_APPLICATION_MENU_ITEM_SCRIPT, PROCESS_ID, titlePrefix);
        pause();
    }

    /**
     * Do not call it on the event thread, which the read needs.
     *
     * @param titlePrefix the start of the item's title, as in {@link #selectApplicationMenuItem}
     */
    boolean isApplicationMenuItemEnabled(String titlePrefix) {
        return Boolean.parseBoolean(runOsascript(READ_APPLICATION_MENU_ITEM_ENABLED_SCRIPT, PROCESS_ID, titlePrefix));
    }

    /**
     * The open panel need not be open yet. Do not call it on the event thread, which the panel
     * holds.
     */
    void cancelOpenPanel() {
        runOsascript(CANCEL_OPEN_PANEL_SCRIPT, PROCESS_ID);
        robot.waitForIdle();
        pause();
    }

    /**
     * The save panel need not be open yet. Do not call it on the event thread, which
     * the panel holds.
     *
     * @return the file name that the panel showed
     */
    String cancelSavePanel() {
        var name = runOsascript(CANCEL_SAVE_PANEL_SCRIPT, PROCESS_ID);
        robot.waitForIdle();
        pause();

        return name;
    }

    /**
     * Takes the focus from this application for about one second. This application must be in front.
     * When this returns, it is in front again, the next click acts on what it hits, and one of its
     * components has the focus, which can be a component of an alert that the loss of the focus
     * opened.
     * <p>
     * Do not call this on the event thread. The app that started the Gradle daemon needs
     * Accessibility access.
     */
    void switchToOtherApplicationAndBack() {
        runOsascript(SWITCH_TO_FINDER_AND_BACK_SCRIPT);
        awaitReturn();
    }

    /**
     * This application must be in front. When this returns, also when the step fails, it is in front
     * again and the next click acts on what it hits.
     * <p>
     * It needs the thread and the access that {@link #switchToOtherApplicationAndBack} needs.
     */
    void whileOtherApplicationIsInFront(Runnable step) {
        returnToFrontAfter(() -> {
            runOsascript(SWITCH_TO_FINDER_STEP);
            step.run();
        });
    }

    /**
     * Whether the glass pane, which takes every mouse press, was up.
     *
     * @param atReturn read when the application has handled its return to the front
     */
    record GlassPaneUp(boolean inBackground, boolean atReturn) {}

    /**
     * Brings another application to the front, then brings this one back with no mouse press. This
     * application must be in front. When this returns, also when a step fails, it is in front again
     * and the next click acts on what it hits. It closes every Finder window.
     * <p>
     * It needs the thread and the access that {@link #switchToOtherApplicationAndBack} needs.
     */
    GlassPaneUp returnFromOtherApplicationWithoutClick() {
        var upInBackground = new AtomicBoolean();
        var upAtReturn = new CompletableFuture<Boolean>();
        var listener = new AppForegroundListener() {
            @Override
            public void appRaisedToForeground(AppForegroundEvent e) {
                // The application's own listener can run after this one in the same event.
                SwingUtilities.invokeLater(() -> upAtReturn.complete(isActivationClickSuppressed()));
            }

            @Override
            public void appMovedToBackground(AppForegroundEvent e) {}
        };

        GuiActionRunner.execute(() -> Desktop.getDesktop().addAppEventListener(listener));

        try {
            returnToFrontAfter(() -> {
                switchToFinderWithoutWindows();
                upInBackground.set(isActivationClickSuppressed());
            });

            Pause.pause(new Condition("the system reports the return of this application") {
                @Override
                public boolean test() {
                    return upAtReturn.isDone();
                }
            }, Timeout.timeout(APPLICATION_SWITCH_TIMEOUT_MS));
        } finally {
            GuiActionRunner.execute(() -> Desktop.getDesktop().removeAppEventListener(listener));
        }

        return new GlassPaneUp(upInBackground.get(), upAtReturn.join());
    }

    private void returnToFrontAfter(Runnable step) {
        try {
            step.run();
        } catch (Throwable e) {
            try {
                returnToFront();
            } catch (Throwable returnFailure) {
                e.addSuppressed(returnFailure);
            }

            throw e;
        }

        returnToFront();
    }

    private void returnToFront() {
        bringToFront();
        awaitReturn();
    }

    /**
     * Brings another application to the front, then clicks this one, which brings it back. When
     * this returns, the next click acts on what it hits. This application must be in front, and the
     * point must be in one of its windows. It closes every Finder window.
     * <p>
     * It needs the thread and the access that {@link #switchToOtherApplicationAndBack} needs.
     */
    void returnFromOtherApplicationWithClickAt(Point screenPoint) {
        switchToFinderWithoutWindows();

        try {
            pressAndRelease(screenPoint);
            awaitReturn();
        } catch (Throwable e) {
            bringToFront();
            throw e;
        }
    }

    private void switchToFinderWithoutWindows() {
        runOsascript(SWITCH_TO_FINDER_WITHOUT_WINDOWS_SCRIPT);
        Pause.pause(FINDER_SETTLE_DELAY_MS);
    }

    private void awaitReturn() {
        Pause.pause(new Condition("this application has the focus again and takes clicks") {
            @Override
            public boolean test() {
                return focusOwner() != null && !isActivationClickSuppressed();
            }

            @Override
            protected String descriptionAddendum() {
                return " (" + describeFocus() + ")";
            }
        }, Timeout.timeout(APPLICATION_SWITCH_TIMEOUT_MS));
        pause();
    }

    private static String describeFocus() {
        return readOnEventThread(() -> {
            var focusManager = KeyboardFocusManager.getCurrentKeyboardFocusManager();

            return "focus owner: %s, focused window: %s, active window: %s, glass pane up: %s".formatted(
                focusManager.getFocusOwner(),
                focusManager.getFocusedWindow(),
                focusManager.getActiveWindow(),
                isActivationClickSuppressed());
        });
    }

    /**
     * The application raises the glass pane when it goes to the background, and lowers it some time
     * after the return. Until then the pane takes the first click.
     */
    private static boolean isActivationClickSuppressed() {
        return readOnEventThread(() -> AppDriver.mainFrame().getGlassPane().isVisible());
    }

    private void bringToFront() {
        runOsascript(BRING_PROCESS_TO_FRONT_SCRIPT, PROCESS_ID);
    }

    /** The component that has the keyboard focus, or {@code null} when none has. */
    @Nullable Component focusOwner() {
        return GuiActionRunner.execute(() -> KeyboardFocusManager.getCurrentKeyboardFocusManager().getFocusOwner());
    }

    /**
     * Runs an AppleScript and requires that it succeeds. Do not call it on the event thread when
     * the script needs that thread.
     *
     * @param script    the script source
     * @param arguments the script's {@code argv}
     * @return what the script prints, without surrounding whitespace
     */
    String runOsascript(String script, String... arguments) {
        var command = new ArrayList<>(List.of("osascript", "-e", script));
        command.addAll(List.of(arguments));

        try {
            var process = new ProcessBuilder(command).redirectErrorStream(true).start();
            var finished = process.waitFor(SCRIPT_TIMEOUT_SECONDS, TimeUnit.SECONDS);

            if (!finished) {
                process.destroyForcibly();
            }

            assertThat(finished).as("osascript finishes in %d s", SCRIPT_TIMEOUT_SECONDS).isTrue();

            var output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);
            assertThat(process.exitValue()).as("osascript exit code: %s", output).isZero();

            return output.strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted during an osascript run", e);
        }
    }

    boolean isEnabled(UIAction action) {
        return AppDriver.readOnEventThread(action::isEnabled);
    }

    void openFile(File file) {
        GuiActionRunner.execute(() -> AppDriver.mainFrame().openFile(file));
        pause();
    }

    /** The file that the open document saves to, or {@code null} when it has none. */
    @Nullable File currentFile() {
        return GuiActionRunner.execute(() -> ScoreDriver.scoreView().getDocument().getFile());
    }

    /**
     * Does nothing when the document has no file. Otherwise it shows a new document, so that no
     * later test starts on this one.
     */
    void forgetCurrentFile() {
        GuiActionRunner.execute(() -> {
            var scoreView = ScoreDriver.scoreView();
            var file = scoreView.getDocument().getFile();

            if (file != null) {
                RecentDocumentsManager.remove(file.toPath());
                scoreView.setDocument(SongDocument.blank(MESSAGE_CENTER));
            }
        });
    }
}
