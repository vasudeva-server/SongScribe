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
package songscribe.ui.component;

import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.ui.component.EditFilter.Signal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;

class LengthTextFieldTest extends UnitTest {

    private static final Columns COLUMNS = new Columns(4);
    private static final String BEFORE = "1234";

    @SuppressWarnings("NullAway.Init")
    private RecordedBeep recordedBeep;

    @BeforeEach
    void recordBeep() {
        recordedBeep = new RecordedBeep();
    }

    @AfterEach
    void restoreBeep() {
        recordedBeep.close();
    }

    private record WriteCase(String description, String text, String expected, Signal signal) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<WriteCase> writeCases() {
        return Stream.of(
            new WriteCase("a length goes in", "12.5 mm", "12.5 mm", Signal.SILENT),
            new WriteCase("a text that is no length is refused", "12a", BEFORE, Signal.BEEP)
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("writeCases")
    void testOnlyALengthInTheMakingGoesIn(WriteCase testCase) {
        var field = new LengthTextField(messageCenter, COLUMNS, () -> mock(EntryRule.class));
        field.setText(BEFORE);
        recordedBeep.forget();

        field.setText(testCase.text());

        assertThat(field.getText()).isEqualTo(testCase.expected());
        recordedBeep.assertSignal(testCase.signal());
    }
}
