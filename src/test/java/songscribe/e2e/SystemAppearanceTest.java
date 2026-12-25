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

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import songscribe.ui.Appearance;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * With the System appearance, the application's theme follows the operating system's dark mode
 * while the application runs. The test toggles the dark mode of the machine, and restores it.
 */
class SystemAppearanceTest extends E2ETest {

    private final AppearanceDriver appearance = new AppearanceDriver(app);

    private Appearance originalAppearance = Appearance.SYSTEM;
    private boolean originalSystemDark = false;

    @BeforeEach
    void rememberWhatTheTestChanges() {
        originalAppearance = AppearanceDriver.current();
        originalSystemDark = appearance.systemDarkMode();
    }

    @AfterEach
    void restoreWhatTheTestChanged() {
        try {
            appearance.setSystemDarkMode(originalSystemDark);
        } finally {
            appearance.switchTo(originalAppearance);
        }
    }

    @Test
    void testTheSystemAppearanceFollowsTheOperatingSystemDarkMode() {
        // Switching from another appearance is what makes the application watch the system. That
        // appearance is the opposite of the machine's, so that the theme matches the system after
        // System is chosen only if choosing System changed it.
        appearance.switchTo(originalSystemDark ? Appearance.LIGHT : Appearance.DARK);
        appearance.switchTo(Appearance.SYSTEM);
        assertThat(AppearanceDriver.isThemeDark()).as("the theme matches the system when System is chosen")
            .isEqualTo(originalSystemDark);

        appearance.toggleSystemDarkMode();
        appearance.awaitTheme(!originalSystemDark);

        assertThat(AppearanceDriver.current()).as("the preference stays System").isEqualTo(Appearance.SYSTEM);
        assertThat(AppearanceDriver.isThemeDark()).as("the theme follows the system change")
            .isEqualTo(!originalSystemDark);
    }
}
