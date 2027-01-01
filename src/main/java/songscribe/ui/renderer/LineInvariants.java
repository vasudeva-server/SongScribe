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

import java.awt.Graphics2D;

import org.jspecify.annotations.Nullable;

import songscribe.dom.Line;
import songscribe.dom.Song;
import songscribe.dom.StaffElement;
import songscribe.engraving.StaffPosition;
import songscribe.hit.HitTarget;
import songscribe.layout.ContentFit;
import songscribe.layout.LayoutResult;
import songscribe.layout.LyricFontMetrics;
import songscribe.ui.OutputScale;

/**
 * Immutable rendering state of one line.
 * <p>
 * An instance is valid only for the pass it was built for and must not be stored: its
 * {@link OutputScale} is captured at construction, so a kept instance that draws on the screen
 * would convert at the old zoom after a zoom change.
 *
 * @param layoutResult the layout to draw. It can be displaced for a preview, so it must not answer a hit
 *                     test or measure an insertion
 * @param staffLineFit of the line on its page, which a layout alone does not give: a line can also pass the
 *                     bottom of the page
 * @param editedLyric the syllable that the open lyric editor holds, or {@code null} when no editor is
 *                    open
 */
public record LineInvariants(
    LineHighlights highlights,
    MiddleLine middleLine,
    LayoutResult layoutResult,
    ContentFit staffLineFit,
    LyricFontMetrics lyricFontMetrics,
    OutputScale scale,
    HitTarget.@Nullable Lyric editedLyric,
    EditingMarks editingMarks
) {

    /** Whether a line shows its marks that serve editing only, such as those of a line start. */
    public enum EditingMarks {

        SHOWN,

        /** What goes on paper. */
        HIDDEN
    }

    public Line line() {
        return highlights.line();
    }

    public Song getSong() {
        return line().getSong();
    }

    /**
     * @return the element whose syllable of the drawn script the open lyric editor holds, or
     *     {@code null} when no editor is open or it holds a syllable of another script
     */
    @Nullable StaffElement editedLyricElement() {
        if (editedLyric == null || editedLyric.script() != layoutResult.script()) {
            return null;
        }

        return editedLyric.element();
    }

    /** The zero of Y is then the middle staff line. The caller restores the transform. */
    void translateToLayoutSpace(Graphics2D g2) {
        g2.translate(0, middleLine.ySs());
    }

    double layoutYToComponentYSs(double layoutYSs) {
        return middleLine.toComponentYSs(layoutYSs);
    }

    double staffPositionToComponentYSs(StaffPosition position) {
        return middleLine.toComponentYSs(position);
    }
}
