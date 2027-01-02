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
package songscribe.ui.dialog.fontchooser.model;

import javax.swing.event.ChangeListener;

import songscribe.font.DocumentFont;

/**
 * @author Christos Bohoris
 */
public interface FontSelectionModel {
    DocumentFont getSelectedFont();

    /**
     * @return the family of the installed font that draws the selected font, which is a substitute
     *     when no installed font has its name
     */
    String getSelectedFontFamily();

    void setSelectedFont(DocumentFont font);

    void addChangeListener(ChangeListener listener);

    void removeChangeListener(ChangeListener listener);
}
