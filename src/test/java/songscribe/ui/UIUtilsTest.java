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

package songscribe.ui;

import static org.assertj.core.api.Assertions.assertThat;

import java.awt.Color;
import java.io.IOException;
import java.util.List;
import java.util.stream.Stream;
import javax.swing.text.BadLocationException;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

class UIUtilsTest extends UnitTest {

    private record PlainTextCase(String description, String text, List<String> shownLines) {
        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<PlainTextCase> plainTextCases() {
        return Stream.of(
            new PlainTextCase("angle brackets", "a <b> c", List.of("a <b> c")),
            new PlainTextCase("ampersand", "Sound & Silence", List.of("Sound & Silence")),
            new PlainTextCase("text that spells an entity", "&lt; &amp;", List.of("&lt; &amp;")),
            new PlainTextCase("text that spells a tag", "<br>", List.of("<br>")),
            new PlainTextCase("line break", "first\nsecond", List.of("first", "second")),
            new PlainTextCase("a run of spaces is kept", "a   b", List.of("a   b")),
            new PlainTextCase("spaces that start a line are kept", "  a\n  b", List.of("  a", "  b")),
            new PlainTextCase("spaces that end a line are kept", "a \nb ", List.of("a ", "b ")),
            new PlainTextCase("a tab shows as one space", "a\tb \tc", List.of("a b  c"))
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("plainTextCases")
    void testPlainTextHtmlShowsTheTextAsPlainText(PlainTextCase testCase) throws IOException, BadLocationException {
        var html = "<html>" + UIUtils.plainTextHtml(testCase.text()) + "</html>";

        assertThat(SwingHtmlText.linesOf(html)).isEqualTo(testCase.shownLines());
    }

    private record HexCase(String description, Color color, String expected) {
        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<HexCase> hexCases() {
        return Stream.of(
            new HexCase("zero channels keep two digits each", new Color(0, 0, 5), "#000005"),
            new HexCase("digits are lower case", new Color(0xAB, 0xCD, 0xEF), "#abcdef"),
            new HexCase("alpha is left out", new Color(0x12, 0x34, 0x56, 0x78), "#123456")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("hexCases")
    void testHexRgbWritesSixDigitsWithoutAlpha(HexCase testCase) {
        assertThat(UIUtils.hexRgb(testCase.color())).isEqualTo(testCase.expected());
    }
}
