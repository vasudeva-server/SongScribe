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

package songscribe.layout;

import java.util.Map;

import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.font.DocumentFonts;

import static songscribe.dom.SongFactory.setLineWidth;

/**
 * Lays out and measures lines of songs in the default document fonts, with Latin lyrics. Every method
 * changes the line width of the song.
 */
public final class LineLayouts {

    /** Wide enough that a line of a few notes fits at natural spacing. */
    static final double STAFF_RIGHT_MARGIN_SS = 60.0;

    private static final double NARROWEST_LINE_WIDTH_SS = 1.0;
    private static final double WIDEST_LINE_WIDTH_SS = 100.0;

    /** Far narrower than any accidental, so the narrowest fitting width leaves no room for one. */
    private static final double LINE_WIDTH_STEP_SS = 0.1;

    public static final LyricMeasurement LYRIC_MEASUREMENT = new LyricMeasurement(
        LyricRenderMetrics.forFont(DocumentFonts.defaultFonts().getLyricsFont()), Script.LATIN);

    private LineLayouts() {}

    /**
     * Leaves the song of {@code line} with the narrowest line width at which {@code line}, as it
     * stands, fits, so that an accidental or a wider key signature makes it too full.
     */
    public static void narrowToFit(Line line) {
        var song = line.getSong();

        for (var lineWidthSs = NARROWEST_LINE_WIDTH_SS;lineWidthSs <= WIDEST_LINE_WIDTH_SS;
             lineWidthSs += LINE_WIDTH_STEP_SS) {
            setLineWidth(song, lineWidthSs);

            if (InsertionSpacingCalculator.fitsInPlace(line, Map.of(), LYRIC_MEASUREMENT)) {
                return;
            }
        }

        throw new AssertionError("the line fits at no width in the sweep");
    }

    /** Lays out {@code line} as a line that no word continues onto, at {@link #STAFF_RIGHT_MARGIN_SS}. */
    static LayoutResult layOut(Line line) {
        return layOut(line, LyricLayoutBuilder.EnteringMark.NONE);
    }

    /** Lays out {@code line} at {@link #STAFF_RIGHT_MARGIN_SS}. */
    static LayoutResult layOut(Line line, LyricLayoutBuilder.EnteringMark enteringMark) {
        setLineWidth(line.getSong(), STAFF_RIGHT_MARGIN_SS);

        return new LayoutEngine(LYRIC_MEASUREMENT).layout(line, enteringMark);
    }
}
