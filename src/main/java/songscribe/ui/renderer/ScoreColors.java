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

/**
 * The colors that the score is drawn in.
 * <p>
 * Do not keep the color of a getter past one paint: each call reads the current theme, so a kept
 * color stays that of the old theme after the appearance changes.
 */
public final class ScoreColors {

    /** Whatever nothing highlights. */
    public static final Color ELEMENT_COLOR = Color.BLACK;

    public static final Color STAFF_LINE_COLOR = Color.BLACK;

    public static final Color PRINTABLE_AREA_COLOR = new Color(0x0AB1F6);

    /** A grace note that a release of the held button would remove. */
    static final Color PENDING_CANCEL_COLOR = Color.RED;

    /** The element that the pending insertion replaces. */
    static final Color REPLACED_ELEMENT_COLOR = new Color(249, 161, 161);

    private ScoreColors() {
    }

    public static Color getPlayingNoteColor() {
        return FlatLafKey.SCORE_PLAYING_NOTE_COLOR.get();
    }

    public static Color getPreviewElementColor() {
        return FlatLafKey.SCORE_PREVIEW_ELEMENT_COLOR.get();
    }

    public static Color getSelectionColor() {
        return FlatLafKey.SCORE_SELECTION_COLOR.get();
    }

    /**
     * Deliberately the overflow color: a lint error and an overflowing line both mean the score
     * shows something wrong with the document.
     */
    public static Color getLintColor() {
        return getOverflowColor();
    }

    public static Color getLineStartMarkColor() {
        return FlatLafKey.LYRIC_LINE_START_COLOR.get();
    }

    public static Color getOverflowColor() {
        return FlatLafKey.SCORE_OVERFLOW_COLOR.get();
    }
}
