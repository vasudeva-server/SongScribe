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

import java.util.ArrayList;
import java.util.List;

import songscribe.dom.Line;
import songscribe.dom.NoteOffsetLimits;
import songscribe.dom.Script;
import songscribe.dom.Song;
import songscribe.font.FontKey;

/**
 * The limits that the view applies when it lays the lines of a song out as the song opens, with Latin
 * lyrics in the song's lyrics font.
 */
public final class OpeningNoteOffsetLimits implements NoteOffsetLimits {

    // MusicXmlUnits.ssAsTenths rounds an offset by half a thousandth of a staff space at most.
    private static final double ROUNDING_SLACK_SS = 0.001;

    @Override
    public List<LimitedOffset> limitedOffsets(Song song) {
        var lines = song.getLines();

        // Only a moved note can be limited, so a song with none needs no layout.
        if (lines.stream().noneMatch(OpeningNoteOffsetLimits::holdsMovedElement)) {
            return List.of();
        }

        var lyricsFont = song.getFonts().getFont(FontKey.LYRICS);
        var engine = new LayoutEngine(new LyricMeasurement(LyricFontMetrics.forFont(lyricsFont), Script.LATIN));
        var limitedOffsets = new ArrayList<LimitedOffset>();
        var enteringMark = LyricLayoutBuilder.EnteringMark.NONE;

        for (var line : lines) {
            var nudgedLine = engine.horizontalNudges(line, enteringMark);
            nudgedLine.nudges().limitedOffsets().stream()
                .filter(OpeningNoteOffsetLimits::exceedsRounding)
                .forEach(limitedOffsets::add);
            enteringMark = nudgedLine.lyricMarkIntoNextLine();
        }

        return limitedOffsets;
    }

    private static boolean holdsMovedElement(Line line) {
        return line.getElements().stream().anyMatch(element -> element.getUserXOffset().value() != 0);
    }

    private static boolean exceedsRounding(LimitedOffset limited) {
        var storedOffsetSs = limited.note().element().getUserXOffset().value();

        return Math.abs(limited.offset().value() - storedOffsetSs) > ROUNDING_SLACK_SS;
    }
}
