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
package songscribe.io;

import java.util.ArrayList;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.ChangeReason;
import songscribe.dom.RecordedChange;
import songscribe.font.FontKey;
import songscribe.font.FontSize;

import static org.assertj.core.api.Assertions.assertThat;

class ViewIOTest extends UnitTest {

    private static final String TITLE_SIZE_TAG = "titlefontsize";

    private static final String LYRICS_SIZE_TAG = "lyricsfontsize";

    /** A whole number with this many digits is greater than the greatest {@code double}. */
    private static final int DIGITS_BEYOND_A_DOUBLE = Double.MAX_EXPONENT;

    private static final int TITLE_SIZE_IN_PIXELS = 32;

    private static final int TITLE_SIZE_IN_POINTS = 20;

    private static final int LYRICS_SIZE_IN_PIXELS = 18;

    private static final int LYRICS_SIZE_IN_POINTS = 11;

    @Test
    void testTheFontSizesOfALegacyViewAreReadAsDocumentPixels() {
        var reader = new ViewIO.ViewReader();

        read(reader, TITLE_SIZE_TAG, Integer.toString(TITLE_SIZE_IN_PIXELS));
        read(reader, LYRICS_SIZE_TAG, Integer.toString(LYRICS_SIZE_IN_PIXELS));

        var changes = new ArrayList<RecordedChange>();
        var fonts = reader.getDocumentFonts(changes::add);
        assertThat(fonts.get(FontKey.TITLE).size().points()).isEqualTo(TITLE_SIZE_IN_POINTS);
        assertThat(fonts.get(FontKey.LYRICS).size().points()).isEqualTo(LYRICS_SIZE_IN_POINTS);
        assertThat(changes).isEmpty();
    }

    /**
     * @param text the size of the lyrics font, as the file states it
     * @param reported the limit that the report names, or none when the report gets nothing
     */
    private record LyricsSizeCase(
        String description, String text, FontSize expected, List<ChangeReason.FontSizeLimit> reported) {

        @Override
        public String toString() {
            return description;
        }
    }

    static Stream<LyricsSizeCase> lyricsSizeCases() {
        var sizes = FontKey.LYRICS.sizes();
        var builtInSize = FontKey.LYRICS.builtInFont().size();

        return Stream.of(
            new LyricsSizeCase("above the range", "40", sizes.greatest(), List.of(ChangeReason.FontSizeLimit.GREATEST)),
            new LyricsSizeCase("above the range of a double", "9".repeat(DIGITS_BEYOND_A_DOUBLE), sizes.greatest(),
                List.of(ChangeReason.FontSizeLimit.GREATEST)),
            new LyricsSizeCase("below the range", "6", sizes.least(), List.of(ChangeReason.FontSizeLimit.LEAST)),
            new LyricsSizeCase("zero", "0", builtInSize, List.of()),
            new LyricsSizeCase("negative", "-5", builtInSize, List.of()),
            new LyricsSizeCase("no number", "large", builtInSize, List.of()));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("lyricsSizeCases")
    void testASizeOutsideTheRangeBecomesItsNearestLimitAndASizeThatIsNoneIsIgnored(LyricsSizeCase testCase) {
        var reader = new ViewIO.ViewReader();
        read(reader, LYRICS_SIZE_TAG, testCase.text());

        var changes = new ArrayList<RecordedChange>();
        var fonts = reader.getDocumentFonts(changes::add);

        assertThat(fonts.get(FontKey.LYRICS).size()).isEqualTo(testCase.expected());
        assertThat(fonts.get(FontKey.BLOCK_TEXT).size()).as("the text blocks").isEqualTo(testCase.expected());
        assertThat(changes).map(RecordedChange::toString).containsExactlyElementsOf(
            testCase.reported().stream()
                .map(limit -> RecordedChange.fontSizeChanged(FontKey.LYRICS, limit).toString())
                .toList());
    }

    private static void read(ViewIO.ViewReader reader, String tag, String text) {
        var characters = text.toCharArray();

        reader.startElement11(tag);
        reader.characters(characters, 0, characters.length);
        reader.endElement11(tag);
    }
}
