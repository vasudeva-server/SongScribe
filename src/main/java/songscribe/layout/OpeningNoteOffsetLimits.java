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

import java.util.List;

import songscribe.dom.Line;
import songscribe.dom.NoteOffsetLimits;
import songscribe.dom.Script;

/**
 * The limits that the view applies when it lays a line out as its song opens, with Latin lyrics in
 * the song's lyrics font.
 */
public final class OpeningNoteOffsetLimits implements NoteOffsetLimits {

    // MusicXmlUnits.ssAsTenths rounds an offset by half a thousandth of a staff space at most.
    private static final double ROUNDING_SLACK_SS = 0.001;

    @Override
    public List<LimitedOffset> limitedOffsets(Line line) {
        // Only a moved beam member or tied note can be limited, so a line with none needs no layout.
        if (!HorizontalNudges.hasNudgedJoinedNote(line)) {
            return List.of();
        }

        var lyricsFont = line.getSong().getFonts().getLyricsFont();
        var nudges = new LayoutEngine(new LyricMeasurement(LyricFontMetrics.forFont(lyricsFont), Script.LATIN))
            .horizontalNudges(line);

        return nudges.limitedOffsets().stream().filter(OpeningNoteOffsetLimits::exceedsRounding).toList();
    }

    private static boolean exceedsRounding(LimitedOffset limited) {
        var storedOffsetSs = limited.note().getUserXOffset().value();

        return Math.abs(limited.offset().value() - storedOffsetSs) > ROUNDING_SLACK_SS;
    }
}
