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

import org.junit.jupiter.api.Test;

import songscribe.Strings;
import songscribe.dom.Annotation;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementLocation;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.dialog.AnnotationDialog;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.ANNOTATION;
import static songscribe.e2e.AttachmentDialogDriver.selectLongestText;

/**
 * An annotation put below the staff through the annotation dialog moves the next line down to make
 * room for it, and two lines typed in the dialog are kept as two lines. Where the layout places
 * the annotation is unit-tested in {@code AnnotationPlacementTest}.
 */
class BelowStaffAnnotationTest extends E2ETest {

    private static final int SECOND_LINE = 1;

    private static final String FIRST_TYPED_LINE = "dolce";
    private static final String SECOND_TYPED_LINE = "molto espressivo";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final AttachmentDialogDriver attachments = new AttachmentDialogDriver(score, dialogs, hitRegions);

    @Test
    void testABelowStaffAnnotationMovesTheNextLineDown() {
        score.loadFixture(SongFixture.BELOW_STAFF_ANNOTATION);
        var secondLineTopBefore = lineTopViewPx(SECOND_LINE);

        var note = SongFixture.BELOW_STAFF_ANNOTATION.at(Place.FIRST_NOTE);
        putBelowStaffAnnotation(note);

        var annotationBottomRelativeToLineViewPx = AppDriver.readOnEventThread(() -> {
            var annotation = requireNonNull(
                score.song().elementAt(note).findAttachment(AttachmentKind.ANNOTATION), "the note holds no annotation");
            var layoutResult = score.lineComponentOf(ScoreDriver.FIRST_LINE).requireLayoutResult();
            var annotationLayout = requireNonNull(
                layoutResult.decorationLayouts().getDecorationLayout(annotation), "the layout draws no annotation");

            var box = score.layoutRectInLine(
                score.lineComponentOf(ScoreDriver.FIRST_LINE), annotationLayout.inkRectSs());

            return box.y + box.height;
        });
        var annotationBottomViewPx = lineTopViewPx(ScoreDriver.FIRST_LINE) + annotationBottomRelativeToLineViewPx;
        var secondLineTopAfter = lineTopViewPx(SECOND_LINE);

        assertThat(secondLineTopAfter)
            .as("the second line moves down")
            .isGreaterThan(secondLineTopBefore);
        assertThat(annotationBottomViewPx)
            .as("the annotation's box ends above the top of the second line")
            .isLessThanOrEqualTo(secondLineTopAfter);
    }

    @Test
    void testTwoLinesTypedWithBelowStaffSelectedAreKeptAsTwoLines() {
        score.loadFixture(SongFixture.BELOW_STAFF_ANNOTATION);

        var note = SongFixture.BELOW_STAFF_ANNOTATION.at(Place.FIRST_NOTE);
        var dialog = attachments.openDialog(ANNOTATION, note);
        dialog.radioButton(AnnotationDialog.BELOW_STAFF_RADIO).click();
        dialog.textBox(AnnotationDialog.TEXT_AREA).setText(FIRST_TYPED_LINE + "\n" + SECOND_TYPED_LINE);
        dialogs.pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        var saved = attachments.valueAt(ANNOTATION, note);
        assertThat(saved).isInstanceOf(Annotation.class);
        assertThat(((Annotation) saved).lines()).containsExactly(FIRST_TYPED_LINE, SECOND_TYPED_LINE);
    }

    /** Puts the longest text the dialog offers below the staff on a note. */
    private void putBelowStaffAnnotation(ElementLocation noteLocation) {
        var dialog = attachments.openDialog(ANNOTATION, noteLocation);
        selectLongestText(dialog);
        dialog.radioButton(AnnotationDialog.BELOW_STAFF_RADIO).click();
        dialogs.pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

    }

    /** The top of a line, in the coordinates of the viewport's view. */
    private int lineTopViewPx(int lineIndex) {
        return score.lineBoundsInView(lineIndex).y;
    }
}
