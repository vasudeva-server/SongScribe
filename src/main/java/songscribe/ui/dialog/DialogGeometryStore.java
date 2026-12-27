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

import org.jspecify.annotations.Nullable;

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;

/**
 * Where each dialog class's window geometry lives between openings, backed by the
 * {@link PrefsKey#DIALOG_GEOMETRY} preference. EDT-only by contract.
 *
 * <p>An entry is named by the simple name of the dialog class, so renaming a dialog class loses
 * its saved geometry.
 */
final class DialogGeometryStore {

    private DialogGeometryStore() {}

    /**
     * @return null if no geometry is saved for the dialog
     */
    static @Nullable DialogGeometry load(Class<? extends BaseDialog> dialogClass) {
        return Prefs.get(PrefsKey.DIALOG_GEOMETRY).get(dialogClass.getSimpleName());
    }

    static void save(Class<? extends BaseDialog> dialogClass, DialogGeometry geometry) {
        var geometries = new HashMap<>(Prefs.get(PrefsKey.DIALOG_GEOMETRY));
        geometries.put(dialogClass.getSimpleName(), geometry);
        Prefs.put(PrefsKey.DIALOG_GEOMETRY, geometries);
    }
}
