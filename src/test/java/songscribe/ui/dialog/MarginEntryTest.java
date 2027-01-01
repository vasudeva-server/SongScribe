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

package songscribe.ui.dialog;

import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.DocumentScale;
import songscribe.dom.MarginMirroring;
import songscribe.dom.MarginPosition;
import songscribe.dom.PageMargins;
import songscribe.dom.Ss;
import songscribe.util.LengthUnit;

import static org.assertj.core.api.Assertions.assertThat;

class MarginEntryTest extends UnitTest {

    private static final DisplayLength DISPLAY = new DisplayLength(LengthUnit.INCHES);

    private static final Ss POPULATED = DocumentScale.inchesToSs(1);

    /** A length whose two-place text is less than it. */
    private static final Ss ROUNDED_BELOW = DocumentScale.inchesToSs(0.654);

    private record EntryCase(String description, Ss populated, String text, @Nullable Ss expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    private static Stream<EntryCase> entryCases() {
        return Stream.of(
            new EntryCase("the unchanged text", POPULATED, DISPLAY.format(POPULATED), POPULATED),
            new EntryCase("the unchanged text of a margin that is rounded below it",
                ROUNDED_BELOW, DISPLAY.format(ROUNDED_BELOW), ROUNDED_BELOW),
            new EntryCase("a changed text at the least value", POPULATED, "0.25", PageMargins.PRINTABLE_MARGIN),
            new EntryCase("a changed text above the least value",
                POPULATED, "0.75", DocumentScale.inchesToSs(0.75)),
            new EntryCase("a changed text below the least value", POPULATED, "0.24", null),
            new EntryCase("an empty text", POPULATED, "", null),
            new EntryCase("a separator alone", POPULATED, ".", null));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("entryCases")
    void testATextIsAMarginOnlyFromTheLeastValueUp(EntryCase testCase) {
        var entry = new MarginEntry(MarginPosition.LEFT, MarginMirroring.NONE, testCase.populated(), DISPLAY);

        assertThat(entry.marginOf(testCase.text())).isEqualTo(testCase.expected());
    }
}
