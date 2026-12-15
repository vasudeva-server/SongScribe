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

import java.awt.Point;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.File;
import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.TimeUnit;
import java.util.function.Predicate;
import javax.swing.AbstractButton;
import javax.swing.Action;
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
import org.jspecify.annotations.Nullable;

import songscribe.SongScribe;
import songscribe.prefs.RecentDocumentsManager;
import songscribe.ui.OptionDialogs;
import songscribe.ui.action.UIAction;
import songscribe.ui.component.BasePopupButton;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.SongDocument;
import songscribe.util.UIUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.swing.core.MouseButton.LEFT_BUTTON;

/**
 * Drives the application as a whole: its main window, the mouse and the keyboard, and its toolbar
 * and menu commands.
 * <p>
 * The main window is built once for the process. Each driver holds the robot's screen lock until
 * {@link #cleanUp}, and the next driver cannot be created before then.
 */
final class AppDriver {

    /** The click count of a double-click. */
    static final int DOUBLE_CLICK = 2;

    private static final int BASE_ACTION_DELAY_MS = ResultTracker.DEBUG_MODE ? 250 : 10;

    private static final int SCRIPT_TIMEOUT_SECONDS = 30;

    /**
     * The arguments are the process id and the start of the item's title. The application menu is
     * the second item of the menu bar, after the Apple menu.
     */
    private static final String SELECT_APPLICATION_MENU_ITEM_SCRIPT = """
        on run argv
            tell application "System Events"
                tell (first process whose unix id is ((item 1 of argv) as integer))
                    set frontmost to true
                    click (first menu item of menu 1 of menu bar item 2 of menu bar 1 ¬
                        whose name starts with (item 2 of argv))
                end tell
            end tell
        end run
        """;

    private static boolean frameInitialized = false;

    private final Robot robot;
    private final FrameFixture window;

    AppDriver() {
        initMainFrame();

        robot = BasicRobot.robotWithCurrentAwtHierarchy();
        window = new FrameFixture(robot, MainFrame.getInstance());
        window.show();
    }

    private static synchronized void initMainFrame() {
        if (frameInitialized) {
            return;
        }

        OptionDialogs.setSuppressDialogs(false);
        FailOnThreadViolationRepaintManager.install();
        SongScribe.logBanner("SongScribe (E2E Tests)");

        GuiActionRunner.execute(() -> {
            UIUtils.initMinimalTheme();
            return SongScribe.buildMainWindow();
        });

        frameInitialized = true;
    }

    /** The driver cannot be used afterwards. */
    void cleanUp() {
        window.cleanUp();
    }

    Robot robot() {
        return robot;
    }

    FrameFixture window() {
        return window;
    }

    /**
     * Waits for the event queue to idle, then sleeps so that a person can watch the test. The delay
     * is longer in slow mode, which can change between two tests.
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

    /** Presses and releases the left mouse button at an absolute screen position. */
    void clickAt(Point screenPoint) {
        robot.pressMouse(screenPoint, LEFT_BUTTON);
        pause();
        robot.releaseMouseButtons();
        pause();
    }

    /**
     * Shift-clicks at an absolute screen position, with synthetic events because the robot does not
     * reliably carry keyboard modifiers.
     */
    void shiftClickAt(Point screenPoint) {
        dispatchSyntheticClick(screenPoint, InputEvent.SHIFT_DOWN_MASK);
    }

    /**
     * Clicks at an absolute screen position with the menu shortcut key (Command on macOS) held,
     * with synthetic events because the robot does not reliably carry keyboard modifiers.
     */
    void menuShortcutClickAt(Point screenPoint) {
        dispatchSyntheticClick(screenPoint, UIUtils.MENU_SHORTCUT_MASK);
    }

    private void dispatchSyntheticClick(Point screenPoint, int modifierMask) {
        GuiActionRunner.execute(() -> {
            var component = UIUtils.getDeepestComponentAt(MainFrame.getInstance(), screenPoint);

            if (component != null) {
                var local = new Point(screenPoint);
                SwingUtilities.convertPointFromScreen(local, component);
                var modifiers = modifierMask | InputEvent.BUTTON1_DOWN_MASK;
                var now = System.currentTimeMillis();

                for (var id : new int[]{
                    MouseEvent.MOUSE_PRESSED,
                    MouseEvent.MOUSE_RELEASED,
                    MouseEvent.MOUSE_CLICKED}) {
                    component.dispatchEvent(new MouseEvent(
                        component, id, now, modifiers,
                        local.x, local.y, 1, false,
                        MouseEvent.BUTTON1));
                }
            }
        });

        pause();
    }

    /**
     * Dispatches a key press and release to the score view on the event thread, with the logical
     * key code. The robot's {@code pressAndReleaseKey} maps key codes to physical keys, which
     * produces the wrong characters on a non-QWERTY keyboard layout.
     */
    void pressKey(int keyCode, int modifiers) {
        GuiActionRunner.execute(() -> {
            var target = MainFrame.getInstance().getScoreView();
            target.requestFocusInWindow();
            var now = System.currentTimeMillis();

            target.dispatchEvent(new KeyEvent(
                target, KeyEvent.KEY_PRESSED, now, modifiers,
                keyCode, KeyEvent.CHAR_UNDEFINED));
            target.dispatchEvent(new KeyEvent(
                target, KeyEvent.KEY_RELEASED, now, modifiers,
                keyCode, KeyEvent.CHAR_UNDEFINED));
        });
        pause();
    }

