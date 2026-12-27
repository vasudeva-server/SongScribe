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

import org.junit.jupiter.api.Test;

import songscribe.lookandfeel.Shade;
import songscribe.ui.Appearance;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * With the System appearance, the application's theme follows the operating system's dark mode
 * while the application runs. The test changes the dark mode of the machine, and restores it.
 */
class SystemAppearanceTest extends E2ETest {

    private final AppearanceDriver appearance = new AppearanceDriver(app);

    @Test
    void testTheSystemAppearanceFollowsTheOperatingSystemDarkMode() {
        appearance.restoringAppearance(() -> appearance.restoringSystemShade(() -> {
            var firstShade = appearance.systemShade();
            var otherShade = firstShade == Shade.DARK ? Shade.LIGHT : Shade.DARK;

            // The first appearance is the opposite of the machine's, so that the theme matches the
            // system after System is chosen only if choosing System changed it.
            appearance.switchTo(firstShade == Shade.DARK ? Appearance.LIGHT : Appearance.DARK);
            appearance.switchTo(Appearance.SYSTEM);
            assertThat(AppearanceDriver.themeShade()).as("the theme matches the system when System is chosen")
                .isEqualTo(firstShade);

            appearance.setSystemShade(otherShade);
            appearance.awaitTheme(otherShade);

            assertThat(AppearanceDriver.current()).as("the preference stays System").isEqualTo(Appearance.SYSTEM);
        }));
    }
}
