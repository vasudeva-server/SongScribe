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
import songscribe.dom.ChangeHeading;
import songscribe.dom.EditRelay;
import songscribe.dom.ReportedChange;
import songscribe.dom.Tuplet;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.element;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.threeNoteTuplet;

/**
 * A tuplet whose {@code <time-modification>} states no {@code <normal-type>} is read as its
 * ratio alone: the tuplet is kept, and the normal time the reader derives for it is reported.
 */
class MusicXmlTupletReadTest extends UnitTest {

    private static final int FIRST_LINE_INDEX = 0;

    @Test
    void testATupletWhoseTimeModificationStatesNoNormalTypeIsRead() throws Exception {
        var unstatedNormalTime = element(MusicXmlRoundTripSupport.TIME_MOD,
            element(MusicXmlRoundTripSupport.ACTUAL_NOTES, MusicXmlRoundTripSupport.TRIPLET_ACTUAL_NOTES)
                + element(MusicXmlRoundTripSupport.NORMAL_NOTES, MusicXmlRoundTripSupport.TRIPLET_NORMAL_NOTES));
        var result = parseResult(scoreWithMeasureBody(threeNoteTuplet(unstatedNormalTime)));

        assertThat(EditRelay.open(result).getLine(FIRST_LINE_INDEX).spanRegistry().getSpans())
            .singleElement()
            .isInstanceOf(Tuplet.class);
        assertThat(result.report().changes())
            .extracting(ReportedChange::heading)
            .containsExactly(ChangeHeading.TUPLETS_UPDATED);
    }
}
