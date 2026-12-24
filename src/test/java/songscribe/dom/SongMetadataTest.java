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

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;

import static org.assertj.core.api.Assertions.assertThat;

class SongMetadataTest extends UnitTest {

    private static final SongNumber NO_NUMBER = SongNumber.from("");
    private static final int ONE_DIGIT_NUMBER = 7;

    private record FileNameCase(String description, SongNumber number, String title, String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<FileNameCase> fileNameCases() {
        var seven = new SongNumber.Numbered(ONE_DIGIT_NUMBER);
        var largest = new SongNumber.Numbered(SongNumber.MAX);

        return Stream.of(
            new FileNameCase("a title with no number is the name", NO_NUMBER, "Aspiration", "Aspiration"),
            new FileNameCase("a number is padded to three digits", seven, "Aspiration", "007 Aspiration"),
            new FileNameCase("a longer number stays whole", largest, "Aspiration", SongNumber.MAX + " Aspiration"),
            new FileNameCase("diacritics are removed", NO_NUMBER, "Gītā Ānanda", "Gita Ananda"),
            new FileNameCase("a Korean syllable stays one character", NO_NUMBER, "\uD55C", "\uD55C"),
            new FileNameCase(
                "a Bengali vowel sign stays one character",
                NO_NUMBER, "\u0995\u09CB", "\u0995\u09CB"),
            new FileNameCase("a line break is a space", NO_NUMBER, "One\nTwo", "One Two"),
            new FileNameCase(
                "each character that a file name cannot hold is a space",
                NO_NUMBER, "a/b\\c:d*e?f<g>h|i", "a b c d e f g h i"),
            new FileNameCase("a run of them and of spaces is one space", NO_NUMBER, "AC / DC", "AC DC"),
            new FileNameCase(
                "white space outside ASCII is part of the run",
                NO_NUMBER, "One\u3000\u00A0: Two", "One Two"),
            new FileNameCase("none stands at either end", seven, "?Who?", "007 Who"),
            new FileNameCase("a title that leaves nothing gives the number alone", seven, "?", "007"),
            new FileNameCase("a title that leaves nothing, with no number, gives nothing", NO_NUMBER, "?", ""));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fileNameCases")
    void testTheSuggestedFileNameIsTheNumberAndTheTitleAsAFileCanHoldThem(FileNameCase testCase) {
        var metadata = SongMetadataFactory.fullMetadata();
        var named = new SongMetadata(
            testCase.number(), new SongTitle(testCase.title()), metadata.subtitle(), metadata.attribution());

        assertThat(named.suggestedFileName()).isEqualTo(testCase.expected());
    }
}
