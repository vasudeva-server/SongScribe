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

package songscribe.layout;

import java.awt.geom.Rectangle2D;
import java.util.List;
import java.util.stream.Stream;

import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.UnitTest;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.Direction;
import songscribe.dom.ElementType;
import songscribe.dom.ElementWrite;
import songscribe.dom.StaffElement;
import songscribe.dom.SyllableEnd;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.dom.LyricNotes.syllable;
import static songscribe.dom.SongFactory.lineWithBar;
import static songscribe.dom.SongFactory.songOfLines;
import static songscribe.dom.StaffElementFactory.bar;
import static songscribe.layout.LineLayouts.TOLERANCE_SS;

/**
 * An annotation placed below the staff lies below the line's lyric band, clear of the other
 * below-staff annotations of its line, and the line's height reaches it, whatever its number of
 * lines, and on a bar as on a note. The line's painted bounds also reach the lint squiggle under it, and its spacing does not.
 */
class AnnotationPlacementTest extends UnitTest {

    private static final String LONG_TEXT = "con molto espressione e sentimento";
    private static final String THREE_LINE_TEXT = "con molto\nespressione\ne sentimento";

    private static Stream<String> belowStaffTexts() {
        return Stream.of(LONG_TEXT, THREE_LINE_TEXT);
    }

    @Test
    void testABelowStaffAnnotationLiesBelowTheLyricBand() {
        var note = syllable("na", SyllableEnd.WORD_END);
        var annotation = putBelowStaff(note, Annotation.Alignment.LEFT);

        var result = layOut(note);

        assertLiesBelowTheLyricOf(result, note, annotation);
    }

    @Test
    void testABelowStaffAnnotationPastTheEndOfTheStaffLiesBelowTheLyricBand() {
        var line = LineLayouts.overfullSong(
            fillerCount -> songOfLines(LineLayouts.withFillersInFront(
                List.of(syllable("ma", SyllableEnd.WORD_END)), fillerCount)), 0).getLine(0);
        var last = LineLayouts.lastElementOf(line);
        var annotation = new AnnotationAttachment(
            Annotation.of(LONG_TEXT, Annotation.Alignment.LEFT, Direction.DOWN));
        line.getSong().withModification(
            () -> line.write(last, new ElementWrite.PutAttachment(annotation)));

        var result = LineLayouts.layOut(line);

        assertThat(result.requireElementColumn(last).getXSs())
            .as("the fixture reaches the case only if the last note stands past the end of the staff")
            .isGreaterThan(line.getSong().getLineWidthSs().value());
        assertLiesBelowTheLyricOf(result, last, annotation);
    }

    private static void assertLiesBelowTheLyricOf(
            LayoutResult result, StaffElement note, AnnotationAttachment annotation) {
        var lyricBox = result.getLyricBox(note);
        assertThat(lyricBox).as("the box of the syllable").isNotNull();
        var bandBottomSs = result.lyricBoxRectSs(lyricBox).getMaxY();

        assertThat(inkRectOf(result, annotation).getMinY())
            .isGreaterThanOrEqualTo(bandBottomSs - TOLERANCE_SS);
    }

    @ParameterizedTest
    @MethodSource("belowStaffTexts")
    void testTheLineReachesItsBelowStaffAnnotation(String text) {
        var note = syllable("na", SyllableEnd.WORD_END);
        var annotation = putBelowStaff(note, text, Annotation.Alignment.LEFT);

        var result = layOut(note);

        assertThat(result.belowMidlineSs())
            .isGreaterThanOrEqualTo(inkRectOf(result, annotation).getMaxY() - TOLERANCE_SS);
    }

    @ParameterizedTest
    @MethodSource("songscribe.dom.StaffElementFactory#barTypes")
    void testAnAnnotationOnABarHasAPlaceThatTheLineReaches(ElementType barType) {
        var bar = bar(barType);
        var annotation = putBelowStaff(bar, Annotation.Alignment.LEFT);

        var result = layOut(lineWithBar(bar));

        var annotationRectSs = inkRectOf(result, annotation);
        assertThat(annotationRectSs.isEmpty()).isFalse();
        assertThat(result.belowMidlineSs()).isGreaterThanOrEqualTo(annotationRectSs.getMaxY() - TOLERANCE_SS);
    }

    @Test
    void testTheLinesPaintedBoundsHoldTheSquiggleUnderItsBelowStaffAnnotation() {
        var note = syllable("na", SyllableEnd.WORD_END);
        var annotation = putBelowStaff(note, Annotation.Alignment.LEFT);

        var result = layOut(note);

        assertThat(result.paintBelowMidlineSs()).isGreaterThanOrEqualTo(
            inkRectOf(result, annotation).getMaxY() + AnnotationSquiggle.depthBelowBaselineSs() - TOLERANCE_SS);
    }

    @Test
    void testTheLinesMeasuredContentHoldsNoRoomForTheSquiggle() {
        var note = syllable("na", SyllableEnd.WORD_END);
        var annotation = putBelowStaff(note, Annotation.Alignment.LEFT);

        var result = layOut(note);

        var typeset = result.decorationLayouts().requireAnnotation(annotation);
        var squiggleBottomSs = typeset.ySs() + typeset.content().lastBaselineOffsetSs()
            + AnnotationSquiggle.depthBelowBaselineSs();
        assertThat(result.belowMidlineSs()).isLessThan(squiggleBottomSs);
    }

    @Test
    void testBelowStaffAnnotationsThatOverlapHorizontallyDoNotOverlapVertically() {
        var first = syllable("na", SyllableEnd.WORD_END);
        var second = syllable("ma", SyllableEnd.WORD_END);
        var firstAnnotation = putBelowStaff(first, Annotation.Alignment.LEFT);
        var secondAnnotation = putBelowStaff(second, Annotation.Alignment.RIGHT);

        var result = layOut(first, second);

        var firstRectSs = inkRectOf(result, firstAnnotation);
        var secondRectSs = inkRectOf(result, secondAnnotation);

        assertThat(firstRectSs.getMinX() < secondRectSs.getMaxX() && secondRectSs.getMinX() < firstRectSs.getMaxX())
            .as("the fixture reaches the case only if the annotations overlap horizontally")
            .isTrue();
        assertThat(firstRectSs.intersects(secondRectSs)).isFalse();
    }

    private static AnnotationAttachment putBelowStaff(StaffElement holder, Annotation.Alignment alignment) {
        return putBelowStaff(holder, LONG_TEXT, alignment);
    }

    private static AnnotationAttachment putBelowStaff(
            StaffElement holder, String text, Annotation.Alignment alignment) {
        var attachment = new AnnotationAttachment(Annotation.of(text, alignment, Direction.DOWN));
        ElementWrite.writeDetached(holder, new ElementWrite.PutAttachment(attachment));

        return attachment;
    }

    private static LayoutResult layOut(StaffElement... elements) {
        return layOut(List.of(elements));
    }

    private static LayoutResult layOut(List<StaffElement> elements) {
        return LineLayouts.layOut(songOfLines(elements).getLine(0));
    }

    private static Rectangle2D inkRectOf(LayoutResult result, AnnotationAttachment annotation) {
        return result.decorationLayouts().requireDecorationLayout(annotation).inkRectSs();
    }
}
