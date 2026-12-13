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

package songscribe.dom;

import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.SpanFactory.TRIPLET_NORMAL_NOTES;
import static songscribe.dom.SpanFactory.ratioOf;

/**
 * The text of the reasons that put values into it. The date reasons are read where the dates are
 * dropped: {@code MusicXmlDateReadTest}, {@code LegacyMusicDateTest} and {@code PersonDateCase}.
 */
class ChangeReasonTest extends UnitTest {

    @Test
    void testADerivedRatioNamesTheGradeFirstAndTheNormalNotesSecond() {
        var grade = TupletGrade.TRIPLET;
        var reason = new ChangeReason.RatioDerived(grade, ratioOf(TRIPLET_NORMAL_NOTES, NoteValue.QUARTER));

        assertThat(reason.text())
            .isEqualTo(Strings.get(Strings.REPORT_UPDATED_DETAIL, grade.number(), TRIPLET_NORMAL_NOTES));
    }
}
