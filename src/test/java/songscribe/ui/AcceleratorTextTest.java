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

package songscribe.ui;

import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.condition.EnabledOnOs;
import org.junit.jupiter.api.condition.OS;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class AcceleratorTextTest extends UnitTest {

    @Test
    void testAKeyWhoseCharacterIsNotItsCodeIsWrittenByName() {
        var accelerator = KeyStroke.getKeyStroke(KeyEvent.VK_F4, 0);

        assertThat(AcceleratorText.of(accelerator)).isEqualTo("F4");
    }

    @Test
    @EnabledOnOs(OS.MAC)
    void testTheModifiersAreInTheOrderOfTheMacOsMenuBar() {
        var accelerator = KeyStroke.getKeyStroke(
            KeyEvent.VK_Z,
            InputEvent.META_DOWN_MASK
                | InputEvent.SHIFT_DOWN_MASK
                | InputEvent.ALT_DOWN_MASK
                | InputEvent.CTRL_DOWN_MASK
        );

        assertThat(AcceleratorText.of(accelerator)).isEqualTo("⌃⌥⇧⌘Z");
    }
}
