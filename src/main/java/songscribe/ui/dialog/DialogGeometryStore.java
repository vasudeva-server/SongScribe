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
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;

/**
 * Where each dialog class's window geometry lives between openings, backed by the
 * {@link PrefsKey#DIALOG_GEOMETRY} preference. EDT-only by contract.
 */
final class DialogGeometryStore {

    private static final Map<Class<?>, DialogGeometry> GEOMETRY_BY_CLASS = new HashMap<>();

    private DialogGeometryStore() {}

    /**
     * @return {@code null} if neither this process nor the preference has one
     */
    static @Nullable DialogGeometry load(Class<?> dialogClass) {
        var geometry = GEOMETRY_BY_CLASS.get(dialogClass);

        if (geometry == null) {
            geometry = Prefs.get(PrefsKey.DIALOG_GEOMETRY).get(dialogClass.getSimpleName());

            if (geometry != null) {
                GEOMETRY_BY_CLASS.put(dialogClass, geometry);
            }
        }

        return geometry;
    }

    static void save(Class<?> dialogClass, DialogGeometry geometry) {
        GEOMETRY_BY_CLASS.put(dialogClass, geometry);

        // Every other dialog keeps its entry.
        var geometries = new HashMap<>(Prefs.get(PrefsKey.DIALOG_GEOMETRY));
        geometries.put(dialogClass.getSimpleName(), geometry);
        Prefs.put(PrefsKey.DIALOG_GEOMETRY, geometries);
    }
}
