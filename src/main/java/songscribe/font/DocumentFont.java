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
package songscribe.font;

import java.awt.Font;

import songscribe.util.Copyable;

/**
 * The font that a document states for one role.
 *
 * @param psName the PostScript name the document states; it may name a font that is not installed
 * @param size a size in the {@link FontKey#sizes()} of {@code role}; the constructor throws
 *     {@link IllegalArgumentException} for any other
 */
public record DocumentFont(FontKey role, String psName, FontSize size) implements Copyable<DocumentFont> {

    public DocumentFont {
        var range = role.sizes();
        var least = range.least().points();
        var greatest = range.greatest().points();
        var points = size.points();

        if (points < least || points > greatest) {
            throw new IllegalArgumentException(
                "The font size of " + role + " is from " + least + " to " + greatest + " points, not " + points);
        }
    }

    public DocumentFont withName(String newPsName) {
        return new DocumentFont(role, newPsName, size);
    }

    /**
     * @param newSize a size in the range of the role
     */
    public DocumentFont withSize(FontSize newSize) {
        return new DocumentFont(role, psName, newSize);
    }

    /**
     * @param newRole a role whose range holds the size of this font
     */
    public DocumentFont forRole(FontKey newRole) {
        return new DocumentFont(newRole, psName, size);
    }

    @Override
    public DocumentFont copy() {
        return this;
    }

    /**
     * @return the installed font that draws this one, sized in document pixels, at a size that is not
     *     a whole number; a substitute when no installed font has {@link #psName()}, as
     *     {@link InstalledFonts#createFont(String, float)} chooses it
     */
    public Font resolve() {
        return InstalledFonts.createFont(psName, (float) size.docPx().value());
    }
}
