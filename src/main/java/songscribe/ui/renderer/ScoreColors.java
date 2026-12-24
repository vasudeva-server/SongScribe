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

package songscribe.ui.renderer;

import java.awt.Color;

import songscribe.ui.FlatLafKey;
import songscribe.ui.FlatLafProps;

/**
 * The colors of the theme that the score is drawn in.
 * <p>
 * Do not keep a color past one paint: each call reads the current theme, so a kept color stays
 * that of the old theme after the appearance changes.
 */
public final class ScoreColors {

    private ScoreColors() {
    }

    public static Color getPlayingNoteColor() {
        return FlatLafProps.getColor(FlatLafKey.SCORE_PLAYING_NOTE_COLOR);
    }

    public static Color getPreviewElementColor() {
        return FlatLafProps.getColor(FlatLafKey.SCORE_PREVIEW_ELEMENT_COLOR);
    }

    public static Color getSelectionColor() {
        return FlatLafProps.getColor(FlatLafKey.SCORE_SELECTION_COLOR);
    }

    /**
     * Deliberately the overflow color: a lint error and an overflowing line both mean the score
     * shows something wrong with the document.
     */
    public static Color getLintColor() {
        return FlatLafProps.getColor(FlatLafKey.SCORE_OVERFLOW_COLOR);
    }
}
