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

package songscribe.ui.component.score;

import java.awt.FontMetrics;
import java.util.function.Function;

import songscribe.dom.LineBudget;
import songscribe.dom.Song;
import songscribe.dom.SongSubtitle;
import songscribe.dom.SongTitle;
import songscribe.dom.Ss;
import songscribe.font.FontKey;
import songscribe.font.InkBounds;
import songscribe.ui.FlatLafKey;
import songscribe.ui.ViewScale;
import songscribe.ui.dialog.SongSettingsDialog;

/**
 * The two title-style text blocks above the staves. Text that wraps past
 * {@link #maxRenderedLines()} is clipped, not shrunk.
 */
public enum TitleKind {

    /** Wraps to at most {@value SongTitle#MAX_LINES} lines. */
    TITLE(
        SongTitle.LINE_BUDGET,
        FontKey.TITLE,
        song -> song.getMetadata().numberedTitle(),
        SongSettingsDialog.Section.TITLE
    ),

    /**
     * Draws {@value SongSubtitle#MAX_LINES} line. A subtitle too wide for it is not
     * wrapped onto a second: the first line draws and the rest does not.
     */
    SUBTITLE(
        SongSubtitle.LINE_BUDGET,
        FontKey.SUBTITLE,
        song -> song.getMetadata().subtitle().text(),
        SongSettingsDialog.Section.SUBTITLE
    );

    private final LineBudget lineBudget;

    private final FontKey fontKey;

    private final Function<Song, String> songText;

    private final SongSettingsDialog.Section editorSection;

    TitleKind(
        LineBudget lineBudget,
        FontKey fontKey,
        Function<Song, String> songText,
        SongSettingsDialog.Section editorSection
    ) {
        this.lineBudget = lineBudget;
        this.fontKey = fontKey;
        this.songText = songText;
        this.editorSection = editorSection;
    }

    FontKey fontKey() {
        return fontKey;
    }

    int maxRenderedLines() {
        return lineBudget.lines();
    }

    /**
     * @return empty string for none
     */
    String songText(Song song) {
        return songText.apply(song);
    }

    SongSettingsDialog.Section editorSection() {
        return editorSection;
    }

    /**
     * The ink of a title starts at the top of its component, because that is the top margin of the
     * page: the space that a font has above its capitals would make the margin larger.
     *
     * @param firstLineInk in view pixels, as {@code metrics} is
     * @return the distance from the top of the component to the baseline of the first line
     */
    int firstBaselineViewPx(ViewScale scale, FontMetrics metrics, InkBounds firstLineInk) {
        return switch (this) {
            case TITLE -> (int) Math.ceil(firstLineInk.aboveBaseline());
            case SUBTITLE -> {
                var gapViewPx = scale.toViewPx(new Ss(FlatLafKey.SCORE_SUBTITLE_GAP.get())).positionPx();
                var ascentViewPx = metrics.getAscent();
                yield gapViewPx + ascentViewPx + firstLineInk.extraAbove(ascentViewPx);
            }
        };
    }
}
