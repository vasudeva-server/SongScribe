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

package songscribe.e2e;

import java.awt.geom.Rectangle2D;
import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.Annotation;
import songscribe.dom.AttachmentKind;
import songscribe.hit.HitTarget;
import songscribe.ui.dialog.AnnotationDialog;

import static org.assertj.core.api.Assertions.assertThat;

/**
 * An annotation put below the staff through the annotation dialog sits below the lyrics of its
 * line, clear of the other below-staff annotations of the line, and the next line makes room for
 * it. Where the layout places it is unit-tested in {@code AnnotationPlacementTest}.
 */
class BelowStaffAnnotationTest extends AttachmentDialogE2ETest {

    /** Two lines: the first has a lyric on each of its two notes, the second one note. */
    private static final String FIXTURE = "below-staff-annotation";

    private static final int SECOND_LINE = 1;
    private static final int FIRST_NOTE = 0;
    private static final int SECOND_NOTE = 1;

    private static final String FIRST_TYPED_LINE = "dolce";
    private static final String SECOND_TYPED_LINE = "molto espressivo";

    @Test
    void testABelowStaffAnnotationSitsBelowTheLyricsAndMovesTheNextLineDown() {
        loadFixture(FIXTURE);
        var secondLineTopBefore = lineTopPx(SECOND_LINE);

        putBelowStaffAnnotation(FIRST_NOTE);

        var annotationSs = regionBoundsSs(attachmentTarget(FIRST_NOTE, AttachmentKind.ANNOTATION));
        var lyricBottomsSs = Objects.requireNonNull(GuiActionRunner.execute(() ->
            Objects.requireNonNull(lineComponentOf(LINE).getLayoutResult()).getHitRegistry().regions().stream()
                .filter(region -> region.target() instanceof HitTarget.Lyric)
                .map(region -> region.shapeSs().getBounds2D().getMaxY())
                .toList()));
        assertThat(lyricBottomsSs).as("the line has a lyric region on each note").hasSize(2);
        assertThat(annotationSs.getMinY())
            .as("the top of the annotation is below the bottom of every lyric")
            .isGreaterThan(lyricBottomsSs.stream().mapToDouble(Double::doubleValue).max().orElseThrow());

        var annotationHeightPx = Objects.requireNonNull(GuiActionRunner.execute(
            () -> layoutRectInLine(lineComponentOf(LINE), annotationSs).height));
        assertThat(lineTopPx(SECOND_LINE) - secondLineTopBefore)
            .as("the second line moves down by at least the annotation's height")
            .isGreaterThanOrEqualTo(annotationHeightPx);
    }

    @Test
    void testTwoBelowStaffAnnotationsThatOverlapHorizontallyDoNotOverlap() {
        loadFixture(FIXTURE);

        putBelowStaffAnnotation(FIRST_NOTE);
        putBelowStaffAnnotation(SECOND_NOTE);

        var first = regionBoundsSs(attachmentTarget(FIRST_NOTE, AttachmentKind.ANNOTATION));
        var second = regionBoundsSs(attachmentTarget(SECOND_NOTE, AttachmentKind.ANNOTATION));
        assertThat(overlapHorizontally(first, second)).as("the two annotations overlap horizontally").isTrue();
        assertThat(first.intersects(second)).as("the two annotations do not overlap").isFalse();
    }

    @Test
    void testTwoLinesTypedWithBelowStaffSelectedAreSavedAsTwoLines() {
        loadFixture(FIXTURE);

        var dialog = openDialog(ANNOTATION, FIRST_NOTE);
        dialog.radioButton(AnnotationDialog.BELOW_STAFF_RADIO).click();
        dialog.textBox(AnnotationDialog.TEXT_AREA).setText(FIRST_TYPED_LINE + "\n" + SECOND_TYPED_LINE);
        pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        var saved = valueAt(ANNOTATION, FIRST_NOTE);
        assertThat(saved).isInstanceOf(Annotation.class);
        assertThat(((Annotation) saved).lines()).containsExactly(FIRST_TYPED_LINE, SECOND_TYPED_LINE);
    }

    /**
     * Puts the longest text the dialog offers below the staff on a note of line {@value #LINE}, and
     * lays out both lines.
     */
    private void putBelowStaffAnnotation(int noteIndex) {
        var dialog = openDialog(ANNOTATION, noteIndex);
        selectLongestText(dialog);
        dialog.radioButton(AnnotationDialog.BELOW_STAFF_RADIO).click();
        pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        performLayout(LINE);
        performLayout(SECOND_LINE);
    }

    /** The top of a line, in the coordinates of the viewport's view. */
    private int lineTopPx(int lineIndex) {
        return lineBoundsInView(lineIndex).y;
    }

    private static boolean overlapHorizontally(Rectangle2D first, Rectangle2D second) {
        return first.getMinX() < second.getMaxX() && second.getMinX() < first.getMaxX();
    }
}
