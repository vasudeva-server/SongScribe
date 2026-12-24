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
import java.util.stream.IntStream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.midi.MidiProgram;
import songscribe.ui.playback.MidiController.Instrument;
import songscribe.ui.playback.MidiController.InstrumentState;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * {@link InstrumentState.Loaded#programFor}: the result is always a loaded instrument.
 */
class InstrumentStateTest extends UnitTest {

    private static final MidiProgram HARP = new MidiProgram(46);
    private static final MidiProgram PIANO = new MidiProgram(0);
    private static final MidiProgram SITAR = new MidiProgram(104);

    private static final int NUMBER_NOT_LOADED = 60;

    // The default is not the first instrument, so a fallback to the first one fails.
    private static final MidiProgram DEFAULT_PROGRAM = PIANO;
    private static final InstrumentState.Loaded LOADED = new InstrumentState.Loaded(List.of(
        new Instrument("Harp", HARP),
        new Instrument("Piano", PIANO),
        new Instrument("Sitar", SITAR)
    ));

    @ParameterizedTest
    @MethodSource("loadedNumbers")
    void testTheNumberOfALoadedInstrumentGivesItself(int number) {
        assertThat(LOADED.programFor(number, DEFAULT_PROGRAM).number()).isEqualTo(number);
    }

    private static IntStream loadedNumbers() {
        return LOADED.instruments().stream().mapToInt(instrument -> instrument.program().number());
    }

    @ParameterizedTest
    @ValueSource(ints = {NUMBER_NOT_LOADED, -1, MidiProgram.MAX_NUMBER + 1})
    void testANumberThatNoLoadedInstrumentHasGivesTheDefault(int number) {
        assertThat(LOADED.programFor(number, DEFAULT_PROGRAM)).isEqualTo(DEFAULT_PROGRAM);
    }
}
