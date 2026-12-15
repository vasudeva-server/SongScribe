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
import java.awt.image.BufferedImage;
import java.util.stream.Stream;
import javax.swing.AbstractButton;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.Appearance;
import songscribe.ui.action.Actions;
import songscribe.ui.component.ReportStatus;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.PixelCapture.capture;
import static songscribe.e2e.PixelCapture.samePixels;

/**
 * The toolbar's Messages button, the Window menu's Messages item and the keyboard shortcut each
 * show and hide the Messages panel, and the other two follow; the button's icon follows what the
 * panel lists, whether the panel shows or not.
 */
class MessagesPanelToggleTest extends E2ETest {

    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);
    private final UndoDriver undo = new UndoDriver(score);
    private final AppearanceDriver appearance = new AppearanceDriver(app);

    private enum Control {
        BUTTON,
        MENU_ITEM,
        SHORTCUT
    }

    @ParameterizedTest(name = "{0}")
    @EnumSource(Control.class)
    void testEachControlTogglesThePanelAndTheOtherTwoFollow(Control control) {
        score.newSong();
        panel.hideMessagesPanel();
        assertControlsFollow(false, "with the panel hidden");

        toggleWith(control);
        assertControlsFollow(true, "after the control shows the panel");

        toggleWith(control);
        assertControlsFollow(false, "after the control hides the panel");
    }

    @Test
    void testTheStatusIconsDiffer() {
        var statuses = ReportStatus.values();

        for (var first = 0; first < statuses.length; first++) {
            for (var second = first + 1; second < statuses.length; second++) {
                assertThat(samePixels(referenceIcon(statuses[first]), referenceIcon(statuses[second])))
                    .as("the icons of " + statuses[first] + " and " + statuses[second] + " differ").isFalse();
            }
        }
    }

    @ParameterizedTest(name = "{0}, panel shown: {1}")
    @MethodSource("statusesWithPanelStates")
    void testTheIconShowsTheStatusOfTheSong(ReportStatus status, boolean panelShown) {
        showStatus(status);
        setPanelShown(panelShown);

        assertIcon(status, "a song with the status " + status);
    }

    private static Stream<Arguments> statusesWithPanelStates() {
        return Stream.of(ReportStatus.values())
            .flatMap(status -> Stream.of(true, false).map(shown -> Arguments.of(status, shown)));
    }

    @Test
    void testUndoOfTheDeletionBringsTheFindingsIconBack() {
        score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);
        deleteTheFirstNote();

        undo.undo();

        assertIcon(ReportStatus.FINDINGS, "after Undo restores the note with no lyric");
    }

    @Test
    void testALyricOnTheNoteWithoutOneBringsTheEmptyIconBack() {
        score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);

        lyrics.openLyricEditorOn(SongFixture.BARLINE_BETWEEN_NOTES.at(Place.FIRST_NOTE));
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.pressEditorKey(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0));

        assertIcon(ReportStatus.EMPTY, "after the last finding is removed, with no change");
    }

    /** The icons with no color of their own follow the theme; the findings icon stays red. */
    @ParameterizedTest(name = "{0}")
    @EnumSource(ReportStatus.class)
    void testTheStatusIconFollowsTheThemeUnlessItHasItsOwnColor(ReportStatus status) {
        showStatus(status);
        var original = AppearanceDriver.current();

        try {
            appearance.switchTo(Appearance.LIGHT);
            assertIcon(status, "in the light theme");
            var light = referenceIcon(status);

            appearance.switchTo(Appearance.DARK);
            assertIcon(status, "in the dark theme");

            assertThat(samePixels(light, referenceIcon(status))).as("the icon is the same in both themes")
                .isEqualTo(status == ReportStatus.FINDINGS);
        } finally {
            appearance.switchTo(original);
        }
    }

    private void showStatus(ReportStatus status) {
        switch (status) {
            case EMPTY -> score.newSong();
            case FINDINGS -> score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);
            case CHANGES -> {
                score.loadFixture(SongFixture.BARLINE_BETWEEN_NOTES);
                deleteTheFirstNote();
            }
        }
    }

    private void deleteTheFirstNote() {
        var firstNote = SongFixture.BARLINE_BETWEEN_NOTES.at(Place.FIRST_NOTE);
        score.selectNote(firstNote);
        app.clickMenuItem(Actions.DELETE_ACTION);

        assertThat(GuiActionRunner.execute(() -> score.song().elementAt(firstNote)
            .getType().isNote()))
            .as("deleting the first note removes the barline left first").isTrue();
    }

    private void setPanelShown(boolean shown) {
        if (shown) {
            panel.showMessagesPanel();
        } else {
            panel.hideMessagesPanel();
        }
    }

    private void toggleWith(Control control) {
        switch (control) {
            case BUTTON -> {
                app.robot().click(messagesButton());
                app.pause();
            }
            case MENU_ITEM -> app.clickMenuItem(Actions.TOGGLE_MESSAGES_ACTION);
            case SHORTCUT -> app.pressShortcut(Actions.TOGGLE_MESSAGES_ACTION);
        }
    }

    private AbstractButton messagesButton() {
        return app.findButtonByName(Actions.TOGGLE_MESSAGES_ACTION.getActionCommand());
    }

    private BufferedImage referenceIcon(ReportStatus status) {
        var host = messagesButton();
        var size = AppDriver.readOnEventThread(() -> host.getIcon().getIconWidth());

        return capture(status.icon(size), host);
    }

    private void assertIcon(ReportStatus expected, String when) {
        var button = messagesButton();
        var icon = AppDriver.readOnEventThread(button::getIcon);

        assertThat(samePixels(capture(icon, button), referenceIcon(expected)))
            .as(when + ": the button shows the status icon").isTrue();
    }

    private void assertControlsFollow(boolean shown, String when) {
        var button = messagesButton();
        var showText = Strings.get(Strings.ACTION_WINDOW_MESSAGES_SHOW_TOOLTIP);
        var hideText = Strings.get(Strings.ACTION_WINDOW_MESSAGES_HIDE_TOOLTIP);

        assertThat(panel.isMessagesPanelVisible()).as(when + ": the panel shows").isEqualTo(shown);
        assertThat(GuiActionRunner.execute(button::isSelected)).as(when + ": the button is selected").isEqualTo(shown);
        assertThat(GuiActionRunner.execute(() -> button.getToolTipText())).as(when + ": the button's tooltip")
            .contains(shown ? hideText : showText)
            .doesNotContain(shown ? showText : hideText);
        assertThat(app.isMenuItemChecked(Actions.TOGGLE_MESSAGES_ACTION)).as(when + ": the menu item is checked")
            .isEqualTo(shown);
    }
}
