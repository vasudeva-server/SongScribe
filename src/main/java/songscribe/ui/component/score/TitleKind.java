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

import java.awt.Font;
import java.util.function.Function;

import songscribe.dom.LineBudget;
import songscribe.dom.Song;
import songscribe.dom.SongSubtitle;
import songscribe.dom.SongTitle;
import songscribe.dom.Ss;
import songscribe.dom.TextRule;
import songscribe.font.FontKey;
import songscribe.layout.MeasuredText;
import songscribe.layout.ScoreTextBlock;
import songscribe.ui.FlatLafKey;
import songscribe.ui.dialog.SongSettingsDialog;

/**
 * The two title-style text blocks above the staves. The lines of a text past the most that its
 * kind draws are left out, and the text is not shrunk.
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

    SongSettingsDialog.Section editorSection() {
        return editorSection;
    }

    /** @return a block of size zero when the song has no text of this kind */
    ScoreTextBlock block(Song song) {
        return block(songText.apply(song), song.getFonts().getFont(fontKey), song.getLineWidthSs());
    }

    /**
     * @param font sized in document pixels
     * @return a block of size zero when {@code text} has no
     *     {@linkplain TextRule#hasVisibleText visible text}
     */
    ScoreTextBlock block(String text, Font font, Ss wrapWidth) {
        return new ScoreTextBlock(
            wrapped(text, font, wrapWidth), new Ss(0), ScoreTextBlock.Centering.WHOLE_WIDTH);
    }

    /**
     * @param font sized in document pixels
     */
    public MeasuredText wrapped(String text, Font font, Ss wrapWidth) {
        return MeasuredText.wrapped(
            new MeasuredText.Wrapping(text, font, wrapWidth, lineBudget, firstBaseline()));
    }

    private MeasuredText.FirstBaseline firstBaseline() {
        return switch (this) {
            // The top of the title is the top margin of the page, and the space that a font has
            // above its capitals would make the margin larger.
            case TITLE -> new MeasuredText.FirstBaseline.InkAtTop();
            case SUBTITLE ->
                new MeasuredText.FirstBaseline.BelowGap(new Ss(FlatLafKey.SCORE_SUBTITLE_GAP.get()));
        };
    }
}
