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

package songscribe.ui.dialog.fontchooser.listeners;

import javax.swing.event.ListSelectionEvent;
import javax.swing.event.ListSelectionListener;

import songscribe.font.InstalledFonts;
import songscribe.ui.dialog.fontchooser.FontContainer;

/**
 * Created by dheid on 4/1/17.
 * Modified by Aparajita Fishman
 */
public class FamilyListSelectionListener implements ListSelectionListener {

    private final FontContainer fontContainer;

    public FamilyListSelectionListener(FontContainer fontContainer) {
        this.fontContainer = fontContainer;
    }

    @Override
    public void valueChanged(ListSelectionEvent e) {
        if (e.getValueIsAdjusting()) {
            return;
        }

        var family = fontContainer.getSelectedFamily();
        var oldFont = fontContainer.getSelectedFont();
        var oldFace = oldFont.resolve();

        // A stated font that is not installed shows as its substitute's family, which a drag that
        // returns to it reports as a selection. That is no choice, so the stated name stays.
        if (!family.equals(oldFace.getFamily())) {
            var face = InstalledFonts.nearestFaceOf(oldFace, family);
            fontContainer.setSelectedFont(
                oldFont.withName(face.getPSName()).withSize(fontContainer.getSelectedSize()));
        }
    }
}
