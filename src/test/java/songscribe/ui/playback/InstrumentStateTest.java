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
package songscribe.ui.playback;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.midi.MidiProgram;
import songscribe.ui.playback.MidiController.Instrument;
import songscribe.ui.playback.MidiController.InstrumentState;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link InstrumentState.Loaded#has}: true for the programs of the loaded instruments only.
 */
class InstrumentStateTest extends UnitTest {

    private static final MidiProgram HARP = new MidiProgram(46);
    private static final MidiProgram PIANO = new MidiProgram(0);
    private static final MidiProgram SITAR = new MidiProgram(104);

    private static final MidiProgram NOT_LOADED = new MidiProgram(60);

    private static final InstrumentState.Loaded LOADED = new InstrumentState.Loaded(List.of(
        new Instrument("Harp", HARP),
        new Instrument("Piano", PIANO),
        new Instrument("Sitar", SITAR)
    ));

    @ParameterizedTest
    @MethodSource("loadedPrograms")
    void testHasTheProgramOfEachLoadedInstrument(MidiProgram program) {
        assertThat(LOADED.has(program)).isTrue();
    }

    private static Stream<MidiProgram> loadedPrograms() {
        return LOADED.instruments().stream().map(Instrument::program);
    }

    @Test
    void testHasNoProgramThatNoLoadedInstrumentHas() {
        assertThat(LOADED.has(NOT_LOADED)).isFalse();
    }
}
