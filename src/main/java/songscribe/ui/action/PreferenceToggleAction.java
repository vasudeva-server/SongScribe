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

package songscribe.ui.action;

import java.awt.event.ActionEvent;

import org.jspecify.annotations.Nullable;

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.component.MainFrame;

/**
 * A toggle whose selected state is a boolean preference: it starts from the stored value, and
 * each toggle stores the new one.
 */
public abstract class PreferenceToggleAction extends SelectableUIAction {

    private final PrefsKey prefsKey;

    protected PreferenceToggleAction(
        MainFrame mainFrame,
        @Nullable String name,
        @Nullable String icon,
        int size,
        String actionCommand,
        @Nullable String tooltip,
        PrefsKey prefsKey,
        Flag... flags
    ) {
        super(mainFrame, name, icon, size, actionCommand, tooltip, flags);
        this.prefsKey = prefsKey;
        setSelected(Prefs.getBoolean(prefsKey));
    }

    @Override
    protected final void performAction(ActionEvent e) {
        Prefs.put(prefsKey, isSelected());
    }
}
