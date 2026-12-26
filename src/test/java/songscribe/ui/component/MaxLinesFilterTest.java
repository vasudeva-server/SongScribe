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
import java.util.stream.Stream;
import javax.swing.JTextArea;
import javax.swing.SwingUtilities;

import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;
import org.mockito.MockedStatic;

import songscribe.UnitTest;
import songscribe.dom.LineBudget;
import songscribe.util.UIUtils;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;
import static org.mockito.Mockito.mockStatic;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.times;

class MaxLinesFilterTest extends UnitTest {

    private static final LineBudget TWO_LINES = new LineBudget(2);

    /**
     * Records the filter's beeps, and keeps them from sounding on the computer that runs the tests.
     * It acts only on the event thread, because a static mock acts only on the thread that opened it.
     */
    @SuppressWarnings("NullAway.Init")
    private MockedStatic<UIUtils> silencedUtils;

    @BeforeEach
    void silenceBeep() throws Throwable {
        onEventThread(() -> silencedUtils = mockStatic(UIUtils.class));
    }

    @AfterEach
    void restoreBeep() throws Throwable {
        onEventThread(() -> silencedUtils.close());
    }

    /**
     * @param selected        the part of {@code before} that the insertion replaces, or where it goes
     *                        in when empty
     * @param textBeforeCaret the text ahead of the caret afterwards, or {@code null} when the case
     *                        does not check the caret
     */
    private record InsertionCase(
        String description,
        String before,
        Selected selected,
        String inserted,
        String expected,
        Signal signal,
        @Nullable String textBeforeCaret
    ) {

        InsertionCase(
            String description,
            String before,
            Selected selected,
            String inserted,
            String expected,
            Signal signal
        ) {
            this(description, before, selected, inserted, expected, signal, null);
        }
    }

    private enum Signal {
        BEEP,

        SILENT
    }

    private record Selected(int start, int end) {

        static Selected none(int caret) {
            return new Selected(caret, caret);
        }
    }

    static Stream<InsertionCase> insertionCases() {
        var atStart = Selected.none(0);

        return Stream.of(
            new InsertionCase("a space in an empty field stays", "", atStart, " ", " ", Signal.SILENT),
            new InsertionCase(
                "a break after the first line stays",
                "One",
                Selected.none("One".length()),
                "\n",
                "One\n",
                Signal.SILENT
            ),
            new InsertionCase(
                "a space on the empty last line stays",
                "One\n",
                Selected.none("One\n".length()),
                " ",
                "One\n ",
                Signal.SILENT
            ),
            new InsertionCase("a break ahead of the only line is refused", "One", atStart, "\n", "One", Signal.BEEP),
            new InsertionCase("a break in an empty field is refused", "", atStart, "\n", "", Signal.BEEP),
            new InsertionCase("a blank line ahead of the only line is refused", "One", atStart, " \n", "One", Signal.BEEP),
            new InsertionCase(
                "a break past the limit is refused",
                "One\nTwo",
                Selected.none("One".length()),
                "\n",
                "One\nTwo",
                Signal.BEEP
            ),
            new InsertionCase(
                "a space in place of the first line is refused",
                "One\nTwo",
                new Selected(0, "One".length()),
                " ",
                "One\nTwo",
                Signal.BEEP
            ),
            new InsertionCase("text loses its blank first line", "", atStart, "\nOne", "One", Signal.BEEP),
            new InsertionCase(
                "text loses its blank line in the middle", "", atStart, "One\n\nTwo", "One\nTwo", Signal.BEEP),
            new InsertionCase(
                "text past the limit joins the last line", "", atStart, "One\nTwo\nThree", "One\nTwo Three", Signal.BEEP),
            new InsertionCase(
                "a foreign line break goes in as a line feed", "", atStart, "One\u2028Two", "One\nTwo", Signal.SILENT),
            new InsertionCase(
                "text with a break ahead of an existing one keeps the text and joins the later line",
                "One\nTwo",
                Selected.none("O".length()),
                "x\n",
                "Ox\nne Two",
                Signal.BEEP,
                "Ox\n"
            ),
            new InsertionCase(
                "text with a break ahead of an existing one keeps the caret after the text",
                "One\nTwo",
                Selected.none("One".length()),
                "x\ny",
                "Onex\ny Two",
                Signal.BEEP,
                "Onex\ny"
            ),
            new InsertionCase(
                "a space and a break at the end of the last line keep only the space",
                "One\nTwo",
                Selected.none("One\nTwo".length()),
                " \n",
                "One\nTwo ",
                Signal.BEEP
            ),
            new InsertionCase(
                "a break over a selected break and line stays",
                "One\nTwo",
                new Selected("One".length(), "One\nTwo".length()),
                "\n",
                "One\n",
                Signal.SILENT
            ),
            new InsertionCase(
                "text over a selected line joins it past the limit",
                "One\nTwo",
                new Selected("One\n".length(), "One\nTwo".length()),
                "x\ny",
                "One\nx y",
                Signal.BEEP
            )
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("insertionCases")
    void testAnInsertionKeepsTheLineLimitAndLeavesOnlyTheLastLineBlank(InsertionCase testCase) throws Throwable {
        onEventThread(() -> {
            var area = limitedArea(testCase.before());
            area.select(testCase.selected().start(), testCase.selected().end());
            silencedUtils.clearInvocations();

            area.replaceSelection(testCase.inserted());

            assertThat(area.getText()).isEqualTo(testCase.expected());
            silencedUtils.verify(UIUtils::beep, testCase.signal() == Signal.BEEP ? times(1) : never());

            var textBeforeCaret = testCase.textBeforeCaret();

            if (textBeforeCaret != null) {
                assertThat(area.getText(0, area.getCaretPosition()))
                    .as("the text before the caret")
                    .isEqualTo(textBeforeCaret);
            }
        });
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"s", " "})
    void testADeletionCanEmptyTheFirstLineAndTextOnTheOtherLineTakesItOut(String typed) throws Throwable {
        onEventThread(() -> {
            var area = limitedArea("One\nTwo");

            area.getDocument().remove(0, "One".length());
            assertThat(area.getText()).as("after the deletion").isEqualTo("\nTwo");

            area.append(typed);
            assertThat(area.getText()).as("after typing on the other line").isEqualTo("Two" + typed);
        });
    }

    /** Swing moves the caret with an edit only on the event thread. */
    private static void onEventThread(ThrowingCallable steps) throws Throwable {
        var failure = new AtomicReference<@Nullable Throwable>();
        SwingUtilities.invokeAndWait(() -> failure.set(catchThrowable(steps)));

        var thrown = failure.get();

        if (thrown != null) {
            throw thrown;
        }
    }

    private static JTextArea limitedArea(String text) {
        var area = new JTextArea();
        MaxLinesFilter.install(area, TWO_LINES);
        area.setText(text);

        return area;
    }
}
