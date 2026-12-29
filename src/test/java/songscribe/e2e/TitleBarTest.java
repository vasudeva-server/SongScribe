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

import java.util.concurrent.CountDownLatch;
import java.util.function.IntPredicate;
import javax.swing.JLabel;
import javax.swing.UIManager;

import com.apple.eawt.FullScreenAdapter;
import com.apple.eawt.FullScreenUtilities;
import com.apple.eawt.event.FullScreenEvent;
import com.formdev.flatlaf.ui.FlatNativeMacLibrary;
import com.formdev.flatlaf.util.SystemInfo;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.timing.Condition;
import org.assertj.swing.timing.Pause;
import org.assertj.swing.timing.Timeout;
import org.junit.jupiter.api.Test;

import songscribe.e2e.SongFixture.Place;
import songscribe.ui.Appearance;
import songscribe.ui.UIUtils;
import songscribe.ui.component.ComponentNames;
import songscribe.ui.platform.mac.MacWindowControls;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assumptions.assumeTrue;

/**
 * On macOS Tahoe and later the title starts after the window controls, and in full screen, which
 * hides them, it starts near the edge of the window.
 */
class TitleBarTest extends E2ETest {

    /** macOS animates the change to and from full screen. */
    private static final int FULL_SCREEN_TIMEOUT_MS = 10_000;

    private final UndoDriver undo = new UndoDriver(app);
    private final AppearanceDriver appearance = new AppearanceDriver(app);

    @Test
    void testTheTitleStartsAfterTheWindowControlsExceptInFullScreen() {
        assumeTrue(MacWindowControls.alignsTitleAfterControls());
        score.newSong();

        var controlsRightEdge = AppDriver.readOnEventThread(
            () -> (int) Math.round(MacWindowControls.zoomControlRightEdge()));
        var windowedIndent = titleIndent();

        assertThat(windowedIndent).as("the title starts after the controls").isGreaterThan(controlsRightEdge);

        toggleFullScreen();

        try {
            awaitTitleIndent("the title starts near the edge in full screen", indent -> indent < controlsRightEdge);
        } finally {
            toggleFullScreen();
            awaitTitleIndent("the title starts after the controls again", indent -> indent == windowedIndent);
            app.restoreWindow();
        }
    }

    @Test
    void testTheTitleBarMarksAnEditedSongInTheColorsOfTheThemeAndUndoTakesTheMarkOff() {
        assumeTrue(SystemInfo.isMacOS && SystemInfo.isMacFullWindowContentSupported);
        score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);
        var name = AppDriver.readOnEventThread(() -> AppDriver.mainFrame().getTitle());

        assertThat(titleText()).as("the title bar names the song").isEqualTo(name);

        score.selectNote(SongFixture.BARLINE_BETWEEN_NOTES.at(Place.FIRST_NOTE));
        app.clickMenuItem(AppDriver.actions().deleteAction);

        appearance.restoringAppearance(() -> {
            appearance.switchTo(Appearance.LIGHT);
            assertEditedTitle(name, "in the light theme");

            appearance.switchTo(Appearance.DARK);
            assertEditedTitle(name, "in the dark theme");
        });

        undo.undo();

        assertThat(titleText()).as("Undo takes the mark off").isEqualTo(name);
    }

    private void assertEditedTitle(String name, String when) {
        var editedColor = AppDriver.readOnEventThread(
            () -> UIUtils.hexRgb(UIManager.getColor("Label.disabledForeground")));

        assertThat(titleText()).as(when + ": the title bar marks the song as edited")
            .isNotEqualTo(name)
            .contains(UIUtils.plainTextHtml(name), editedColor);
    }

    private String titleText() {
        var label = titleLabel();

        return AppDriver.readOnEventThread(label::getText);
    }

    private int titleIndent() {
        var label = titleLabel();

        return AppDriver.readOnEventThread(() -> label.getInsets().left);
    }

    private JLabel titleLabel() {
        var frame = app.window().target();

        return AppDriver.readOnEventThread(() -> app.robot().finder()
            .findByName(frame, ComponentNames.TITLE_BAR_LABEL, JLabel.class, true));
    }

    private void awaitTitleIndent(String promise, IntPredicate expected) {
        Pause.pause(new Condition(promise) {
            @Override
            public boolean test() {
                return expected.test(titleIndent());
            }
        }, Timeout.timeout(FULL_SCREEN_TIMEOUT_MS));
        app.robot().waitForIdle();
    }

    /**
     * Returns only when macOS has ended the change. The title can move as soon as the change
     * starts, and macOS ignores a second toggle until the change ends.
     */
    private static void toggleFullScreen() {
        var frame = AppDriver.mainFrame();
        var changeEnded = new CountDownLatch(1);
        var listener = new FullScreenAdapter() {
            @Override
            public void windowEnteredFullScreen(FullScreenEvent event) {
                changeEnded.countDown();
            }

            @Override
            public void windowExitedFullScreen(FullScreenEvent event) {
                changeEnded.countDown();
            }
        };

        GuiActionRunner.execute(() -> {
            FullScreenUtilities.addFullScreenListenerTo(frame, listener);
            FlatNativeMacLibrary.toggleWindowFullScreen(frame);
        });

        try {
            Pause.pause(new Condition("macOS ends the change of full screen") {
                @Override
                public boolean test() {
                    return changeEnded.getCount() == 0;
                }
            }, Timeout.timeout(FULL_SCREEN_TIMEOUT_MS));
        } finally {
            GuiActionRunner.execute(() -> FullScreenUtilities.removeFullScreenListenerFrom(frame, listener));
        }
    }
}
