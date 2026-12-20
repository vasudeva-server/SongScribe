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

import java.nio.charset.StandardCharsets;
import java.util.stream.Stream;

import org.audiveris.proxymusic.PartGroup;
import org.audiveris.proxymusic.PartList;
import org.audiveris.proxymusic.PartName;
import org.audiveris.proxymusic.ScorePart;
import org.audiveris.proxymusic.ScorePartwise;
import org.audiveris.proxymusic.StartStop;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The exact text of a written file, which a round trip cannot show: the reader accepts any
 * whitespace, and the files already saved are written this way.
 */
class MusicXmlOutputFormatTest extends UnitTest {

    private static final String PART_ID = "P1";

    private static final String PART_NAME = "Voice";

    private record FormatCase(String name, ScorePartwise score, String expected) {

        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<FormatCase> formatCases() {
        return Stream.of(
            new FormatCase("a declaration, a two-space indent and a last line separator", scoreWithOnePart(), """
                <?xml version="1.0" encoding="UTF-8"?>
                <score-partwise>
                  <part-list>
                    <score-part id="P1">
                      <part-name>Voice</part-name>
                    </score-part>
                  </part-list>
                </score-partwise>
                """),
            new FormatCase("an element with no content as one tag", new ScorePartwise(), """
                <?xml version="1.0" encoding="UTF-8"?>
                <score-partwise/>
                """),
            new FormatCase("an element whose text is empty as one tag", scoreWithOnePartNamed(""), """
                <?xml version="1.0" encoding="UTF-8"?>
                <score-partwise>
                  <part-list>
                    <score-part id="P1">
                      <part-name/>
                    </score-part>
                  </part-list>
                </score-partwise>
                """),
            new FormatCase("a nested element with an attribute and no content as one indented tag",
                scoreWithAnEmptyPartGroup(), """
                <?xml version="1.0" encoding="UTF-8"?>
                <score-partwise>
                  <part-list>
                    <part-group type="start"/>
                  </part-list>
                </score-partwise>
                """));
    }

    @ParameterizedTest
    @MethodSource("formatCases")
    void testAScoreIsWrittenAsTheBytesOfTheFilesAlreadySaved(FormatCase formatCase) {
        var written = new String(MusicXmlSerializer.marshal(formatCase.score()), StandardCharsets.UTF_8);

        assertThat(written).isEqualTo(formatCase.expected());
    }

    private static ScorePartwise scoreWithAnEmptyPartGroup() {
        var partGroup = new PartGroup();
        partGroup.setType(StartStop.START);

        var partList = new PartList();
        partList.getPartGroupOrScorePart().add(partGroup);

        var score = new ScorePartwise();
        score.setPartList(partList);

        return score;
    }

    private static ScorePartwise scoreWithOnePart() {
        return scoreWithOnePartNamed(PART_NAME);
    }

    private static ScorePartwise scoreWithOnePartNamed(String name) {
        var partName = new PartName();
        partName.setValue(name);

        var scorePart = new ScorePart();
        scorePart.setId(PART_ID);
        scorePart.setPartName(partName);

        var partList = new PartList();
        partList.getPartGroupOrScorePart().add(scorePart);

        var score = new ScorePartwise();
        score.setPartList(partList);

        return score;
    }
}
