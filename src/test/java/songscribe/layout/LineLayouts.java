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

import songscribe.dom.Line;
import songscribe.dom.Script;
import songscribe.font.DocumentFonts;

import static songscribe.dom.SongFactory.setLineWidth;

/**
 * Lays out lines of songs in the default document fonts, with Latin lyrics. Each song has a line
 * width of {@link #STAFF_RIGHT_MARGIN_SS} afterwards.
 */
public final class LineLayouts {

    /** Wide enough that a line of a few notes fits at natural spacing. */
    static final double STAFF_RIGHT_MARGIN_SS = 60.0;

    public static final LyricMeasurement LYRIC_MEASUREMENT = new LyricMeasurement(
        LyricRenderMetrics.forFont(DocumentFonts.defaultFonts().getLyricsFont()), Script.LATIN);

    private LineLayouts() {}

    /** Lays out {@code line} as a line that no word continues onto. */
    static LayoutResult layOut(Line line) {
        return layOut(line, LyricLayoutBuilder.EnteringMark.NONE);
    }

    static LayoutResult layOut(Line line, LyricLayoutBuilder.EnteringMark enteringMark) {
        setLineWidth(line.getSong(), STAFF_RIGHT_MARGIN_SS);

        return new LayoutEngine(LYRIC_MEASUREMENT).layout(line, enteringMark);
    }
}
