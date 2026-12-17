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

import org.junit.jupiter.api.Test;

import songscribe.dom.AnnotationAttachment;
import songscribe.dom.AttachmentKind;
import songscribe.dom.UserOffset;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.dialog.AnnotationDialog;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.modifyLabel;
import static songscribe.e2e.AttachmentDialogDriver.selectLongestText;

/**
 * An annotation that a document placed by hand keeps its user offset when its text is changed in
 * the annotation dialog, rather than taking the position the layout computes. That the offset
 * survives a save and a load is unit-tested in {@code MusicXmlAnnotationTest}.
 */
class AnnotationDialogKeepsOffsetTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);

    @Test
    void testAHandPlacedAnnotationEditedInTheDialogKeepsItsOffsetAndStaysSelected() {
        score.loadFixture(SongFixture.HAND_PLACED_ANNOTATION);
        var placed = offset();
        var original = annotation().getAnnotation().text();
        var annotatedNote = SongFixture.HAND_PLACED_ANNOTATION.at(Place.ANNOTATED_NOTE);
        var target = hitRegions.selectDecoration(
            ScoreDriver.FIRST_LINE, hitRegions.attachmentTarget(annotatedNote, AttachmentKind.ANNOTATION));

        app.doubleClickAt(hitRegions.screenPointOf(ScoreDriver.FIRST_LINE, target));
        var dialog = dialogs.awaitDialog(AnnotationDialog.class);
        var text = selectLongestText(dialog);
        assertThat(text).as("the dialog offers a text other than the fixture's").isNotEqualTo(original);
        dialogs.pressButton(dialog, modifyLabel());

        assertThat(annotation().getAnnotation().text()).as("the annotation holds the new text").isEqualTo(text);
        assertThat(offset()).as("the annotation keeps its offset").isEqualTo(placed);
        assertThat(hitRegions.selectedTarget()).as("the annotation stays selected").isEqualTo(target);
    }

    private UserOffset offset() {
        return annotation().getUserOffset();
    }

    private AnnotationAttachment annotation() {
        var annotatedNote = SongFixture.HAND_PLACED_ANNOTATION.at(Place.ANNOTATED_NOTE);

        return AppDriver.readOnEventThread(() -> Objects.requireNonNull(
            score.song().elementAt(annotatedNote).findAttachment(AttachmentKind.ANNOTATION)));
    }
}
