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
import java.util.Objects;
import javax.swing.AbstractButton;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.Strings;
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

    /** A note with no lyric, a single barline, and a note with a lyric. */
    private static final String BARLINE_FIXTURE = "barline-between-notes";

    private static final int FIRST_NOTE = 0;

    private final MessagesPanelDriver panel = new MessagesPanelDriver(score);
    private final LyricEditorDriver lyrics = new LyricEditorDriver(score);
    private final UndoDriver undo = new UndoDriver(app, score);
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
    void testTheThreeStatusIconsDiffer() {
        var empty = referenceIcon(ReportStatus.EMPTY);
        var changes = referenceIcon(ReportStatus.CHANGES);
        var findings = referenceIcon(ReportStatus.FINDINGS);

        assertThat(samePixels(empty, changes) || samePixels(empty, findings) || samePixels(changes, findings))
            .as("the three status icons differ").isFalse();
    }

    @ParameterizedTest(name = "panel shown: {0}")
    @ValueSource(booleans = {true, false})
    void testTheIconShowsTheEmptyStatusOnANewSong(boolean panelShown) {
        score.newSong();
        setPanelShown(panelShown);

        assertIcon(ReportStatus.EMPTY, "a new song");
    }

    @ParameterizedTest(name = "panel shown: {0}")
    @ValueSource(booleans = {true, false})
    void testTheIconShowsTheFindingsStatusOnASongWithAFinding(boolean panelShown) {
        score.loadFixture(BARLINE_FIXTURE);
        setPanelShown(panelShown);

        assertIcon(ReportStatus.FINDINGS, "a song with a finding");
    }

    @ParameterizedTest(name = "panel shown: {0}")
    @ValueSource(booleans = {true, false})
    void testTheIconShowsTheChangesStatusAfterTheFirstNoteIsDeleted(boolean panelShown) {
        score.loadFixture(BARLINE_FIXTURE);
        deleteTheFirstNote();
        setPanelShown(panelShown);

        assertIcon(ReportStatus.CHANGES, "a song with a change and no finding");
    }

    @Test
    void testUndoOfTheDeletionBringsTheFindingsIconBack() {
        score.loadFixture(BARLINE_FIXTURE);
        deleteTheFirstNote();

        undo.undo();

        assertIcon(ReportStatus.FINDINGS, "after Undo restores the note with no lyric");
    }

    @Test
    void testALyricOnTheNoteWithoutOneBringsTheEmptyIconBack() {
        score.loadFixture(BARLINE_FIXTURE);

        lyrics.openLyricEditorOn(ScoreDriver.FIRST_LINE, FIRST_NOTE);
        lyrics.type(LyricEditorDriver.SYLLABLE);
        lyrics.pressEditorKey(KeyEvent.VK_ENTER, 0);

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
            case FINDINGS -> score.loadFixture(BARLINE_FIXTURE);
            case CHANGES -> {
                score.loadFixture(BARLINE_FIXTURE);
                deleteTheFirstNote();
            }
        }
    }

    private void deleteTheFirstNote() {
        score.selectNote(ScoreDriver.FIRST_LINE, FIRST_NOTE);
        app.clickAction(Actions.DELETE_ACTION);

        assertThat(GuiActionRunner.execute(() -> score.song().getLine(ScoreDriver.FIRST_LINE).getElement(FIRST_NOTE)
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
        var size = Objects.requireNonNull(GuiActionRunner.execute(() -> host.getIcon().getIconWidth()));

        return capture(status.icon(size), host);
    }

    private void assertIcon(ReportStatus expected, String when) {
        var button = messagesButton();
        var icon = Objects.requireNonNull(GuiActionRunner.execute(button::getIcon));

        assertThat(samePixels(capture(icon, button), referenceIcon(expected)))
            .as(when + ": the button shows the status icon").isTrue();
    }

    private void assertControlsFollow(boolean shown, String when) {
        var button = messagesButton();
        var menuItem = GuiActionRunner.execute(() -> app.findMenuItemForAction(null, Actions.TOGGLE_MESSAGES_ACTION));
        assertThat(menuItem).isNotNull();
        var showText = Strings.get(Strings.ACTION_WINDOW_MESSAGES_SHOW_TOOLTIP);
        var hideText = Strings.get(Strings.ACTION_WINDOW_MESSAGES_HIDE_TOOLTIP);

        assertThat(MessagesPanelDriver.isMessagesPanelVisible()).as(when + ": the panel shows").isEqualTo(shown);
        assertThat(GuiActionRunner.execute(button::isSelected)).as(when + ": the button is selected").isEqualTo(shown);
        assertThat(GuiActionRunner.execute(() -> button.getToolTipText())).as(when + ": the button's tooltip")
            .contains(shown ? hideText : showText)
            .doesNotContain(shown ? showText : hideText);
        assertThat(GuiActionRunner.execute(menuItem::isSelected)).as(when + ": the menu item is checked").isEqualTo(shown);
    }
}
