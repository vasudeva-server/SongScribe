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
package songscribe.ui.dialog;

import java.awt.Component;
import javax.swing.Box;

import songscribe.ui.FlatLafKey;

/** The space between two controls of a dialog. */
enum Gap {
    NORMAL(
        FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_GAP,
        FlatLafKey.DIALOG_COMPONENT_VERTICAL_GAP
    ),
    LARGE(
        FlatLafKey.DIALOG_COMPONENT_HORIZONTAL_EXTRA_GAP,
        FlatLafKey.DIALOG_COMPONENT_VERTICAL_EXTRA_GAP
    );

    private final FlatLafKey<Integer> horizontalKey;
    private final FlatLafKey<Integer> verticalKey;

    Gap(FlatLafKey<Integer> horizontalKey, FlatLafKey<Integer> verticalKey) {
        this.horizontalKey = horizontalKey;
        this.verticalKey = verticalKey;
    }

    int horizontalSize() {
        return horizontalKey.get();
    }

    int verticalSize() {
        return verticalKey.get();
    }

    Component horizontal() {
        return Box.createHorizontalStrut(horizontalSize());
    }

    Component vertical() {
        return Box.createVerticalStrut(verticalSize());
    }
}
