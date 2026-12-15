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

import java.util.stream.Stream;

import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.e2e.AttachmentDialogDriver.CarriedAttachment;

import static org.assertj.core.api.Assertions.assertThat;
import static songscribe.e2e.AttachmentDialogDriver.CARRIED_ANNOTATION;
import static songscribe.e2e.AttachmentDialogDriver.CARRIED_BEAT_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.CARRIED_TEMPO_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.modifyLabel;

/**
 * The open, populate and commit path of the Annotation, Beat Change and Tempo Change dialogs, each
 * opened from the menu on a fixture that loads clean. Only a commit that changes the value writes:
 * it adds exactly one undo step and marks the document modified. Which values count as a change is
 * unit-tested in {@code AttachmentDialogControllerTest}.
 */
class AttachmentDialogCommitTest extends E2ETest {

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
    private final AttachmentDialogDriver attachments =
        new AttachmentDialogDriver(score, dialogs, new HitRegionDriver(score));

    static Stream<CarriedAttachment> carriedAttachments() {
        return Stream.of(CARRIED_ANNOTATION, CARRIED_BEAT_CHANGE, CARRIED_TEMPO_CHANGE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("carriedAttachments")
    void testAnUnchangedOkWritesNothing(CarriedAttachment attachment) {
        score.loadFixture(attachment.fixture());
        var cleanTitle = undo.cleanTitle();
        undo.assertUnmodified(cleanTitle, "the fixture loads clean");

        var dialog = attachments.openDialog(attachment.dialogCase(), attachment.carrier());
        dialogs.button(dialog, modifyLabel()).requireEnabled();
        dialogs.pressButton(dialog, modifyLabel());

        undo.assertUnmodified(cleanTitle, "an unchanged OK writes nothing");
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("carriedAttachments")
    void testAChangedAndRevertedOkWritesNothingAndKeepsTheValue(CarriedAttachment attachment) {
        score.loadFixture(attachment.fixture());
        var cleanTitle = undo.cleanTitle();
        var dialogCase = attachment.dialogCase();
        var carrier = attachment.carrier();
        var carried = attachments.valueAt(dialogCase, carrier);
        assertThat(carried).as("the fixture's element carries one").isNotNull();
        undo.assertUnmodified(cleanTitle, "the fixture loads clean");

        var dialog = attachments.openDialog(dialogCase, carrier);
        dialogCase.change().apply(dialog).run();
        dialogs.button(dialog, modifyLabel()).requireEnabled();
        dialogs.pressButton(dialog, modifyLabel());

        undo.assertUnmodified(cleanTitle, "a changed and reverted OK writes nothing");
        assertThat(attachments.valueAt(dialogCase, carrier)).as("the element keeps its value").isEqualTo(carried);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("carriedAttachments")
    void testAChangedOkAddsOneUndoStepWhichUndoTakesBack(CarriedAttachment attachment) {
        score.loadFixture(attachment.fixture());
        var cleanTitle = undo.cleanTitle();
        var dialogCase = attachment.dialogCase();
        var carrier = attachment.carrier();
        var carried = attachments.valueAt(dialogCase, carrier);
        assertThat(carried).as("the fixture's element carries one").isNotNull();
        undo.assertUnmodified(cleanTitle, "the fixture loads clean");

        var dialog = attachments.openDialog(dialogCase, carrier);
        dialogCase.change().apply(dialog);
        dialogs.button(dialog, modifyLabel()).requireEnabled();
        dialogs.pressButton(dialog, modifyLabel());

        assertThat(attachments.valueAt(dialogCase, carrier)).as("a changed OK commits").isNotEqualTo(carried);
        undo.assertOneUndoStep(dialogCase.undoLabelKeys().change(), cleanTitle);
        assertThat(attachments.valueAt(dialogCase, carrier)).as("Undo restores the value").isEqualTo(carried);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("carriedAttachments")
    void testAnAddOnAnElementCarryingNoneAddsOneUndoStepWhichUndoTakesBack(CarriedAttachment attachment) {
        score.loadFixture(attachment.fixture());
        var cleanTitle = undo.cleanTitle();
        var dialogCase = attachment.dialogCase();
        var bare = attachment.bare();
        undo.assertUnmodified(cleanTitle, "the fixture loads clean");

        var dialog = attachments.openDialog(dialogCase, bare);
        dialogs.pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        assertThat(attachments.valueAt(dialogCase, bare)).as("Add on an element carrying none writes").isNotNull();
        undo.assertOneUndoStep(dialogCase.undoLabelKeys().add(), cleanTitle);
        assertThat(attachments.valueAt(dialogCase, bare)).as("Undo takes the added one away").isNull();
    }
}
