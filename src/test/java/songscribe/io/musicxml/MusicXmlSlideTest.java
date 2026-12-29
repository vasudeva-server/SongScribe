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

package songscribe.io.musicxml;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;

import songscribe.UnitTest;
import songscribe.dom.EditRelay;
import songscribe.dom.ElementWrite;
import songscribe.dom.NoteElement;
import songscribe.dom.Slide;
import songscribe.dom.SongFactory;
import songscribe.engraving.StaffPosition;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.StaffElementFactory.crotchet;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.writeToString;

/**
 * A slide belongs to the note it leaves from, so two in a row, where the middle note both ends one
 * and starts the next, survive a write and a read.
 */
class MusicXmlSlideTest extends UnitTest {

    private static final int FIRST_NOTE = 0;
    private static final int MIDDLE_NOTE = 1;
    private static final int LAST_NOTE = 2;

    @ParameterizedTest
    @EnumSource(Slide.class)
    void testSlidesSurviveAWriteAndARead(Slide slide) throws Exception {
        var song = SongFactory.buildSong(line -> {
            for (var index = FIRST_NOTE; index <= LAST_NOTE; index++) {
                var note = crotchet();
                // A load removes a glissando between two notes of one pitch.
                ElementWrite.writeDetached(
                    note, new ElementWrite.SetStaffPosition(new StaffPosition(index)));

                if (index != LAST_NOTE) {
                    ElementWrite.writeDetached(note, new ElementWrite.SetSlide(slide));
                }

                line.append(note);
            }
        });

        var result = parseResult(writeToString(song));
        var line = EditRelay.open(result).getLine(0);

        assertThat(((NoteElement) line.getElement(FIRST_NOTE)).getSlide()).isEqualTo(slide);
        assertThat(((NoteElement) line.getElement(MIDDLE_NOTE)).getSlide()).isEqualTo(slide);
        assertThat(((NoteElement) line.getElement(LAST_NOTE)).getSlide()).isNull();
        assertThat(result.report().changes()).isEmpty();
    }
}
