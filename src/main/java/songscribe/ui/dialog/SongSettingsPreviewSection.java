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

import java.awt.Insets;
import javax.swing.JComponent;

import songscribe.Strings;
import songscribe.ui.FlatLafKey;

/** The titled section that holds a tab's preview. */
final class SongSettingsPreviewSection extends TitledSection {

    SongSettingsPreviewSection(JComponent preview) {
        super(Strings.get(Strings.DIALOG_SONG_SETTINGS_SECTION_PREVIEW));
        var gap = FlatLafKey.DIALOG_COMPONENT_VERTICAL_EXTRA_GAP.get();
        add(new SongSettingsPreviewPadding(preview, new Insets(gap, 0, gap, 0)));
    }
}
