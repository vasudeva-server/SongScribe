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

import java.awt.Insets;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class FlatLafKeyTest extends UnitTest {

    @Test
    void testWritingToReturnedInsetsChangesNoLaterRead() {
        var key = FlatLafKey.DIALOG_STD_PADDING;
        var original = (Insets) key.get().clone();
        var returned = key.get();

        returned.top++;
        returned.left++;
        returned.bottom++;
        returned.right++;

        assertThat(key.get()).isEqualTo(original);
    }
}
