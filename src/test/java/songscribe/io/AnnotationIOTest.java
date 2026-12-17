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

import java.util.stream.Stream;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;
import org.junit.jupiter.params.provider.ValueSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.Direction;
import songscribe.dom.UserOffset;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * The legacy {@code <annotation>} reader: which stored number names which alignment, which stored
 * word names which placement, what it does with an element it cannot turn into an annotation, and
 * that it ignores a stated position.
 *
 * <p>The numbers below are written out rather than read from {@code AnnotationIO}'s own
 * constants, and that is the point of the test. Documents holding these numbers are already
 * on disk, so the mapping cannot be changed — a test that asked the production code which
 * number means which alignment would agree with a transposed pair and report a pass.
 */
class AnnotationIOTest extends UnitTest {

    private static final String ANNOTATION_TEXT = "Fine";
    private static final String STATED_POSITION = "12";

    /** One legacy {@code <alignment>} value and the alignment it names. */
    private record LegacyAlignmentCase(String description, String number, Annotation.Alignment expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** One legacy {@code <placement>} value and the direction it names. */
    private record LegacyPlacementCase(String description, String text, Direction expected) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** One legacy {@code <alignment>} value that names no alignment. */
    private record UnusableAlignmentCase(String description, String text) {

        @Override
        public String toString() {
            return description;
        }
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("legacyAlignmentCases")
    void testEachLegacyNumberReadsAsTheAlignmentItNames(LegacyAlignmentCase testCase) {
        assertThat(readAligned(testCase.number()).alignment()).isEqualTo(testCase.expected());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("legacyPlacementCases")
    void testEachLegacyPlacementReadsAsTheDirectionItNames(LegacyPlacementCase testCase) {
        assertThat(readPlaced(testCase.text()).placement()).isEqualTo(testCase.expected());
    }

    @Test
    void testLegacyPlacementCasesCoverEveryDirection() {
        assertThat(legacyPlacementCases().map(LegacyPlacementCase::expected))
            .containsExactlyInAnyOrder(Direction.values());
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("unusableAlignmentCases")
    void testAnAlignmentNamingNoAlignmentLeavesTheDefault(UnusableAlignmentCase testCase) {
        assertThat(readAligned(testCase.text()).alignment()).isEqualTo(Annotation.DEFAULT_ALIGNMENT);
    }

    @Test
    void testAnAnnotationWithNoTextIsDroppedRatherThanImported() {
        assertThat(readAnnotation("", null)).isNull();
    }

    @ParameterizedTest(name = "<{0}>")
    @ValueSource(strings = {"ypos", "useryoffset"})
    void testAStatedVerticalPositionIsIgnored(String positionTag) {
        var read = readAnnotationAndOffset(ANNOTATION_TEXT, new ChildTag(positionTag, STATED_POSITION));

        assertThat(read).isNotNull();
        assertThat(read.offset()).isEqualTo(UserOffset.NONE);
    }

    static Stream<LegacyAlignmentCase> legacyAlignmentCases() {
        return Stream.of(
            new LegacyAlignmentCase("0.0 is left", "0.0", Annotation.Alignment.LEFT),
            new LegacyAlignmentCase("0.5 is center", "0.5", Annotation.Alignment.CENTER),
            new LegacyAlignmentCase("1.0 is right", "1.0", Annotation.Alignment.RIGHT)
        );
    }

    static Stream<LegacyPlacementCase> legacyPlacementCases() {
        return Stream.of(
            new LegacyPlacementCase("ABOVE is up", "ABOVE", Direction.UP),
            new LegacyPlacementCase("BELOW is down", "BELOW", Direction.DOWN)
        );
    }

    static Stream<UnusableAlignmentCase> unusableAlignmentCases() {
        return Stream.of(
            new UnusableAlignmentCase("a number no alignment uses", "0.3"),
            new UnusableAlignmentCase("text that is not a number", "left"),
            new UnusableAlignmentCase("an empty tag", "")
        );
    }

    /**
     * @param alignment the value of the {@code alignment} tag
     * @return the annotation a legacy element with that alignment and ordinary text reads as
     */
    private static Annotation readAligned(String alignment) {
        var annotation = readAnnotation(ANNOTATION_TEXT, alignment);
        assertThat(annotation).isNotNull();

        return annotation;
    }

    /**
     * @param placement the value of the {@code placement} tag
     * @return the annotation a legacy element with that placement and ordinary text reads as
     */
    private static Annotation readPlaced(String placement) {
        var read = readAnnotationAndOffset(
            ANNOTATION_TEXT, new ChildTag(AnnotationIO.XML_PLACEMENT, placement));
        assertThat(read).isNotNull();

        return read.annotation();
    }

    /**
     * @param text the value of the {@code name} tag
     * @param alignment the value of the {@code alignment} tag, or {@code null} to write no
     *        {@code alignment} tag at all
     * @return the annotation the closing tag answers, or {@code null} when it answers none
     */
    private static @Nullable Annotation readAnnotation(String text, @Nullable String alignment) {
        var read = alignment == null
            ? readAnnotationAndOffset(text)
            : readAnnotationAndOffset(text, new ChildTag(AnnotationIO.XML_ALIGNMENT, alignment));

        return read == null ? null : read.annotation();
    }

    private record ChildTag(String name, String value) {}

    /**
     * Feeds one complete {@code <annotation>} element, tag by tag, the way the SAX handlers in
     * {@link SongIO} and {@link StaffElementIO} do.
     *
     * @param text the value of the {@code name} tag
     * @param otherTags the tags after the {@code name} tag
     * @return the annotation and its offset, or {@code null} when the closing tag answers none
     */
    private static @Nullable ReadAnnotation readAnnotationAndOffset(String text, ChildTag... otherTags) {
        var reader = new AnnotationIO.AnnotationReader();
        reader.startElement11(AnnotationIO.XML_ANNOTATION);

        writeValue(reader, AnnotationIO.XML_NAME, text);

        for (var tag : otherTags) {
            writeValue(reader, tag.name(), tag.value());
        }

        return reader.endElement11(AnnotationIO.XML_ANNOTATION);
    }

    /** Feeds one child tag of the annotation element: open, characters, close. */
    private static void writeValue(AnnotationIO.AnnotationReader reader, String tag, String value) {
        reader.startElement11(tag);
        reader.characters(value.toCharArray(), 0, value.length());
        reader.endElement11(tag);
    }
}
