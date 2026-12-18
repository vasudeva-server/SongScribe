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

package songscribe.dom;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The number that {@link SongNumber} makes of a text, how it writes that number, and what it reports
 * when a file states the text.
 */
class SongNumberTest extends UnitTest {

    private enum Report {
        NOTHING,
        REMOVED
    }

    /**
     * @param expectedText the number as the song writes it
     */
    private record NumberCase(String stated, SongNumber expected, String expectedText, Report report) {

        @Override
        public String toString() {
            return '"' + stated + '"';
        }
    }

    static Stream<NumberCase> numberCases() {
        return Stream.of(
            blank(""),
            blank("  "),
            blank("　"),
            number("1", 1, "1"),
            number("12", 12, "12"),
            number(" 12 ", 12, "12"),
            number("　12　", 12, "12"),
            number("012", 12, "12"),
            number("000000000000012", 12, "12"),
            number("1000", SongNumber.MAX, "1000"),
            notANumber("0"),
            notANumber("1001"),
            notANumber("1200"),
            notANumber("2147483648"),
            notANumber("99999999999999999999"),
            notANumber("-1"),
            notANumber("+12"),
            notANumber("12.0"),
            notANumber("12a"),
            notANumber("1 2"),
            notANumber("١٢")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("numberCases")
    void testATextGivesItsNumberAndAFileTextThatIsNoNumberIsReported(NumberCase testCase) {
        var stated = testCase.stated();
        var changes = new ArrayList<RecordedChange>();

        assertThat(SongNumber.from(stated)).isEqualTo(testCase.expected());
        assertThat(SongNumber.ofFileText(stated, changes::add)).isEqualTo(testCase.expected());
        assertThat(changes).extracting(RecordedChange::reason)
            .isEqualTo(switch (testCase.report()) {
                case NOTHING -> List.of();
                case REMOVED -> List.of(new ChangeReason.NotASongNumber(stated));
            });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("numberCases")
    void testTheTextHasNoLeadingZeroAndIsEmptyForNoNumber(NumberCase testCase) {
        assertThat(testCase.expected().text()).isEqualTo(testCase.expectedText());
    }

    private static NumberCase blank(String stated) {
        return new NumberCase(stated, SongNumber.NoNumber.INSTANCE, "", Report.NOTHING);
    }

    private static NumberCase number(String stated, int value, String expectedText) {
        return new NumberCase(stated, new SongNumber.Numbered(value), expectedText, Report.NOTHING);
    }

    private static NumberCase notANumber(String stated) {
        return new NumberCase(stated, SongNumber.NoNumber.INSTANCE, "", Report.REMOVED);
    }
}
