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

import java.util.List;
import java.util.stream.Stream;
import javax.swing.text.JTextComponent;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.mockito.MockedStatic;

import songscribe.UnitTest;
import songscribe.message.MessageCenter;
import songscribe.ui.OptionDialogs;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mockStatic;

/** What a {@link NonBlankTextField} and a {@link NonBlankTextArea} hold after focus leaves them. */
class NonBlankTextTest extends UnitTest {

    private static final Columns COLUMNS = new Columns(10);
    private static final Rows ROWS = new Rows(2);

    @SuppressWarnings("NullAway.Init")
    private MockedStatic<OptionDialogs> alerts;

    @BeforeEach
    void silenceAlerts() {
        alerts = mockStatic(OptionDialogs.class);
    }

    @AfterEach
    void restoreAlerts() {
        alerts.close();
    }

    private enum Kind {
        FIELD,

        AREA;

        JTextComponent create(MessageCenter messageCenter) {
            return switch (this) {
                case FIELD -> new NonBlankTextField(messageCenter, COLUMNS);
                case AREA -> new NonBlankTextArea(messageCenter, ROWS, COLUMNS);
            };
        }
    }

    private sealed interface Step {

        record ProgramWrite(String text) implements Step {}

        record Typing(String text) implements Step {}

        record Leave() implements Step {}
    }

    private record GuardCase(String description, List<Step> steps, String expected) {}

    private record KindCase(Kind kind, GuardCase guardCase) {

        @Override
        public String toString() {
            return kind + ": " + guardCase.description();
        }
    }

    private static Stream<GuardCase> sharedCases() {
        var leave = new Step.Leave();

        return Stream.of(
            new GuardCase(
                "a blank field gets back the text that the program wrote",
                List.of(new Step.ProgramWrite("One"), new Step.Typing(""), leave),
                "One"
            ),
            new GuardCase(
                "a blank field gets back the typed text that focus left in it",
                List.of(
                    new Step.ProgramWrite("One"), new Step.Typing("Two"), leave, new Step.Typing("  "), leave),
                "Two"
            ),
            new GuardCase(
                "typed text that focus never left is not restored",
                List.of(new Step.ProgramWrite("One"), new Step.Typing("Two"), new Step.Typing(""), leave),
                "One"
            ),
            new GuardCase(
                "a blank write by the program does not replace the remembered text",
                List.of(new Step.ProgramWrite("One"), new Step.ProgramWrite(""), leave),
                "One"
            ),
            new GuardCase(
                "a field that never had a text stays blank",
                List.of(new Step.Typing(" "), leave),
                ""
            ),
            new GuardCase(
                "a restored text loses the outer spaces that the program wrote",
                List.of(new Step.ProgramWrite("  One "), new Step.Typing(""), leave),
                "One"
            ),
            new GuardCase(
                "leading and trailing whitespace is stripped",
                List.of(new Step.Typing("  One two "), leave),
                "One two"
            )
        );
    }

    static Stream<KindCase> guardCases() {
        var shared = Stream.of(Kind.values())
            .flatMap(kind -> sharedCases().map(guardCase -> new KindCase(kind, guardCase)));
        var areaOnly = Stream.of(new KindCase(Kind.AREA, new GuardCase(
            "outer line breaks are stripped and an interior one stays",
            List.of(new Step.Typing("\nOne\nTwo\n"), new Step.Leave()),
            "One\nTwo"
        )));

        return Stream.concat(shared, areaOnly);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("guardCases")
    void testTheTextAfterFocusLeaves(KindCase testCase) {
        var component = testCase.kind().create(messageCenter);

        for (var step : testCase.guardCase().steps()) {
            switch (step) {
                case Step.ProgramWrite(var text) -> component.setText(text);
                case Step.Typing(var text) -> {
                    component.selectAll();
                    component.replaceSelection(text);
                }
                case Step.Leave() -> component.getInputVerifier().shouldYieldFocus(component, component);
            }
        }

        assertThat(component.getText()).isEqualTo(testCase.guardCase().expected());
    }
}
