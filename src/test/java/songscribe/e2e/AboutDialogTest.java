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
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;

import songscribe.ui.DialogWindows;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.AboutDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The About item of the native application menu shows the About window, and is disabled while a
 * dialog is open.
 */
class AboutDialogTest extends E2ETest {

    /** macOS follows it with the name of the process, which differs in a test run. */
    private static final String ABOUT_ITEM_PREFIX = "About ";

    private final DialogDriver dialogs = new DialogDriver(app);

    @Test
    void testSelectingAboutInTheApplicationMenuShowsTheAboutDialog() {
        score.newSong();

        app.selectApplicationMenuItem(ABOUT_ITEM_PREFIX);

        var about = dialogs.awaitDialog(AboutDialog.class);
        about.requireVisible();
        assertThat(AppDriver.readOnEventThread(() -> about.target().getLocation()))
            .as("the window opens centered across the main window, above its middle")
            .isEqualTo(AppDriver.readOnEventThread(() -> {
                var anchor = MainFrame.getInstance().getBounds();
                var size = about.target().getSize();
                var centerY = (int) Math.round(anchor.height * DialogWindows.DIALOG_CENTER_HEIGHT_FRACTION);

                return new Point(
                    anchor.x + (anchor.width - size.width) / 2,
                    anchor.y + centerY - size.height / 2);
            }));

        // Any key dismisses the window, which would otherwise stay up for later tests.
        app.pressKey(KeyStroke.getKeyStroke(KeyEvent.VK_ESCAPE, 0));
        about.requireNotVisible();
    }

    @Test
    void testTheAboutItemIsDisabledWhileADialogIsOpen() {
        score.newSong();

        var songSettings = dialogs.openSongSettings();

        assertThat(app.isApplicationMenuItemEnabled(ABOUT_ITEM_PREFIX)).as("disabled under a dialog").isFalse();

        dialogs.pressCancel(songSettings);
        app.robot().waitForIdle();

        assertThat(app.isApplicationMenuItemEnabled(ABOUT_ITEM_PREFIX)).as("enabled after the dialog").isTrue();
    }
}
