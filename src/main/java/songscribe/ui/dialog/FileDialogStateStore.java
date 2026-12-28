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

import java.util.HashMap;

import com.formdev.flatlaf.util.SystemFileChooser;

import org.jspecify.annotations.Nullable;

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;

/** What the file windows remember from one opening to the next, kept with the user's preferences. */
final class FileDialogStateStore implements SystemFileChooser.StateStore {

    @Override
    public @Nullable String get(String key, @Nullable String def) {
        var value = Prefs.get(PrefsKey.FILE_DIALOG_STATE).get(key);
        return value != null ? value : def;
    }

    @Override
    public void put(String key, @Nullable String value) {
        var state = new HashMap<>(Prefs.get(PrefsKey.FILE_DIALOG_STATE));

        if (value == null) {
            state.remove(key);
        } else {
            state.put(key, value);
        }

        Prefs.put(PrefsKey.FILE_DIALOG_STATE, state);
    }
}
