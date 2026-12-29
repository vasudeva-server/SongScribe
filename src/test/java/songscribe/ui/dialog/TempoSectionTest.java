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
package songscribe.ui.dialog;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.binding.Bindings;
import songscribe.dom.BeatUnit;
import songscribe.dom.BeatsPerMinute;
import songscribe.dom.Tempo;
import songscribe.dom.TempoMarking;
import songscribe.ui.component.MainFrame;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class TempoSectionTest extends UnitTest {

    private static final String DESCRIPTION = "Poco a poco accelerando";
    private static final int BPM = 100;

    // Not the default tempo's beat, so that controls left untouched cannot answer with it.
    private static final BeatUnit BEAT = BeatUnit.QUAVER;

    private TempoSection tempoSection() {
        var prompt = new OtherValuePrompt("title", "label", text -> text);

        var descriptions = new OtherValueComboBox.Choices(List.of("Andante", "Allegro"), prompt);

        return new TempoSection(mock(MainFrame.class), messageCenter, descriptions, new Bindings());
    }

    private static Tempo metronome(String description) {
        return new Tempo(BEAT, new BeatsPerMinute(BPM), new TempoMarking.Metronome(description));
    }

    private static Tempo textOnly(String description) {
        return new Tempo(BEAT, new BeatsPerMinute(BPM), new TempoMarking.TextOnly(description));
    }

    private static Stream<Tempo> roundTripTempos() {
        return Stream.of(textOnly(DESCRIPTION), metronome(DESCRIPTION), metronome(""));
    }

    @ParameterizedTest
    @MethodSource("roundTripTempos")
    void testControlsGiveBackTheTempoTheyWereGiven(Tempo tempo) {
        var tempoSection = tempoSection();

        tempoSection.setTempo(tempo);

        assertThat(tempoSection.getTempo()).isEqualTo(tempo);
    }
}
