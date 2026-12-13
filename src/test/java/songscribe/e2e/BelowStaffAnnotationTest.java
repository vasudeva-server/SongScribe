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

package songscribe.e2e;

import java.util.Objects;

import org.assertj.swing.edt.GuiActionRunner;
import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.Annotation;
import songscribe.dom.AttachmentKind;
import songscribe.ui.dialog.AnnotationDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.ANNOTATION;
import static songscribe.e2e.AttachmentDialogDriver.selectLongestText;

/**
 * An annotation put below the staff through the annotation dialog moves the next line down to make
 * room for it, and two lines typed in the dialog are saved as two lines. Where the layout places
 * the annotation is unit-tested in {@code AnnotationPlacementTest}.
 */
class BelowStaffAnnotationTest extends E2ETest {

    /** Two lines: the first has a lyric on each of its two notes, the second one note. */
    private static final String FIXTURE = "below-staff-annotation";

    private static final int SECOND_LINE = 1;
    private static final int FIRST_NOTE = 0;

    private static final String FIRST_TYPED_LINE = "dolce";
    private static final String SECOND_TYPED_LINE = "molto espressivo";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final AttachmentDialogDriver attachments = new AttachmentDialogDriver(score, dialogs, hitRegions);

    @Test
    void testABelowStaffAnnotationMovesTheNextLineDown() {
        score.loadFixture(FIXTURE);
        var secondLineTopBefore = lineTopPx(SECOND_LINE);

        putBelowStaffAnnotation(FIRST_NOTE);

        var annotationSs = hitRegions.regionBoundsSs(hitRegions.attachmentTarget(FIRST_NOTE, AttachmentKind.ANNOTATION));
        var annotationHeightPx = Objects.requireNonNull(GuiActionRunner.execute(
            () -> score.layoutRectInLine(score.lineComponentOf(ScoreDriver.FIRST_LINE), annotationSs).height));
        assertThat(lineTopPx(SECOND_LINE) - secondLineTopBefore)
            .as("the second line moves down by at least the annotation's height")
            .isGreaterThanOrEqualTo(annotationHeightPx);
    }

    @Test
    void testTwoLinesTypedWithBelowStaffSelectedAreSavedAsTwoLines() {
        score.loadFixture(FIXTURE);

        var dialog = attachments.openDialog(ANNOTATION, FIRST_NOTE);
        dialog.radioButton(AnnotationDialog.BELOW_STAFF_RADIO).click();
        dialog.textBox(AnnotationDialog.TEXT_AREA).setText(FIRST_TYPED_LINE + "\n" + SECOND_TYPED_LINE);
        dialogs.pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        var saved = attachments.valueAt(ANNOTATION, FIRST_NOTE);
        assertThat(saved).isInstanceOf(Annotation.class);
        assertThat(((Annotation) saved).lines()).containsExactly(FIRST_TYPED_LINE, SECOND_TYPED_LINE);
    }

    /**
     * Puts the longest text the dialog offers below the staff on a note of the first line, and lays
     * out both lines.
     */
    private void putBelowStaffAnnotation(int noteIndex) {
        var dialog = attachments.openDialog(ANNOTATION, noteIndex);
        selectLongestText(dialog);
        dialog.radioButton(AnnotationDialog.BELOW_STAFF_RADIO).click();
        dialogs.pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        score.performLayout(ScoreDriver.FIRST_LINE);
        score.performLayout(SECOND_LINE);
    }

    /** The top of a line, in the coordinates of the viewport's view. */
    private int lineTopPx(int lineIndex) {
        return score.lineBoundsInView(lineIndex).y;
    }
}
