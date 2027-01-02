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
import java.util.stream.Collectors;

import songscribe.binding.Bindings;
import songscribe.font.DocumentFonts;

/**
 * The font rows of one tab or of a whole dialog, in the order that the user sees them. Immutable.
 *
 * @param rows no two edit the font of the same role
 */
record FontSettingRows(List<FontSettingRow> rows) {

    FontSettingRows {
        rows = List.copyOf(rows);
    }

    static FontSettingRows of(FontSettingRow... rows) {
        return new FontSettingRows(List.of(rows));
    }

    static FontSettingRows joining(List<FontSettingRows> parts) {
        return new FontSettingRows(parts.stream().flatMap(part -> part.rows().stream()).toList());
    }

    void show(DocumentFonts fonts) {
        rows.forEach(row -> row.show(fonts));
    }

    /** A role that no row edits keeps the font that it has in {@code fonts}. */
    DocumentFonts applyTo(DocumentFonts fonts) {
        return fonts.withFonts(
            rows.stream().collect(Collectors.toMap(FontSettingRow::fontKey, row -> row.font().get())));
    }

    /**
     * {@code action} runs after everything that is already registered on the font of a row, so register
     * first what it relies on.
     */
    void onChange(Bindings bindings, Runnable action) {
        rows.forEach(row -> bindings.onNotify(row.font(), action));
    }
}
