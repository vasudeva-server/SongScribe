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

import com.formdev.flatlaf.FlatLaf;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.Appearance;

/**
 * Drives the application's appearance, and the operating system's dark mode that the System
 * appearance follows. A test that changes either restores what it found, because every later test
 * paints in the same application.
 */
final class AppearanceDriver {

    /** The new appearance fades in, and pixels read before it ends are a mix of the two. */
    private static final int TRANSITION_MS = 3_000;

    /** The application polls the operating system's dark mode, so a change reaches it late. */
    private static final int SYSTEM_CHANGE_TIMEOUT_MS = 15_000;

    private static final String READ_SYSTEM_DARK_MODE_SCRIPT =
        "tell app \"System Events\" to tell appearance preferences to get dark mode";

    private static final String TOGGLE_SYSTEM_DARK_MODE_SCRIPT =
        "tell app \"System Events\" to tell appearance preferences to set dark mode to not dark mode";

    private static final String SET_SYSTEM_DARK_MODE_SCRIPT_PREFIX =
        "tell app \"System Events\" to tell appearance preferences to set dark mode to ";

    private final AppDriver app;

    AppearanceDriver(AppDriver app) {
        this.app = app;
    }

    static Appearance current() {
        return AppDriver.readOnEventThread(() -> Prefs.getChoice(PrefsKey.APPEARANCE, Appearance.class));
    }

    static boolean isThemeDark() {
        return AppDriver.readOnEventThread(FlatLaf::isLafDark);
    }

    void switchTo(Appearance appearance) {
        GuiActionRunner.execute(
            () -> Prefs.choiceProperty(PrefsKey.APPEARANCE, Appearance.class).set(appearance)
        );
        awaitTransition();
    }

    /** Runs {@code body}, then switches back to the appearance that was current before it. */
    void restoringAppearance(Runnable body) {
        var original = current();

        try {
            body.run();
        } finally {
            switchTo(original);
        }
    }

    void awaitTransition() {
        Pause.pause(TRANSITION_MS);
        app.robot().waitForIdle();
    }

    boolean systemDarkMode() {
        return Boolean.parseBoolean(app.runOsascript(READ_SYSTEM_DARK_MODE_SCRIPT));
    }

    void toggleSystemDarkMode() {
        app.runOsascript(TOGGLE_SYSTEM_DARK_MODE_SCRIPT);
    }

    void setSystemDarkMode(boolean dark) {
        app.runOsascript(SET_SYSTEM_DARK_MODE_SCRIPT_PREFIX + dark);
    }

    void awaitTheme(boolean dark) {
        Pause.pause(new Condition(dark ? "the theme turns dark" : "the theme turns light") {
            @Override
            public boolean test() {
                return isThemeDark() == dark;
            }
        }, Timeout.timeout(SYSTEM_CHANGE_TIMEOUT_MS));
        awaitTransition();
    }
}
