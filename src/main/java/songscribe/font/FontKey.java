/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.font;

/** The document-level font roles, each with its built-in font. */
public enum FontKey {
    TITLE(SourceSans3Font.PS_SEMIBOLD, 32),
    SUBTITLE(SourceSans3Font.PS_MEDIUM, 24),
    LYRICS(SourceSans3Font.PS_MEDIUM, 18),
    ATTRIBUTION(SourceSans3Font.PS_MEDIUM, 16),
    SUB_ATTRIBUTION(SourceSans3Font.PS_MEDIUM_ITALIC, 15),
    ANNOTATION(SourceSans3Font.PS_MEDIUM, 16),
    BANGLA("TiroBangla", 18),
    FOOTNOTE(SourceSans3Font.PS_MEDIUM, 14);

    private final DocumentFont builtInFont;

    FontKey(String psName, int points) {
        builtInFont = new DocumentFont(psName, new FontSize(points));
    }

    /** The default font of the role. The defaults are built in, and no preference overrides them. */
    public DocumentFont builtInFont() {
        return builtInFont;
    }
}
