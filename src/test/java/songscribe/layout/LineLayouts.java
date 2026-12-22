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

package songscribe.layout;

import java.util.function.Supplier;

import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.font.DocumentFonts;

import static songscribe.dom.SongFactory.atLineWidth;
import static songscribe.dom.SongFactory.lineWidths;

/**
 * Lays out and measures lines of songs in the default document fonts, with Latin lyrics, at the line
 * width that the song of the line has.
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
     * The song that {@code build} answers at the narrowest line width at which its line
     * {@code lineIndex}, as it stands, fits, so that an accidental or a wider key signature makes it
     * too full. {@code build} runs once for each width tried.
     */
    public static Song narrowestSongToFit(Supplier<Song> build, int lineIndex) {
        return narrowestSongToFit(build, lineIndex, LYRIC_MEASUREMENT);
    }

    /** As {@link #narrowestSongToFit(Supplier, int)}, with the lyrics measured by {@code lyricMeasurement}. */
    public static Song narrowestSongToFit(Supplier<Song> build, int lineIndex, LyricMeasurement lyricMeasurement) {
        var lineWidths = lineWidths(NARROWEST_LINE_WIDTH_SS, WIDEST_LINE_WIDTH_SS, LINE_WIDTH_STEP_SS).iterator();

        while (lineWidths.hasNext()) {
            var song = atLineWidth(lineWidths.nextDouble(), build);

            if (LyricEditFitCalculator.lineFits(song.getLine(lineIndex), lyricMeasurement)) {
                return song;
            }
        }

        throw new AssertionError("the line fits at no width in the sweep");
    }

    /** Whether {@code line} fits, as the committed layout solves it. */
    static boolean committedLineFits(Line line) {
        var columns = new ElementColumnBuilder(LYRIC_MEASUREMENT).buildColumns(line);

        return !HorizontalSpacingCalculator.solveLine(columns, line).isInfeasible();
    }

    /** Lays out {@code line} as a line that no word continues onto. */
    static LayoutResult layOut(Line line) {
        return layOut(line, LyricLayoutBuilder.EnteringMark.NONE);
    }

    static LayoutResult layOut(Line line, LyricLayoutBuilder.EnteringMark enteringMark) {
        return new LayoutEngine(LYRIC_MEASUREMENT).layout(line, enteringMark);
    }
}
