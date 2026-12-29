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

import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;

import songscribe.ui.DialogWindows;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The About item of the native application menu shows the About window. It is disabled while a
 * dialog is open, and it and the Settings item are disabled while an alert is open.
 */
class AboutDialogTest extends E2ETest {

    /** The window lands on whole pixels, so a center can be off by up to this much. */
    private static final double CENTER_TOLERANCE_PX = 1;

    private final DialogDriver dialogs = new DialogDriver(app);

    @Test
    void testSelectingAboutInTheApplicationMenuShowsTheAboutDialog() {
        score.newSong();

        var about = dialogs.openAbout();
        about.requireVisible();
        var anchor = AppDriver.readOnEventThread(() -> AppDriver.mainFrame().getBounds());
        var bounds = AppDriver.readOnEventThread(() -> about.target().getBounds());
        assertThat(bounds.getCenterX())
            .as("the window opens centered across the main window")
            .isCloseTo(anchor.getCenterX(), within(CENTER_TOLERANCE_PX));
        assertThat(bounds.getCenterY())
            .as("the window opens above the middle of the main window")
            .isCloseTo(
                anchor.y + anchor.height * DialogWindows.DIALOG_CENTER_HEIGHT_FRACTION,
                within(CENTER_TOLERANCE_PX));

        // Any key dismisses the window, which would otherwise stay up for later tests.
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
        about.requireNotVisible();
    }

    @Test
    void testTheAboutItemIsDisabledWhileADialogIsOpen() {
        score.newSong();

        var songSettings = dialogs.openSongSettings();

        assertThat(app.isApplicationMenuItemEnabled(DialogDriver.ABOUT_ITEM_PREFIX))
            .as("disabled under a dialog")
            .isFalse();

        dialogs.pressCancel(songSettings);
        app.robot().waitForIdle();

        assertThat(app.isApplicationMenuItemEnabled(DialogDriver.ABOUT_ITEM_PREFIX))
            .as("enabled after the dialog")
            .isTrue();
    }

    @Test
    void testTheAboutAndSettingsItemsAreDisabledWhileAnAlertIsOpen() {
        score.loadFixture(SongFixture.THREE_NOTES);

        var alert = dialogs.awaitAlertFromMenu(AppDriver.actions().printAction);
        var aboutUnderAlert = app.isApplicationMenuItemEnabled(DialogDriver.ABOUT_ITEM_PREFIX);
        var settingsUnderAlert = app.isApplicationMenuItemEnabled(DialogDriver.SETTINGS_ITEM_PREFIX);
        dialogs.dismissAlert(alert);
        app.robot().waitForIdle();

        assertThat(aboutUnderAlert).as("About under an alert").isFalse();
        assertThat(settingsUnderAlert).as("Settings under an alert").isFalse();
        assertThat(app.isApplicationMenuItemEnabled(DialogDriver.ABOUT_ITEM_PREFIX))
            .as("About after the alert")
            .isTrue();
        assertThat(app.isApplicationMenuItemEnabled(DialogDriver.SETTINGS_ITEM_PREFIX))
            .as("Settings after the alert")
            .isTrue();
    }
}
