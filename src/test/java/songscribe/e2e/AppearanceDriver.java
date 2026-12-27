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

import java.util.Arrays;

import com.formdev.flatlaf.extras.FlatAnimatedLafChange;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;

import songscribe.lookandfeel.AppLookAndFeel;
import songscribe.lookandfeel.Shade;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.Appearance;

/**
 * Drives the application's appearance, and the operating system's dark mode that the System
 * appearance follows. A test that changes either restores what it found, because every later test
 * paints in the same application.
 */
final class AppearanceDriver {

    /** The application polls the operating system's dark mode, so a change reaches it late. */
    private static final int SYSTEM_CHANGE_TIMEOUT_MS = 15_000;

    private static final String READ_SYSTEM_DARK_MODE_SCRIPT =
        "tell app \"System Events\" to tell appearance preferences to get dark mode";

    private static final String SET_SYSTEM_DARK_MODE_SCRIPT_PREFIX =
        "tell app \"System Events\" to tell appearance preferences to set dark mode to ";

    private final AppDriver app;

    AppearanceDriver(AppDriver app) {
        this.app = app;
    }

    static Appearance current() {
        return AppDriver.readOnEventThread(() -> Prefs.get(PrefsKey.APPEARANCE));
    }

    static Shade themeShade() {
        return AppDriver.readOnEventThread(AppLookAndFeel::installedShade);
    }

    void switchTo(Appearance appearance) {
        GuiActionRunner.execute(
            () -> Prefs.property(PrefsKey.APPEARANCE).set(appearance)
        );
        finishTransition();
    }

    void restoringAppearance(Runnable body) {
        var original = current();

        try {
            body.run();
        } finally {
            switchTo(original);
        }
    }

    /**
     * Call this before a read of pixels that follows a change of appearance: pixels read before
     * the fade ends are a mix of the two appearances.
     */
    void finishTransition() {
        app.robot().waitForIdle();
        GuiActionRunner.execute(FlatAnimatedLafChange::stop);
        app.robot().waitForIdle();
    }

    Shade systemShade() {
        var text = app.runOsascript(READ_SYSTEM_DARK_MODE_SCRIPT);

        return Arrays.stream(Shade.values())
            .filter(shade -> darkModeText(shade).equals(text))
            .findFirst()
            .orElseThrow(() -> new AssertionError("The script gave no dark mode: " + text));
    }

    void setSystemShade(Shade shade) {
        app.runOsascript(SET_SYSTEM_DARK_MODE_SCRIPT_PREFIX + darkModeText(shade));
    }

    void restoringSystemShade(Runnable body) {
        var original = systemShade();

        try {
            body.run();
        } finally {
            setSystemShade(original);
        }
    }

    void awaitTheme(Shade shade) {
        Pause.pause(new Condition("the theme turns " + shade) {
            @Override
            public boolean test() {
                return themeShade() == shade;
            }
        }, Timeout.timeout(SYSTEM_CHANGE_TIMEOUT_MS));
        finishTransition();
    }

    private static String darkModeText(Shade shade) {
        return switch (shade) {
            case DARK -> "true";
            case LIGHT -> "false";
        };
    }
}
