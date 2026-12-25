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
import java.util.stream.Stream;

import songscribe.dom.Beam;
import songscribe.dom.Line;
import songscribe.dom.NoteOffsetLimits;
import songscribe.dom.Script;
import songscribe.dom.Ss;

/**
 * The limits of {@link HorizontalNudges}, as the view lays a line out when its song opens: with
 * Latin lyrics, in the song's lyrics font.
 */
public final class OpeningNoteOffsetLimits implements NoteOffsetLimits {

    // A limit no larger than this is not given. A file stores an offset rounded (MusicXmlUnits.ssAsTenths
    // rounds to a hundredth of a tenth, half a thousandth of a staff space at most), so an offset that a
    // save wrote at the gap can read back a hair inside it, and giving that limit would change the song
    // again each time the file opens.
    private static final double ROUNDING_SLACK_SS = 0.001;

    @Override
    public List<LimitedOffset> limitedOffsets(Line line) {
        if (!hasNudgedLinkedNote(line)) {
            return List.of();
        }

        var lyricsFont = line.getSong().getFonts().getLyricsFont();
        var nudges = new LayoutEngine(new LyricMeasurement(LyricFontMetrics.forFont(lyricsFont), Script.LATIN))
            .horizontalNudges(line);
        var limited = new ArrayList<LimitedOffset>();

        for (var element : line.getElements()) {
            var limitedNudgeSs = nudges.limitedNudgeSs(element);

            if (Math.abs(limitedNudgeSs - element.getUserXOffset().value()) > ROUNDING_SLACK_SS) {
                limited.add(new LimitedOffset(element, new Ss(limitedNudgeSs), nudges.limitCause(element)));
            }
        }

        return limited;
    }

    /** Only a nudged beam member or tied note can be limited, so a line with none needs no layout. */
    private static boolean hasNudgedLinkedNote(Line line) {
        var beamed = line.spanRegistry().findSpans(Beam.class).stream()
            .flatMap(beam -> beam.members().stream())
            .map(Beam.Member::note);
        var tied = line.ownedTies().stream()
            .flatMap(placement -> Stream.of(placement.tie().anchor(), placement.tie().end()));

        return Stream.concat(beamed, tied).anyMatch(note -> note.getUserXOffset().value() != 0);
    }
}