    /** Presses the keyboard shortcut of {@code action}, as {@link #pressKey} presses a key. */
    void pressShortcut(UIAction action) {
        var keyStroke = (KeyStroke) action.getValue(Action.ACCELERATOR_KEY);
        assertThat(keyStroke).as(action.getName() + " has a keyboard shortcut").isNotNull();

        pressKey(keyStroke.getKeyCode(), keyStroke.getModifiers());
    }

    /** Finds a toolbar button by its component name, which is its action command. */
    AbstractButton findButtonByName(String name) {
        return robot.finder().find(new GenericTypeMatcher<>(AbstractButton.class) {
            @Override
            protected boolean isMatching(AbstractButton button) {
                return name.equals(button.getName());
            }
        });
    }

    /**
     * Clicks the toolbar button of {@code action}, opening the popup that hosts it first when it
     * lives in one.
     */
    void clickToolbarButton(UIAction action) {
        AbstractButton button;

        try {
            button = findButtonByName(action.getActionCommand());
        } catch (ComponentLookupException e) {
            openPopupHostingAction(action, e);
            button = findButtonByName(action.getActionCommand());
        }

        robot.click(button);
        pause();
    }

    /**
     * Opens the popup of the {@link BasePopupButton} that hosts {@code action}, so that the
     * action's own button joins the showing component tree and becomes findable.
     *
     * @param lookupFailure the failure that prompted this search. It is rethrown when no popup
     *     hosts the action, so a button that is genuinely absent reports its own absence instead
     *     of being masked by a confusing secondary failure about a missing popup.
     */
    private void openPopupHostingAction(UIAction action, ComponentLookupException lookupFailure) {
        BasePopupButton popupButton;

        try {
            popupButton = robot.finder().find(new GenericTypeMatcher<>(BasePopupButton.class) {
                @Override
                protected boolean isMatching(BasePopupButton candidate) {
                    return candidate.hostsAction(action);
                }
            });
        } catch (ComponentLookupException noPopupHostsAction) {
            throw lookupFailure;
        }

        robot.click(popupButton);
        pause();
    }

    /** Clicks the toolbar button of {@code action}, or its menu item when it has no button. */
    void clickAction(UIAction action) {
        try {
            clickToolbarButton(action);
        } catch (ComponentLookupException e) {
            clickMenuItem(action);
        }
    }

    /**
     * Triggers a menu-only action by calling {@link JMenuItem#doClick()} on its item, which fires
     * the button-model state change of a real click without opening any parent menu. AssertJ
     * Swing's menu traversal waits up to 10 s for the event queue to idle after each menu level.
     */
    void clickMenuItem(UIAction action) {
        clickMenuItem("action " + action.getName(), item -> item.getAction() == action);
    }

    /**
     * Triggers the first menu item {@code matches} accepts, as {@link #clickMenuItem(UIAction)}
     * does, for an item whose action has no field in {@link songscribe.ui.action.Actions}.
     *
     * @param description names the item in the failure when no item matches
     */
    void clickMenuItem(String description, Predicate<JMenuItem> matches) {
        GuiActionRunner.execute(() -> {
            var item = findMenuItem(null, matches);

            if (item == null) {
                throw new IllegalArgumentException("No JMenuItem found for " + description);
            }

            item.doClick();
        });
        pause();
    }

    /** Call it on the event thread. */
    @Nullable
    JMenuItem findMenuItemForAction(@Nullable MenuElement parent, UIAction action) {
        return findMenuItem(parent, item -> item.getAction() == action);
    }

    /**
     * Call it on the event thread.
     *
     * @param parent the menu element to search below; {@code null} searches the whole menu bar
     * @return the first item below {@code parent}, depth first, that {@code matches} accepts, or
     *     {@code null} when none does
     */
    @Nullable
    static JMenuItem findMenuItem(@Nullable MenuElement parent, Predicate<JMenuItem> matches) {
        var searched = parent == null ? MainFrame.getInstance().getJMenuBar() : parent;

        for (var element : searched.getSubElements()) {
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
        runOsascript(SELECT_APPLICATION_MENU_ITEM_SCRIPT, Long.toString(ProcessHandle.current().pid()), titlePrefix);
        pause();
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

            var output = new String(process.getInputStream().readAllBytes(), StandardCharsets.UTF_8);

            assertThat(finished).as("osascript finishes: %s", output).isTrue();
            assertThat(process.exitValue()).as("osascript exit code: %s", output).isZero();

            return output.strip();
        } catch (IOException e) {
            throw new UncheckedIOException(e);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
            throw new IllegalStateException("Interrupted during an osascript run", e);
        }
    }

    static boolean isEnabled(UIAction action) {
        return Boolean.TRUE.equals(GuiActionRunner.execute(action::isEnabled));
    }

    /** Opens {@code file} as File &gt; Open does. */
    void openFile(File file) {
        GuiActionRunner.execute(() -> MainFrame.getInstance().handleOpenFile(file));
        pause();
    }

    /**
     * Takes the file of the document out of the recent documents and shows a new document with no
     * file, so that no later test starts on it. Does nothing when the document has no file.
     */
    void forgetCurrentFile() {
        GuiActionRunner.execute(() -> {
            var scoreView = MainFrame.getInstance().getScoreView();
            var file = scoreView.getDocument().getFile();

            if (file != null) {
                RecentDocumentsManager.remove(file.toPath().toAbsolutePath());
                scoreView.setDocument(SongDocument.blank());
            }
        });
    }
}
