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

package songscribe.io.musicxml;

import java.util.List;

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ElementLocation;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.ReportedChange;
import songscribe.dom.Song;
import songscribe.dom.Ss;
import songscribe.dom.Stem;
import songscribe.layout.LayoutEngine;
import songscribe.layout.LineLayouts;
import songscribe.layout.LyricLayoutBuilder;
import songscribe.layout.OpeningBeamOffsetLimits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SpanFactory.beamedSong;
import static songscribe.dom.StaffElementFactory.quaver;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * The load, through {@link OpeningBeamOffsetLimits}, of a document whose first beamed note carries a
 * horizontal offset: an offset that would carry it past the next note of its beam is replaced by
 * the offset that puts the note where layout draws it, and reported on the note, as
 * {@code SongLoad.run} promises; any other offset is kept and not reported.
 */
class BeamedNoteOffsetReadTest extends UnitTest {

    /** Columns that layout places at one X agree to well under a pixel. */
    private static final double TOLERANCE_SS = 1.0e-6;

    /** How many times the distance to the next note a crossing offset moves the first note. */
    private static final double CROSSING_FACTOR = 2.0;

    /** Small enough that the nudged note stays more than the minimum gap from the next. */
    private static final double SMALL_NUDGE_SS = 0.25;

    private static final int LINE = 0;

    private static final int FIRST_NOTE = 0;

    private static final int SECOND_NOTE = 1;

    private static final int NOTE_COUNT = 3;

    @Test
    void testAnOffsetPastTheNextNoteBecomesTheOffsetAtWhichTheNoteIsDrawnAndIsReportedOnTheNote() throws Exception {
        var spacedXSs = memberXSs(beamedEighthsWithFirstNudged(0).getLine(LINE));
        var nudgeSs = CROSSING_FACTOR * (spacedXSs.get(SECOND_NOTE) - spacedXSs.get(FIRST_NOTE));
        var nudged = beamedEighthsWithFirstNudged(nudgeSs);
        var drawnXSs = memberXSs(nudged.getLine(LINE)).get(FIRST_NOTE);

        var loaded = parseResult(writeToString(nudged));
        var line = loaded.song().getLine(LINE);
        var storedSs = line.getElement(FIRST_NOTE).getUserXOffset().value();

        assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.NOTE_POSITIONS_CHANGED,
            ChangeReason.General.BEAMED_NOTE_TOO_CLOSE,
            new ElementLocation(LINE, FIRST_NOTE)));
        assertThat(drawnXSs).as("the file's offset is limited when drawn").isLessThan(spacedXSs.getFirst() + nudgeSs);
        assertThat(spacedXSs.getFirst() + storedSs)
            .as("the stored offset puts the note where the file's offset was drawn")
            .isCloseTo(drawnXSs, within(TOLERANCE_SS));
        assertThat(memberXSs(line).get(FIRST_NOTE))
            .as("the loaded note is drawn there")
            .isCloseTo(drawnXSs, within(TOLERANCE_SS));
    }

    @Test
    void testAnOffsetThatKeepsTheMinimumGapIsKeptAndNotReported() throws Exception {
        var loaded = parseResult(writeToString(beamedEighthsWithFirstNudged(SMALL_NUDGE_SS)));

        assertThat(loaded.report().changes()).isEmpty();
        assertThat(loaded.song().getLine(LINE).getElement(FIRST_NOTE).getUserXOffset().value())
            .isEqualTo(SMALL_NUDGE_SS);
    }

    /** One line of three eighth notes on the middle line, under one beam. */
    private static Song beamedEighthsWithFirstNudged(double nudgeSs) {
        var notes = List.of(quaver(0, Stem.AUTO), quaver(0, Stem.AUTO), quaver(0, Stem.AUTO));
        ElementWrite.writeDetached(notes.getFirst(), new ElementWrite.SetUserXOffset(new Ss(nudgeSs)));

        return beamedSong(notes);
    }

    private static List<Double> memberXSs(Line line) {
        var layout = new LayoutEngine(LineLayouts.LYRIC_MEASUREMENT).layout(line, LyricLayoutBuilder.EnteringMark.NONE);

        return line.getElements().subList(0, NOTE_COUNT).stream().map(layout::getElementXSs).toList();
    }
}
