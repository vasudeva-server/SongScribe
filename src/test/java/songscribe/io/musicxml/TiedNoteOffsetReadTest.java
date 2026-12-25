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

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.ElementLocation;
import songscribe.dom.NoteElement;
import songscribe.dom.ReportedChange;
import songscribe.dom.Song;
import songscribe.layout.LayoutEngine;
import songscribe.layout.LayoutResult;
import songscribe.layout.LineLayouts;
import songscribe.layout.LyricLayoutBuilder;
import songscribe.layout.OpeningNoteOffsetLimits;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;
import static songscribe.dom.SongFactory.buildSong;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.dom.StaffElementFactory.movedSideways;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * The load, through {@link OpeningNoteOffsetLimits}, of a document in which a tied note carries a
 * horizontal offset: an offset that would leave the tie no room is replaced by the offset that puts the
 * note where layout draws it, and reported on the note; any other offset is kept and not reported.
 */
class TiedNoteOffsetReadTest extends UnitTest {

    /** Columns that layout places at one X agree to well under a pixel. */
    private static final double TOLERANCE_SS = 1.0e-6;

    /** Small enough that the tie keeps its room. */
    private static final double SMALL_NUDGE_SS = 0.25;

    /** Each note of a tie, whole or across a line break, with the way that leads toward its tie. */
    private enum TiedNote {
        ANCHOR(new ElementLocation(0, 0), 1),
        END(new ElementLocation(0, 1), -1),
        ANCHOR_BEFORE_A_LINE_BREAK(new ElementLocation(0, 0), 1),
        END_AFTER_A_LINE_BREAK(new ElementLocation(1, 0), -1);

        private final ElementLocation location;
        private final int signTowardTie;

        TiedNote(ElementLocation location, int signTowardTie) {
            this.location = location;
            this.signTowardTie = signTowardTie;
        }

        /** Two tied notes, with this one moved {@code distanceSs} toward the other. */
        Song songWithNoteMovedTowardTie(double distanceSs) {
            var anchor = crotchet();
            var end = crotchet();
            var movesAnchor = this == ANCHOR || this == ANCHOR_BEFORE_A_LINE_BREAK;
            movedSideways(movesAnchor ? anchor : end, signTowardTie * distanceSs);

            var song = switch (this) {
                case ANCHOR, END -> buildSong(line -> {
                    line.append(anchor);
                    line.append(end);
                });
                case ANCHOR_BEFORE_A_LINE_BREAK, END_AFTER_A_LINE_BREAK ->
                    buildSong(line -> line.append(anchor), line -> line.append(end));
            };
            song.withModification(() -> song.getLine(0).addTie(anchor));

            return song;
        }

        NoteElement in(Song song) {
            return song.getLine(location.lineIndex()).noteAt(location.elementIndex());
        }

        double drawnXSs(Song song) {
            return layOut(song).getElementXSs(in(song));
        }

        LayoutResult layOut(Song song) {
            return new LayoutEngine(LineLayouts.LYRIC_MEASUREMENT)
                .layout(song.getLine(location.lineIndex()), LyricLayoutBuilder.EnteringMark.NONE);
        }
    }

    @ParameterizedTest
    @EnumSource
    void testAnOffsetThatLeavesTheTieNoRoomBecomesTheOffsetAtWhichTheNoteIsDrawnAndIsReported(TiedNote tiedNote)
        throws Exception {
        var spacedXSs = tiedNote.drawnXSs(tiedNote.songWithNoteMovedTowardTie(0));
        var lineWidthSs = tiedNote.songWithNoteMovedTowardTie(0).getLineWidthSs().value();
        var nudged = tiedNote.songWithNoteMovedTowardTie(lineWidthSs);
        var drawnXSs = tiedNote.drawnXSs(nudged);

        var loaded = parseResult(writeToString(nudged));
        var loadedSong = loaded.song();

        assertThat(loaded.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.NOTE_POSITIONS_CHANGED, ChangeReason.General.TIED_NOTE_NO_ROOM, tiedNote.location));
        assertThat(tiedNote.layOut(nudged).tieLayouts()).as("the tie of the file is drawn").hasSize(1);
        assertThat(tiedNote.signTowardTie * (drawnXSs - spacedXSs))
            .as("the note moves toward the tie, and never the other way")
            .isGreaterThanOrEqualTo(-TOLERANCE_SS)
            .isLessThan(lineWidthSs);
        assertThat(spacedXSs + tiedNote.in(loadedSong).getUserXOffset().value())
            .as("the stored offset puts the note where the file's offset was drawn")
            .isCloseTo(drawnXSs, within(TOLERANCE_SS));
        assertThat(tiedNote.drawnXSs(loadedSong))
            .as("the loaded note is drawn there")
            .isCloseTo(drawnXSs, within(TOLERANCE_SS));
        assertThat(parseResult(writeToString(loadedSong)).report().changes())
            .as("saving and opening again changes nothing more")
            .isEmpty();
    }

    @ParameterizedTest
    @EnumSource
    void testAnOffsetThatLeavesTheTieItsRoomIsKeptAndNotReported(TiedNote tiedNote) throws Exception {
        var nudged = tiedNote.songWithNoteMovedTowardTie(SMALL_NUDGE_SS);
        var storedSs = tiedNote.in(nudged).getUserXOffset().value();

        var loaded = parseResult(writeToString(nudged));

        assertThat(loaded.report().changes()).isEmpty();
        assertThat(tiedNote.in(loaded.song()).getUserXOffset().value()).isEqualTo(storedSs);
    }
}
