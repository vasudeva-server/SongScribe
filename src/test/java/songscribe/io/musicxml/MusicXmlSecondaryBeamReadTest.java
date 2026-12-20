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
import songscribe.dom.Beam;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.io.XmlFixtures.closeTag;
import static songscribe.io.XmlFixtures.openTag;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.middleCEighth;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.parseResult;
import static songscribe.io.musicxml.MusicXmlRoundTripSupport.scoreWithMeasureBody;

/**
 * Only the primary beam of a note bounds a beam span: a secondary beam level, which beams a
 * shorter note value within the span, neither opens, closes nor drops one.
 */
class MusicXmlSecondaryBeamReadTest extends UnitTest {

    private static final int FIRST_LINE_INDEX = 0;
    private static final String PRIMARY_LEVEL = "1";
    private static final String SECONDARY_LEVEL = "2";

    @Test
    void testASecondaryBeamLevelDoesNotBoundTheBeamSpan() throws Exception {
        var result = parseResult(scoreWithMeasureBody(
            middleCEighth(beam(PRIMARY_LEVEL, MusicXmlRoundTripSupport.BEAM_BEGIN), beam(SECONDARY_LEVEL, MusicXmlRoundTripSupport.BEAM_BEGIN))
                + middleCEighth(beam(PRIMARY_LEVEL, MusicXmlRoundTripSupport.BEAM_END), beam(SECONDARY_LEVEL, MusicXmlRoundTripSupport.BEAM_END))
                + middleCEighth(beam(SECONDARY_LEVEL, MusicXmlRoundTripSupport.BEAM_BEGIN))));

        assertThat(result.song().getLine(FIRST_LINE_INDEX).spanRegistry().getSpans())
            .singleElement()
            .isInstanceOf(Beam.class);
        assertThat(result.report().changes()).isEmpty();
    }

    private static String beam(String level, String beamValue) {
        return openTag(MusicXmlTags.BEAM, MusicXmlRoundTripSupport.ATTR_NUMBER, level)
            + beamValue + closeTag(MusicXmlTags.BEAM);
    }
}
