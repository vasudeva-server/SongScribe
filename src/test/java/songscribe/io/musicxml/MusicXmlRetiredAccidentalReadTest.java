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

import org.junit.jupiter.api.Test;

import songscribe.UnitTest;
import songscribe.dom.Accidental;
import songscribe.dom.ChangeHeading;
import songscribe.dom.ChangeReason;
import songscribe.dom.NoteElement;
import songscribe.dom.ReportedChange;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * A file that holds an accidental that earlier SongScribe versions wrote reads as the accidental
 * that replaced it, and the load reports the conversion once.
 */
class MusicXmlRetiredAccidentalReadTest extends UnitTest {

    private static final int FIRST_LINE_INDEX = 0;
    private static final int FIRST_ELEMENT_INDEX = 0;
    private static final String ACCIDENTAL = "accidental";
    private static final String NATURAL_FLAT = "natural-flat";

    @Test
    void testARetiredAccidentalReadsAsItsReplacementAndIsReportedOnce() throws Exception {
        var note = element(ACCIDENTAL, NATURAL_FLAT);
        var result = parseResult(scoreWithMeasureBody(middleCEighth(note) + middleCEighth(note)));

        var firstNote = (NoteElement) result.song().getLine(FIRST_LINE_INDEX).getElement(FIRST_ELEMENT_INDEX);

        assertThat(firstNote.accidentalState().sounding()).isEqualTo(Accidental.FLAT);
        assertThat(result.report().changes()).containsExactly(new ReportedChange(
            ChangeHeading.ACCIDENTALS_CONVERTED, ChangeReason.General.ACCIDENTALS_CONVERTED, null));
    }
}
