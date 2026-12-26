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

import java.util.concurrent.atomic.AtomicReference;
import java.util.function.Consumer;
import java.util.stream.Stream;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

import songscribe.UnitTest;
import songscribe.util.UIUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

/** Which writes a {@link NumericTextField} lets into its text. */
class NumericTextFieldTest extends UnitTest {

    private static final Columns COLUMNS = new Columns(4);
    private static final int MAX_CHARS = 4;
    private static final NumericRange RANGE =
        new NumericRange(new NumericRange.Bounds(0, 9999), NumericRange.Blank.ACCEPTED);
    private static final String BEFORE = "1234";
    private static final int WRITTEN_NUMBER = 50;

    /** Records the filter's beeps, and keeps them from sounding on the computer that runs the tests. */
    @SuppressWarnings("NullAway.Init")
    private MockedStatic<UIUtils> silencedUtils;

    @BeforeEach
    void silenceBeep() {
        silencedUtils = mockStatic(UIUtils.class);
    }

    @AfterEach
    void restoreBeep() {
        silencedUtils.close();
    }

    private enum Signal {
        BEEP,

        SILENT
    }

    private record WriteCase(String description, Consumer<NumericTextField> write, String expected, Signal signal) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<WriteCase> writeCases() {
        return Stream.of(
            new WriteCase("the program writes digits", field -> field.setText("56"), "56", Signal.SILENT),
            new WriteCase("the program empties the field", field -> field.setText(""), "", Signal.SILENT),
            new WriteCase("the program writes a letter", field -> field.setText("5a"), BEFORE, Signal.BEEP),
            new WriteCase("the program writes a sign", field -> field.setText("-5"), BEFORE, Signal.BEEP),
            new WriteCase("the program writes past the limit", field -> field.setText("56789"), BEFORE, Signal.BEEP),
            new WriteCase("typing past the limit is refused", field -> field.replaceSelection("5"), BEFORE, Signal.BEEP),
            new WriteCase(
                "typing over a selection stays within the limit",
                field -> {
                    field.select(0, 1);
                    field.replaceSelection("5");
                },
                "5234",
                Signal.SILENT
            ),
            new WriteCase(
                "typing a letter over a selection is refused",
                field -> {
                    field.select(0, 1);
                    field.replaceSelection("a");
                },
                BEFORE,
                Signal.BEEP
            ),
            new WriteCase(
                "the program writes a digit of another script",
                field -> field.setText("\u0665"),
                BEFORE,
                Signal.BEEP
            )
        );
    }

    @Test
    void testARangeThatChangesIsAskedForAgain() {
        var range = new AtomicReference<>(RANGE);
        var field = new NumericTextField(COLUMNS, range::get, MAX_CHARS);
        field.setText(Integer.toString(WRITTEN_NUMBER));

        assertThat(field.getInputVerifier().verify(field)).isTrue();

        range.set(new NumericRange(new NumericRange.Bounds(0, WRITTEN_NUMBER - 1), NumericRange.Blank.ACCEPTED));

        assertThat(field.getInputVerifier().verify(field)).isFalse();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("writeCases")
    void testOnlyDigitsWithinTheLimitGoIn(WriteCase testCase) {
        var field = new NumericTextField(COLUMNS, () -> RANGE, MAX_CHARS);
        field.setText(BEFORE);
        field.setCaretPosition(BEFORE.length());
        silencedUtils.clearInvocations();

        testCase.write().accept(field);

        assertThat(field.getText()).isEqualTo(testCase.expected());
        silencedUtils.verify(UIUtils::beep, testCase.signal() == Signal.BEEP ? times(1) : never());
    }
}
