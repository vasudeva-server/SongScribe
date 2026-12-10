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

package songscribe.layout;

import java.awt.Font;
import java.util.List;
import java.util.stream.Stream;

import org.assertj.core.data.Offset;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.Direction;
import songscribe.font.TextMeasurement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.within;

/**
 * The contract of {@link TextBlock#forAnnotation}: left-aligned lines, a width that is the widest
 * line's advance, and one baseline for line 1 of every annotation in one font.
 */
class TextBlockAnnotationTest extends UnitTest {

    /** Point size of the stand-in annotation fonts, in document pixels. */
    private static final int ANNOTATION_FONT_SIZE_PX = 14;

    private static final List<Font> FONTS = List.of(
        new Font(Font.SERIF, Font.PLAIN, ANNOTATION_FONT_SIZE_PX),
        new Font(Font.SERIF, Font.ITALIC, ANNOTATION_FONT_SIZE_PX));

    /** Capitals and round lowercase, no descender: the text every row is compared with. */
    private static final String COMPARED_TEXT = "Chorus";

    private static final Offset<Double> TOLERANCE = within(1.0e-9);

    private record InkCase(String description, String text, Font font) {

        @Override
        public String toString() {
            return description + ", " + font.getFontName();
        }
    }

    private static Stream<InkCase> inkCases() {
        return FONTS.stream().flatMap(font -> Stream.of(
            new InkCase("descenders", "gyp", font),
            new InkCase("no capitals", "rit.", font),
            new InkCase("parentheses", "(Fine)", font),
            new InkCase("capitals only", "FINE", font)));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("inkCases")
    void testEveryAnnotationInOneFontHasTheSameBoxAndBaselineWhateverItsInk(InkCase inkCase) {
        var compared = TextBlock.forAnnotation(Annotation.of(COMPARED_TEXT), inkCase.font());
        var content = TextBlock.forAnnotation(Annotation.of(inkCase.text()), inkCase.font());

        assertThat(content.heightSs()).isCloseTo(compared.heightSs(), TOLERANCE);
        assertThat(content.lines().getFirst().baselineOffsetSs())
            .isCloseTo(compared.lines().getFirst().baselineOffsetSs(), TOLERANCE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("fonts")
    void testLinesAreLeftAlignedInOrderAndTheBlockIsAsWideAsItsWidestAdvance(Font font) {
        var lines = List.of("Chorus", "gyp", "a much longer third line", "ii");
        var content = TextBlock.forAnnotation(
            Annotation.of(String.join("\n", lines), Annotation.DEFAULT_ALIGNMENT, Direction.DOWN), font);

        assertThat(content.lines()).extracting(TextItem::text).containsExactlyElementsOf(lines);
        assertThat(content.lines()).extracting(TextItem::xSs).containsOnly(0.0);
        assertThat(content.widthSs()).isCloseTo(
            lines.stream().mapToDouble(line -> TextMeasurement.textWidthSs(font, line).value()).max().orElseThrow(),
            TOLERANCE);
    }

    private static Stream<Font> fonts() {
        return FONTS.stream();
    }
}
