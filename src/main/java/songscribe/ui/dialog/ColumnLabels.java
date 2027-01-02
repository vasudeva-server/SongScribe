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

import java.util.List;
import javax.swing.JLabel;

import songscribe.Strings;
import songscribe.ui.component.WidestTextLabel;

/** The labels of two rows, one above the other, whose fields line up. */
record ColumnLabels(JLabel first, JLabel second) {

    /** The {@code Strings} keys of the texts of {@link ColumnLabels}. */
    record Keys(Strings.PlainKey first, Strings.PlainKey second) {}

    static ColumnLabels of(Keys keys) {
        var firstText = keys.first().get();
        var secondText = keys.second().get();
        var texts = List.of(firstText, secondText);

        return new ColumnLabels(new WidestTextLabel(firstText, texts), new WidestTextLabel(secondText, texts));
    }
}
