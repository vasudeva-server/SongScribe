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

class SongSubtitleTest extends UnitTest {

    /** A raw subtitle and the single line that {@link SongSubtitle} makes of it. */
    private record SubtitleCase(String description, String raw, String expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<SubtitleCase> subtitleCases() {
        return Stream.of(
            new SubtitleCase("a line feed becomes a space", "One\nTwo", "One Two"),
            new SubtitleCase("a CRLF becomes a space", "One\r\nTwo", "One Two"),
            new SubtitleCase("a bare carriage return becomes a space", "One\rTwo", "One Two"),
            new SubtitleCase("several breaks collapse to one space", "  One \n\n Two  ", "One Two"),
            new SubtitleCase("text of only invisible characters is no subtitle", "\u00A0\u200B", ""),
            new SubtitleCase("a short A becomes a plain a", "Brahmă", "Brahma"),
            new SubtitleCase(
                "quotes, dashes and dots become typographic", "\"Name\" -- it's ...", "“Name” — it’s …")
        );
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("subtitleCases")
    void testASubtitleIsOneLine(SubtitleCase testCase) {
        assertThat(new SongSubtitle(testCase.raw()).text()).isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("subtitleCases")
    void testASubtitleOfTheTextOfASubtitleIsThatSubtitle(SubtitleCase testCase) {
        var once = new SongSubtitle(testCase.raw());

        assertThat(new SongSubtitle(once.text())).isEqualTo(once);
    }
}
