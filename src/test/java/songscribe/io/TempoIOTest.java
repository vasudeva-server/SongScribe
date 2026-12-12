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
package songscribe.io;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.BeatUnit;
import songscribe.dom.Tempo;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The legacy reader maps the file's hide flag to {@link MetronomePrint#HIDDEN}; what the flag and
 * the description state is {@link MetronomePrintTest}'s.
 */
class TempoIOTest extends UnitTest {

    private static final int BPM = 100;
    private static final String DESCRIPTION = "Allegro";

    /**
     * @param tempo the tempo the closing tag answers
     * @param shown whether the reader says that it showed a hidden metronome
     */
    private record HiddenRead(Tempo tempo, boolean shown) {}

    /**
     * Feeds one complete v1.1 {@code <tempo>} element that asks to hide the mark, tag by tag,
     * the way the SAX handlers in {@link SongIO} and {@link StaffElementIO} do.
     *
     * @param description the value of the {@code tempodescription} tag, which may be empty
     */
    private static HiddenRead readHiddenTempo(String description) throws Exception {
        var reader = new TempoIO.TempoReader();
        reader.startElement11(TempoIO.XML_TEMPO);

        writeValue(reader, TempoIO.XML_VISIBLE_TEMPO, Integer.toString(BPM));
        writeValue(reader, TempoIO.XML_TEMPO_TYPE, BeatUnit.CROTCHET.name());
        writeValue(reader, TempoIO.XML_TEMPO_DESCRIPTION, description);
        writeValue(reader, TempoIO.XML_DONT_SHOW_TEMPO, "");

        var tempo = reader.endElement11(TempoIO.XML_TEMPO);
        assertThat(tempo).isNotNull();

        return new HiddenRead(tempo, reader.shownHiddenMetronome());
    }

    /** Feeds one child tag of the tempo element: open, characters, close. */
    private static void writeValue(TempoIO.TempoReader reader, String tag, String value) throws Exception {
        reader.startElement11(tag);
        reader.characters(value.toCharArray(), 0, value.length());
        reader.endElement11(tag);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hiddenTempoCases")
    void testHidingTheMarkKeepsTheBeatAndTheSpeedAndTheReaderSaysWhetherItShowedTheMetronome(
        HiddenTempoCase testCase
    ) throws Exception {
        var read = readHiddenTempo(testCase.description());

        assertThat(read.shown()).isEqualTo(testCase.expectedShown());
        assertThat(read.tempo().beatsPerMinute().value()).isEqualTo(BPM);
        assertThat(read.tempo().beat()).isEqualTo(BeatUnit.CROTCHET);
    }

    /**
     * @param name          the case, as the test's display name
     * @param description   the description the file states
     * @param expectedShown whether the reader showed the metronome
     */
    private record HiddenTempoCase(String name, String description, boolean expectedShown) {

        @Override
        public String toString() {
            return name;
        }
    }

    static Stream<HiddenTempoCase> hiddenTempoCases() {
        return Stream.of(
            new HiddenTempoCase("a hidden tempo with no description", "", true),
            new HiddenTempoCase("a hidden tempo with a description", DESCRIPTION, false));
    }
}
