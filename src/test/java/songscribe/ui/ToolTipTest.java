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

package songscribe.ui;

import java.awt.event.KeyEvent;
import java.awt.event.MouseEvent;
import java.io.IOException;
import java.util.List;
import javax.swing.JComponent;
import javax.swing.JPanel;
import javax.swing.KeyStroke;
import javax.swing.ToolTipManager;
import javax.swing.text.BadLocationException;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.util.Utils;

import static org.assertj.core.api.Assertions.assertThat;

class ToolTipTest extends UnitTest {

    private static final int DELAY_BEFORE_MS = 1234;

    private int delayOfTheRun;

    @BeforeEach
    void setUp() {
        var toolTipManager = ToolTipManager.sharedInstance();
        delayOfTheRun = toolTipManager.getDismissDelay();
        toolTipManager.setDismissDelay(DELAY_BEFORE_MS);
    }

    @AfterEach
    void tearDown() {
        ToolTipManager.sharedInstance().setDismissDelay(delayOfTheRun);
    }

    @Test
    void testHtmlShowsSectionsInOrderWithABlankLineBetween() throws IOException, BadLocationException {
        var accelerator = KeyStroke.getKeyStroke(KeyEvent.VK_S, UIUtils.MENU_SHORTCUT_MASK);
        var keys = Utils.getPlatformModifiersString(accelerator) + Utils.getPlatformKeyString(accelerator);
        var toolTip = new ToolTip(List.of(
            new ToolTip.Section("Save <now>", accelerator, "Writes a & b"),
            new ToolTip.Section("Close", "Ends <it>")));
        var lines = SwingHtmlText.linesOf(toolTip.html());

        assertThat(lines.getFirst()).startsWith("Save <now>").endsWith("(" + keys + ')');
        assertThat(lines.subList(1, lines.size())).containsExactly(
            "Writes a & b",
            "",
            "Close",
            "Ends <it>");
    }

    @Test
    void testHtmlShowsAFunctionKeyByItsName() throws IOException, BadLocationException {
        var accelerator = KeyStroke.getKeyStroke(KeyEvent.VK_F4, 0);
        var toolTip = ToolTip.of(new ToolTip.Section("Close", accelerator, "Ends it"));

        assertThat(SwingHtmlText.linesOf(toolTip.html()).getFirst()).endsWith("(F4)");
    }

    @Test
    void testPointerMovingAcrossHeldComponentsRestoresTheDelayInForceBeforeTheFirst() {
        var first = heldPanel();
        var second = heldPanel();
        var toolTipManager = ToolTipManager.sharedInstance();

        move(first, MouseEvent.MOUSE_ENTERED);
        var delayOverFirst = toolTipManager.getDismissDelay();

        // The first component gets no exit, as when it is removed from under the pointer.
        move(second, MouseEvent.MOUSE_ENTERED);
        var delayOverSecond = toolTipManager.getDismissDelay();

        move(second, MouseEvent.MOUSE_EXITED);
        var delayAfterExit = toolTipManager.getDismissDelay();

        // The listener is shared by the whole process, so a failure before the last move would
        // leave it holding the delay of this test.
        assertThat(delayOverFirst).isEqualTo(Integer.MAX_VALUE);
        assertThat(delayOverSecond).isEqualTo(Integer.MAX_VALUE);
        assertThat(delayAfterExit).isEqualTo(DELAY_BEFORE_MS);
    }

    private static JComponent heldPanel() {
        var panel = new JPanel();
        ToolTip.keepOpenWhileHovered(panel);
        return panel;
    }

    private static void move(JComponent component, int eventId) {
        component.dispatchEvent(new MouseEvent(component, eventId, 0L, 0, 0, 0, 0, false));
    }
}
