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

package songscribe.io.musicxml;

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

class MusicXmlVersionTest extends UnitTest {

    private record OrderCase(String description, String first, String second, int sign) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<OrderCase> orderCases() {
        return Stream.of(
            new OrderCase("neither of the same text is before the other", "4.0", "4.0", 0),
            new OrderCase("a missing trailing part counts as 0, so neither is before the other", "4", "4.0", 0),
            new OrderCase("parts compare as numbers, not as text", "3.10", "3.9", 1),
            new OrderCase("the first differing part decides", "3.9", "4.0", -1),
            new OrderCase("a further part that is not 0 is later", "4.0.1", "4", 1),
            new OrderCase("space around a part is ignored, so neither is before the other"," 4 . 0 ", "4.0", 0));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("orderCases")
    void testVersionsCompareByTheirParts(OrderCase testCase) {
        var first = MusicXmlVersion.parse(testCase.first());
        var second = MusicXmlVersion.parse(testCase.second());

        assertThat(first.isBefore(second)).isEqualTo(testCase.sign() < 0);
        assertThat(second.isBefore(first)).isEqualTo(testCase.sign() > 0);
    }

    @ParameterizedTest(name = "\"{0}\"")
    @ValueSource(strings = {"", ".", "4.", ".4", "4..0", "4.x", "version 4.0"})
    void testTextThatIsNotIntegersSeparatedByPeriodsIsRefused(String text) {
        assertThatThrownBy(() -> MusicXmlVersion.parse(text)).isInstanceOf(NumberFormatException.class);
    }
}
