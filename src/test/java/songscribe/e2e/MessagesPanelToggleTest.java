/*
 * SongScribe song notation program
 * Copyright (C) Sri Chinmoy Centres International
 *
 * This file is part of SongScribe.
 *
 * SongScribe is free software; you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation; either version 3 of the License, or
 * (at your option) any later version.
 *
 * SongScribe is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */

package songscribe.e2e;

import java.awt.event.KeyEvent;
import java.awt.image.BufferedImage;
import java.util.Objects;
import javax.swing.AbstractButton;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.ui.action.Actions;
import songscribe.ui.component.ReportStatus;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The toolbar's Messages button, the Window menu's Messages item and the keyboard shortcut each
 * show and hide the Messages panel, and the other two follow; the button's icon follows what the
 * panel lists, whether the panel shows or not.
 */
class MessagesPanelToggleTest extends MessagesPanelE2ETest {

    private static final int BARLINE = 1;

    @Test
    void testTheButtonTheMenuItemAndTheShortcutEachToggleThePanelAndTheOthersFollow() {
        resetSong();
        hideMessagesPanel();
        assertControlsFollow(false, "with the panel hidden");

        robot.click(messagesButton());
        pause();
        assertControlsFollow(true, "after a click on the button");
        robot.click(messagesButton());
        pause();
        assertControlsFollow(false, "after a second click on the button");

        clickMenuItem(Actions.TOGGLE_MESSAGES_ACTION);
        assertControlsFollow(true, "after the menu item");
        clickMenuItem(Actions.TOGGLE_MESSAGES_ACTION);
        assertControlsFollow(false, "after the menu item again");

        pressShortcut(Actions.TOGGLE_MESSAGES_ACTION);
        assertControlsFollow(true, "after the shortcut");
        pressShortcut(Actions.TOGGLE_MESSAGES_ACTION);
        assertControlsFollow(false, "after the shortcut again");
    }

    @Test
    void testTheStatusIconFollowsTheReportWithThePanelShownOrHidden() {
        var button = messagesButton();
        var empty = referenceIcon(ReportStatus.EMPTY, button);
        var changes = referenceIcon(ReportStatus.CHANGES, button);
        var findings = referenceIcon(ReportStatus.FINDINGS, button);

        assertThat(samePixels(empty, changes) || samePixels(empty, findings) || samePixels(changes, findings))
            .as("the three status icons differ").isFalse();

        resetSong();
        showMessagesPanel();
        assertIcon(empty, "a new song, with the panel shown");

        hideMessagesPanel();
        buildANoteWithNoLyricABarlineAndANoteWithALyric();
        assertIcon(findings, "a song with a finding, with the panel hidden");

        selectNote(LINE, 0);
        clickAction(Actions.DELETE_ACTION);
        assertThat(GuiActionRunner.execute(() -> song().getLine(LINE).getElement(0).getType().isNote()))
            .as("deleting the first note removes the barline left first").isTrue();
        assertIcon(changes, "a song with a change and no finding, with the panel hidden");

        showMessagesPanel();
        assertIcon(changes, "a song with a change and no finding, with the panel shown");

        clickMenuItem(Actions.UNDO_ACTION);
        assertIcon(findings, "after Undo restores the note with no lyric");

        openLyricEditorOn(LINE, 0);
        type(SYLLABLE);
        pressEditorKey(KeyEvent.VK_ENTER, 0);
        assertIcon(empty, "after the last finding is removed, with no change");
    }

    /** Line {@value #LINE}: a note with no lyric, a single barline, and a note with a lyric. */
    private void buildANoteWithNoLyricABarlineAndANoteWithALyric() {
        resetSong();
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
        selectDuration(actionFor(Actions.BARLINE_ACTIONS, ElementType.SINGLE_BARLINE));
        clickAt(insertionPoint(LINE, MIDDLE_STAFF_LINE));
        performLayout(LINE);
        buildNotes(LINE, Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
        openLyricEditorOn(LINE, BARLINE + 1);
        type(SYLLABLE);
        pressEditorKey(KeyEvent.VK_ENTER, 0);

        assertThat(GuiActionRunner.execute(() -> song().getLine(LINE).getElement(BARLINE).getType()))
            .isEqualTo(ElementType.SINGLE_BARLINE);
    }

    private AbstractButton messagesButton() {
        return findButtonByName(Actions.TOGGLE_MESSAGES_ACTION.getActionCommand());
    }

    private BufferedImage referenceIcon(ReportStatus status, AbstractButton host) {
        var size = Objects.requireNonNull(GuiActionRunner.execute(() -> host.getIcon().getIconWidth()));

        return capture(status.icon(size), host);
    }

    private void assertIcon(BufferedImage expected, String when) {
        var button = messagesButton();
        var icon = Objects.requireNonNull(GuiActionRunner.execute(button::getIcon));

        assertThat(samePixels(capture(icon, button), expected)).as(when + ": the button shows the status icon").isTrue();
    }

    private void assertControlsFollow(boolean shown, String when) {
        var button = messagesButton();
        var menuItem = GuiActionRunner.execute(() -> findMenuItemForAction(null, Actions.TOGGLE_MESSAGES_ACTION));
        assertThat(menuItem).isNotNull();
        var showText = Strings.get(Strings.ACTION_WINDOW_MESSAGES_SHOW_TOOLTIP);
        var hideText = Strings.get(Strings.ACTION_WINDOW_MESSAGES_HIDE_TOOLTIP);

        assertThat(isMessagesPanelVisible()).as(when + ": the panel shows").isEqualTo(shown);
        assertThat(GuiActionRunner.execute(button::isSelected)).as(when + ": the button is selected").isEqualTo(shown);
        assertThat(GuiActionRunner.execute(() -> {
            return button.getToolTipText();
        })).as(when + ": the button's tooltip")
            .contains(shown ? hideText : showText)
            .doesNotContain(shown ? showText : hideText);
        assertThat(GuiActionRunner.execute(menuItem::isSelected)).as(when + ": the menu item is checked").isEqualTo(shown);
    }
}
