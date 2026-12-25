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

import java.awt.Dimension;
import java.awt.Font;
import java.awt.Graphics2D;
import java.awt.geom.Point2D;
import java.util.function.DoubleSupplier;

import songscribe.Strings;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.dom.ViewPx;
import songscribe.font.TextMeasurement;
import songscribe.ui.component.ScoreView;
import songscribe.ui.renderer.ScoreColors;
import songscribe.util.GraphicsState;

/**
 * Component that renders translated lyrics with header.
 */
public class TranslationComponent extends ScoreComponent {

    private static final Ss TRANSLATION_TOP_MARGIN_SS = new Ss(2.0);

    private static final float HEADER_GAP_FONT_SIZE_DIVISOR = 4f;

    private final DoubleSupplier blockLeftViewPx;

    public TranslationComponent(ScoreView scoreView, DoubleSupplier blockLeftViewPx) {
        super(scoreView);
        this.blockLeftViewPx = blockLeftViewPx;
    }

    /** Recomputed per layout so it tracks the current zoom. */
    private int marginTopViewPx() {
        return toViewPx(TRANSLATION_TOP_MARGIN_SS).positionPx();
    }

    public double getTextWidthViewPx() {
        var song = getSong();

        if (!song.hasTranslation()) {
            return 0;
        }

        var lyricsFont = toViewFont(getFont());

        return Math.max(
            TextMeasurement.widestLineAdvance(headerFont(lyricsFont), headerText(song)),
            TextMeasurement.widestLineAdvance(lyricsFont, song.getTranslatedLyrics()));
    }

    @Override
    protected void render(Graphics2D g2) {
        var song = getSong();

        if (!song.hasTranslation()) {
            return;
        }

        var translation = song.getTranslatedLyrics();

        try (var _ = GraphicsState.save(g2)) {
            var lyricsFont = toViewFont(getFont());

            var headerFont = headerFont(lyricsFont);
            g2.setFont(headerFont);
            g2.setColor(ScoreColors.ELEMENT_COLOR);

            var headerText = headerText(song);
            var headerMetrics = TextMeasurement.fontMetrics(headerFont);

            var xViewPx = (float) blockLeftViewPx.getAsDouble();
            var yViewPx = (float) (marginTopViewPx() + headerMetrics.getAscent());

            g2.drawString(headerText, xViewPx, yViewPx);
            yViewPx += headerMetrics.getHeight();
            yViewPx += headerGapViewPx(lyricsFont);

            g2.setFont(lyricsFont);

            drawTextLines(translation, new Point2D.Float(xViewPx, yViewPx), g2);
        }
    }

    @Override
    public Dimension getPreferredSize() {
        var song = getSong();

        if (!song.hasTranslation()) {
            return new Dimension(0, 0);
        }

        var translation = song.getTranslatedLyrics();

        var lyricsFont = toViewFont(getFont());

        var headerMetrics = TextMeasurement.fontMetrics(headerFont(lyricsFont));
        var heightViewPx = (float) marginTopViewPx() + headerMetrics.getHeight();
        heightViewPx += headerGapViewPx(lyricsFont);
        heightViewPx += textLinesHeightViewPx(translation, lyricsFont);

        return new Dimension(
            toViewPx(song.getLineWidthSs()).sizePx(),
            new ViewPx(heightViewPx).sizePx());
    }

    private static Font headerFont(Font lyricsFont) {
        return lyricsFont.deriveFont(Font.BOLD, lyricsFont.getSize2D());
    }

    private static String headerText(Song song) {
        return Strings.get(song.getMetadata().attribution().unofficialTranslation()
            ? Strings.TRANSLATION_HEADER_UNOFFICIAL
            : Strings.TRANSLATION_HEADER_OFFICIAL);
    }

    private static float headerGapViewPx(Font lyricsFont) {
        return lyricsFont.getSize2D() / HEADER_GAP_FONT_SIZE_DIVISOR;
    }
}
