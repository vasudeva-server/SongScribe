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

import java.util.stream.IntStream;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

class FontSizeRangeTest extends UnitTest {

    /** The least size, in document pixels, that an older file states. */
    private static final int LEAST_SIZE_OF_AN_OLDER_FILE = 6;

    /** The greatest size, in document pixels, that an older file states. */
    private static final int GREATEST_SIZE_OF_AN_OLDER_FILE = 128;

    private static final double HALF_A_POINT = 0.5;

    private static final int WHOLE_SIZE = 12;

    private static final int LEAST_BETWEEN_STEPS = 20;

    private static final int GREATEST_BETWEEN_STEPS = 79;

    private static IntStream sizesOfAnOlderFile() {
        return IntStream.rangeClosed(LEAST_SIZE_OF_AN_OLDER_FILE, GREATEST_SIZE_OF_AN_OLDER_FILE);
    }

    @ParameterizedTest
    @MethodSource("sizesOfAnOlderFile")
    void testASizeInPixelsGivesASizeWithinHalfAPointOfIt(int olderSize) {
        var docPx = new DocPx(olderSize);

        assertThat((double) FontSizeRange.ANY.nearestTo(docPx).points())
            .isCloseTo(DocumentScale.docPxToPoints(docPx), within(HALF_A_POINT));
    }

    @Test
    void testAHalfOfAPointRoundsUp() {
        assertThat(FontSizeRange.ANY.nearestToPoints(WHOLE_SIZE + HALF_A_POINT))
            .isEqualTo(new FontSize(WHOLE_SIZE + 1));
    }

    private static Stream<FontSizeRange> ranges() {
        var betweenSteps =
            new FontSizeRange(new FontSize(LEAST_BETWEEN_STEPS), new FontSize(GREATEST_BETWEEN_STEPS));

        return Stream.concat(Stream.of(FontKey.values()).map(FontKey::sizes), Stream.of(betweenSteps));
    }

    @ParameterizedTest
    @MethodSource("ranges")
    void testTheOfferedSizesAscendFromTheLeastToTheGreatest(FontSizeRange range) {
        var points = range.offeredSizes().stream().map(FontSize::points).toList();

        assertThat(points).isSorted().doesNotHaveDuplicates();
        assertThat(points.getFirst()).isEqualTo(range.least().points());
        assertThat(points.getLast()).isEqualTo(range.greatest().points());
    }

    @Test
    void testAPageNumberIsOfferedEveryWholeSizeOfItsRange() {
        var range = FontKey.PAGE_NUMBER.sizes();
        var wholeSizes = IntStream.rangeClosed(range.least().points(), range.greatest().points())
            .mapToObj(FontSize::new)
            .toList();

        assertThat(range.offeredSizes()).isEqualTo(wholeSizes);
    }
}
