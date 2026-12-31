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
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Line2D;

import songscribe.dom.Ss;
import songscribe.layout.LineStartMarkLayout;
import songscribe.layout.LyricBoxLayout;
import songscribe.util.GraphicsState;

/**
 * Renders per-element lyric syllable text beneath the staff, and the "?" of a missing syllable
 * exactly where a syllable of its width would stand.
 * <p>
 * A syllable is drawn on the same baseline on which the inline lyric editor shows it.
 */
public final class LyricTextRenderer {

    private LyricTextRenderer() {
    }

    public static void render(LineInvariants invariants, ElementFrame.InLine frame, Graphics2D g2) {
        var element = frame.element(invariants);

        // While the editor is open, the overlay is the sole representation of the box.
        if (invariants.editedLyricElement() == element) {
            return;
        }

        var layoutResult = invariants.layoutResult();
        var lineStartMark = layoutResult.getLineStartMark(element);

        if (lineStartMark != null) {
            drawLineStartMark(g2, lineStartMark);
        }

        var syllable = layoutResult.getLyricBox(element);
        var placeholder = layoutResult.getLyricPlaceholder(element);
        var lyricFontMetrics = invariants.lyricFontMetrics();
        LyricBoxLayout box;
        Font font;
        Color color;

        if (syllable != null) {
            box = syllable;
            font = lyricFontMetrics.lyricsFont();
            color = invariants.highlights().getLyricColor(frame.elementIndex(), layoutResult.script());
        } else if (placeholder != null) {
            box = placeholder;
            font = lyricFontMetrics.placeholderFont();
            color = ScoreColors.getLintColor();
        } else {
            return;
        }

        var viewScale = invariants.viewScale();
        var viewPxPerSs = viewScale.viewPxPerSs();
        var yViewPx = viewScale.toViewPx(new Ss(layoutResult.lyricBaselineYSsInLine())).positionPx();

        try (var _ = GraphicsState.save(g2)) {
            // Strip the staff-space → pixel transform (which also carries the current
            // zoom factor) so this renderer goes through the same rasterization path
            // JTextField uses: a font drawn at integer logical-pixel coordinates rather
            // than through an arbitrary affine scale. Drawing through the SS scale instead
            // takes a different float-ascent rounding path that shifts the baseline by up to
            // one device pixel relative to the editor.
            // Since the transform's zoom is stripped along with it, re-derive the font at
            // the current zoom so glyph size still tracks zoom like everything else drawn
            // inside the transform.
            g2.scale(1.0 / viewPxPerSs, 1.0 / viewPxPerSs);
            g2.setFont(viewScale.toViewFont(font));
            g2.setColor(color);
            g2.drawString(box.text(), viewScale.toViewPx(new Ss(box.xSs())).positionPx(), yViewPx);
        }
    }

    /** @param g2 its transform maps the staff-space coordinates of {@code mark} */
    public static void drawLineStartMark(Graphics2D g2, LineStartMarkLayout mark) {
        try (var _ = GraphicsState.save(g2)) {
            g2.setColor(ScoreColors.getLineStartMarkColor());
            RoundStrokes.drawRoundedLine(
                g2,
                new Line2D.Double(mark.centerXSs(), mark.topYSs(), mark.centerXSs(), mark.bottomYSs()),
                LineStartMarkLayout.THICKNESS_SS);
        }
    }
}
