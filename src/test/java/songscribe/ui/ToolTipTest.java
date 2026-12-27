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

import static org.assertj.core.api.Assertions.assertThat;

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
            new ToolTip.Section("Close", null, "Ends <it>")));

        assertThat(SwingHtmlText.linesOf(toolTip.html())).containsExactly(
            "Save <now>  (" + keys + ')',
            "Writes a & b",
            "",
            "Close",
            "Ends <it>");
    }

    @Test
    void testPointerMovingAcrossHeldComponentsRestoresTheDelayInForceBeforeTheFirst() {
        var first = heldPanel();
        var second = heldPanel();
        var toolTipManager = ToolTipManager.sharedInstance();

        move(first, MouseEvent.MOUSE_ENTERED);
        assertThat(toolTipManager.getDismissDelay()).isEqualTo(Integer.MAX_VALUE);

        // The first component gets no exit, as when it is removed from under the pointer.
        move(second, MouseEvent.MOUSE_ENTERED);
        assertThat(toolTipManager.getDismissDelay()).isEqualTo(Integer.MAX_VALUE);

        move(second, MouseEvent.MOUSE_EXITED);
        assertThat(toolTipManager.getDismissDelay()).isEqualTo(DELAY_BEFORE_MS);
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
