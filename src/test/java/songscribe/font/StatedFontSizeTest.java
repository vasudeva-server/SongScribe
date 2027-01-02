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
package songscribe.font;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeReason.FontSizeLimit;
import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;
import songscribe.dom.RecordedChange;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class StatedFontSizeTest extends UnitTest {

    private static final double HALF_A_POINT = 0.5;

    private static final int WHOLE_SIZE = 12;

    /**
     * @param reported the limit that the report names, or none when the report gets nothing
     */
    private record LimitCase(FontKey role, double stated, FontSize expected, List<FontSizeLimit> reported) {

        @Override
        public String toString() {
            return role + " of " + stated + " points → " + expected.points() + ", reported: " + reported;
        }
    }

    static Stream<LimitCase> limitCases() {
        return Stream.of(FontKey.values()).flatMap(role -> {
            var least = role.sizes().least();
            var greatest = role.sizes().greatest();

            return Stream.of(
                new LimitCase(role, least.points(), least, List.of()),
                new LimitCase(role, greatest.points(), greatest, List.of()),
                new LimitCase(role, least.points() - HALF_A_POINT, least, List.of()),
                new LimitCase(role, least.points() - 1, least, List.of(FontSizeLimit.LEAST)),
                new LimitCase(role, greatest.points() + HALF_A_POINT, greatest, List.of(FontSizeLimit.GREATEST)),
                new LimitCase(role, greatest.points() + 1, greatest, List.of(FontSizeLimit.GREATEST)));
        });
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("limitCases")
    void testASizeWhoseNearestWholePointIsOutsideTheRangeBecomesTheNearestLimitWithOneEntry(LimitCase testCase) {
        var role = testCase.role();
        var changes = new ArrayList<RecordedChange>();

        var size = new StatedFontSize(testCase.stated()).nearestIn(role, changes::add);

        assertThat(size).isEqualTo(testCase.expected());
        assertThat(changes).map(RecordedChange::toString).containsExactlyElementsOf(
            testCase.reported().stream()
                .map(limit -> RecordedChange.fontSizeChanged(role, limit).toString())
                .toList());
    }

    @Test
    void testAHalfOfAPointRoundsUp() {
        var changes = new ArrayList<RecordedChange>();

        assertThat(new StatedFontSize(WHOLE_SIZE + HALF_A_POINT).nearestIn(FontKey.TITLE, changes::add))
            .isEqualTo(new FontSize(WHOLE_SIZE + 1));
        assertThat(changes).isEmpty();
    }

    static IntStream titleSizesInDocumentPixels() {
        var range = FontKey.TITLE.sizes();
        var least = (int) Math.ceil(range.least().docPx().value());
        var greatest = (int) Math.floor(range.greatest().docPx().value());

        return IntStream.rangeClosed(least, greatest);
    }

    @ParameterizedTest
    @MethodSource("titleSizesInDocumentPixels")
    void testASizeInDocumentPixelsGivesASizeWithinHalfAPointOfIt(int pixels) {
        var docPx = new DocPx(pixels);
        var changes = new ArrayList<RecordedChange>();

        var size = StatedFontSize.of(docPx).nearestIn(FontKey.TITLE, changes::add);

        assertThat((double) size.points()).isCloseTo(DocumentScale.docPxToPoints(docPx), within(HALF_A_POINT));
        assertThat(changes).isEmpty();
    }
}
