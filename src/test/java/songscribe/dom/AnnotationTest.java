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
package songscribe.dom;

import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

/**
 * How the text form of an annotation becomes its lines, and the rules the text form is read by:
 * whether it makes an annotation, what its first line is, and whether it holds a line break.
 */
class AnnotationTest extends UnitTest {

    private record LinesCase(String description, String text, Direction placement, List<String> expectedLines) {

        @Override
        public String toString() {
            return description;
        }
    }

    private record TextCase(String description, String text, boolean expectedHasText, String expectedFirstLine) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<LinesCase> linesCases() {
        return Stream.of(
            new LinesCase("a line feed separates lines", "a\nb", Direction.DOWN, List.of("a", "b")),
            new LinesCase("a carriage return and line feed is one break", "a\r\nb", Direction.DOWN, List.of("a", "b")),
            new LinesCase("a lone carriage return separates lines", "a\rb", Direction.DOWN, List.of("a", "b")),
            new LinesCase("trailing white space is stripped from every line",
                "a \t\nb  ", Direction.DOWN, List.of("a", "b")),
            new LinesCase("leading white space is kept", "  a\nb", Direction.DOWN, List.of("  a", "b")),
            new LinesCase("blank lines at the start are dropped", "\n \na\nb", Direction.DOWN, List.of("a", "b")),
            new LinesCase("blank lines in the middle are dropped", "a\n\n \t\nb", Direction.DOWN, List.of("a", "b")),
            new LinesCase("blank lines at the end are dropped", "a\nb\n\n  ", Direction.DOWN, List.of("a", "b")),
            new LinesCase("a below-staff text keeps every line", "a\nb\nc", Direction.DOWN, List.of("a", "b", "c")),
            new LinesCase("an above-staff text keeps only its first line", "a\nb\nc", Direction.UP, List.of("a")),
            new LinesCase("an above-staff text keeps its first non-blank line", "\n  \nb\nc", Direction.UP, List.of("b")),
            new LinesCase("an above-staff text of one line is that line", "a  ", Direction.UP, List.of("a")));
    }

    private static Stream<TextCase> textCases() {
        return Stream.of(
            new TextCase("the empty text has no text", "", false, ""),
            new TextCase("white space and breaks alone have no text", " \t\n\r\n  ", false, ""),
            new TextCase("characters that a file cannot hold alone have no text", "\u0001\n￾", false, ""),
            new TextCase("the first line skips a line of a no-break space", "\u00A0\nb", true, "b"),
            new TextCase("a zero-width joiner stays inside a line", "a\u200Db", true, "a\u200Db"),
            new TextCase("one line", "a", true, "a"),
            new TextCase("the first line skips blank lines and loses its trailing white space",
                "\n  b  \nc", true, "  b"),
            new TextCase("the first line ends at a carriage return and line feed", "a\r\nb", true, "a"));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("linesCases")
    void testTextFormBecomesTheNormalizedLines(LinesCase testCase) {
        var annotation = Annotation.of(testCase.text(), Annotation.DEFAULT_ALIGNMENT, testCase.placement());

        assertThat(annotation.lines()).isEqualTo(testCase.expectedLines());
    }

    @Test
    void testTheTextFormOfAnAnnotationJoinsItsLinesWithLineFeeds() {
        var annotation = Annotation.of("a\r\nb\rc", Annotation.DEFAULT_ALIGNMENT, Direction.DOWN);

        assertThat(annotation.text()).isEqualTo("a\nb\nc");
        assertThat(Annotation.of(annotation.text(), Annotation.DEFAULT_ALIGNMENT, Direction.DOWN))
            .isEqualTo(annotation);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("textCases")
    void testTextIsPresentOnlyWhenALineHasVisibleText(TextCase testCase) {
        assertThat(Annotation.hasText(testCase.text())).isEqualTo(testCase.expectedHasText());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("textCases")
    void testTheFirstLineIsTheFirstVisibleLineWithoutTrailingWhiteSpace(TextCase testCase) {
        assertThat(Annotation.firstLine(testCase.text())).isEqualTo(testCase.expectedFirstLine());
    }

    private static Stream<TextCase> textCasesWithText() {
        return textCases().filter(TextCase::expectedHasText);
    }

    private static Stream<TextCase> textCasesWithoutText() {
        return textCases().filter(testCase -> !testCase.expectedHasText());
    }

    /**
     * Every line terminator that {@code \R} matches, so the dialog's one-line filter and the
     * constructor cannot disagree on any of them.
     */
    private static Stream<String> lineBreaks() {
        return Stream.of("\n", "\r\n", "\r", "\u000B", "\f", "\u0085", "\u2028", "\u2029");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("textCasesWithText")
    void testOfAcceptsTextThatHasText(TextCase testCase) {
        assertThatCode(() -> Annotation.of(testCase.text())).doesNotThrowAnyException();
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("textCasesWithoutText")
    void testOfRejectsTextThatHasNoText(TextCase testCase) {
        assertThatThrownBy(() -> Annotation.of(testCase.text()))
            .isInstanceOf(IllegalArgumentException.class);
    }

    @ParameterizedTest
    @MethodSource("lineBreaks")
    void testEveryLineBreakIsHeldAndSplitsABelowStaffAnnotation(String lineBreak) {
        var text = "a" + lineBreak + "b";

        assertThat(Annotation.holdsLineBreak(text)).isTrue();
        assertThat(Annotation.of(text, Annotation.DEFAULT_ALIGNMENT, Direction.DOWN).lines())
            .containsExactly("a", "b");
    }

    @Test
    void testTextWithNoLineBreakHoldsNone() {
        assertThat(Annotation.holdsLineBreak("a \t b")).isFalse();
    }
}
