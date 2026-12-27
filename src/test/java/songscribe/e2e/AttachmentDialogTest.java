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

import java.awt.event.KeyEvent;
import java.util.Objects;
import java.util.function.Consumer;
import java.util.stream.Stream;
import javax.swing.KeyStroke;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.Arguments;
import org.junit.jupiter.params.provider.MethodSource;

import songscribe.Strings;
import songscribe.dom.Annotation;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementLocation;
import songscribe.dom.Tuplet;
import songscribe.dom.UserOffset;
import songscribe.e2e.AttachmentDialogDriver.CarriedAttachment;
import songscribe.e2e.AttachmentDialogDriver.DialogCase;
import songscribe.e2e.SongFixture.Place;
import songscribe.ui.dialog.AnnotationDialog;
import songscribe.ui.dialog.TempoDialog;

import static java.util.Objects.requireNonNull;
import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.params.provider.Arguments.arguments;
import static songscribe.e2e.AttachmentDialogDriver.ANNOTATION;
import static songscribe.e2e.AttachmentDialogDriver.BEAT_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.CARRIED_ANNOTATION;
import static songscribe.e2e.AttachmentDialogDriver.CARRIED_BEAT_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.CARRIED_TEMPO_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.TEMPO_CHANGE;
import static songscribe.e2e.AttachmentDialogDriver.modifyLabel;
import static songscribe.e2e.AttachmentDialogDriver.selectLongestText;

/**
 * The Annotation, Beat Change and Tempo Change dialogs, and the marks they write.
 * <p>
 * Each is opened from the menu on a fixture that loads clean. Only a commit that changes the value
 * writes: it adds exactly one undo step and marks the document modified. OK on a tempo change that
 * restates the song's tempo is refused with an alert that gives the reason, keeps the dialog open and
 * leaves the song unchanged. Cancel after a change on the two dialogs that define a beat changes
 * nothing in the song, so no triplet goes and the Messages panel gains no row. The Tempo Change and
 * Beat Change commands follow the mark of the selected note at once: a note holds at most one of the
 * two marks, so the mark it holds disables the command for the other.
 * <p>
 * An annotation that a document placed by hand keeps its user offset when its text is changed in the
 * annotation dialog; that the offset survives a save and a load is unit-tested in
 * {@code MusicXmlAnnotationTest}. An annotation put below the staff moves the next line down to make
 * room for it, and two lines typed in the dialog are kept as two lines; where the layout places the
 * annotation is unit-tested in {@code AnnotationPlacementTest}. Enter in the text of a one-line
 * annotation accepts the dialog. OK after two typed lines are moved above the staff, where an
 * annotation holds one line, saves only the line that shows.
 */
class AttachmentDialogTest extends E2ETest {

    /** The two triplets of {@link SongFixture#LENIENT_TUPLETS}. */
    private static final int FIXTURE_TUPLETS = 2;

    private static final String FIRST_TYPED_LINE = "dolce";

    private static final String SECOND_TYPED_LINE = "molto espressivo";

    private final DialogDriver dialogs = new DialogDriver(app);
    private final UndoDriver undo = new UndoDriver(score);
    private final MessagesPanelDriver messages = new MessagesPanelDriver(score);
    private final HitRegionDriver hitRegions = new HitRegionDriver(score);
    private final AttachmentDialogDriver attachments = new AttachmentDialogDriver(score, dialogs, hitRegions);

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
    void testRemoveClosesTheDialogAndTakesTheMarkOffWhichUndoBringsBack(CarriedAttachment attachment) {
        score.loadFixture(attachment.fixture());
        var cleanTitle = undo.cleanTitle();
        var dialogCase = attachment.dialogCase();
        var carrier = attachment.carrier();
        var carried = attachments.valueAt(dialogCase, carrier);

        var dialog = attachments.openDialog(dialogCase, carrier);
        dialogs.pressButtonWithKey(dialog, Strings.LABEL_BUTTON_REMOVE);

        assertThat(AppDriver.readOnEventThread(dialog.target()::isShowing)).as("Remove closes the dialog").isFalse();
        assertThat(attachments.valueAt(dialogCase, carrier)).as("the mark is gone").isNull();

        undo.undo();

        assertThat(attachments.valueAt(dialogCase, carrier)).as("Undo restores the mark").isEqualTo(carried);
        undo.assertUnmodified(cleanTitle, "one Undo takes the removal back");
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

    @Test
    void testOkOnATempoChangeThatRestatesTheSongsTempoKeepsTheDialogOpenAndTheSongUnchanged() {
        score.loadFixture(SongFixture.THREE_NOTES);
        var cleanTitle = undo.cleanTitle();

        var bareNote = SongFixture.THREE_NOTES.at(Place.BARE_NOTE);
        var dialog = attachments.openDialog(TEMPO_CHANGE, bareNote);

        var alert = dialogs.awaitAlertFromButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        assertThat(dialogs.messageOf(alert))
            .as("the alert gives the reason")
            .contains(Strings.get(Strings.ERROR_TEMPO_CHANGE_REDUNDANT));
        dialogs.dismissAlert(alert);

        assertThat(AppDriver.readOnEventThread(dialog.target()::isShowing)).as("the dialog stays open").isTrue();
        assertThat(attachments.valueAt(TEMPO_CHANGE, bareNote)).as("nothing is written").isNull();
        undo.assertUnmodified(cleanTitle, "the refused OK");

        dialogs.pressCancel(dialog);
    }

    static Stream<CarriedAttachment> beatDefiningCases() {
        return Stream.of(CARRIED_BEAT_CHANGE, CARRIED_TEMPO_CHANGE);
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("beatDefiningCases")
    void testCancelAfterAChangeKeepsEveryTupletAndReportsNoChange(CarriedAttachment attachment) {
        score.loadFixture(attachment.fixture());
        messages.showMessagesPanel();
        var rows = messages.rowCount();

        var dialogCase = attachment.dialogCase();
        var dialog = attachments.openDialog(dialogCase, attachment.carrier());
        dialogCase.change().apply(dialog);
        dialogs.pressCancel(dialog);

        assertUnchanged(rows, "Cancel after a change");
    }

    private void assertUnchanged(int rows, String route) {
        assertThat(tupletCount()).as(route + " keeps every triplet").isEqualTo(FIXTURE_TUPLETS);
        assertThat(messages.rowCount()).as(route + " adds no row to the Messages panel").isEqualTo(rows);
        assertThat(undo.canUndo()).as(route + " adds no undo step").isFalse();
    }

    private int tupletCount() {
        return AppDriver.readOnEventThread(
            () -> score.song().getLine(ScoreDriver.FIRST_LINE).spanRegistry().findSpans(Tuplet.class).size());
    }

    /**
     * The Tempo Change dialog opens on the song's tempo, which it refuses to add as a change, so a
     * tempo change is added after the speed moves. The Beat Change dialog opens on a change.
     */
    static Stream<Arguments> addedAndOther() {
        Consumer<DialogFixture> speedUp = dialog -> dialog.spinner(TempoDialog.TEMPO_SPINNER).increment();
        Consumer<DialogFixture> asOpened = dialog -> {};

        return Stream.of(
            arguments(TEMPO_CHANGE, BEAT_CHANGE, speedUp),
            arguments(BEAT_CHANGE, TEMPO_CHANGE, asOpened));
    }

    @ParameterizedTest(name = "{0}")
    @MethodSource("addedAndOther")
    void testAddingOneMarkDisablesTheOthersCommandAtOnceAndUndoEnablesIt(
        DialogCase added, DialogCase other, Consumer<DialogFixture> changeTheOpenedValue
    ) {
        score.loadFixture(SongFixture.THREE_NOTES);
        var bareNote = SongFixture.THREE_NOTES.at(Place.BARE_NOTE);
        score.selectNote(bareNote);
        assertThat(app.isEnabled(added.action().get())).as("a bare note enables " + added).isTrue();
        assertThat(app.isEnabled(other.action().get())).as("a bare note enables " + other).isTrue();

        var dialog = attachments.openDialog(added, bareNote);
        changeTheOpenedValue.accept(dialog);
        dialogs.pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        assertThat(attachments.valueAt(added, bareNote)).as("the note holds the " + added).isNotNull();
        assertThat(app.isEnabled(added.action().get())).as("the command that edits the mark stays enabled")
            .isTrue();
        assertThat(app.isEnabled(other.action().get())).as("the mark disables " + other).isFalse();

        undo.undo();

        assertThat(attachments.valueAt(added, bareNote)).as("Undo takes the " + added + " away").isNull();
        assertThat(app.isEnabled(other.action().get())).as("Undo enables " + other).isTrue();
    }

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

    @Test
    void testABelowStaffAnnotationMovesTheNextLineDown() {
        score.loadFixture(SongFixture.BELOW_STAFF_ANNOTATION);
        var secondLineTopBefore = lineTopViewPx(ScoreDriver.SECOND_LINE);

        var note = SongFixture.BELOW_STAFF_ANNOTATION.at(Place.FIRST_NOTE);
        putBelowStaffAnnotation(note);

        var annotationBottomRelativeToLineViewPx = AppDriver.readOnEventThread(() -> {
            var annotation = requireNonNull(
                score.song().elementAt(note).findAttachment(AttachmentKind.ANNOTATION), "the note holds no annotation");
            var layoutResult = score.lineComponentOf(ScoreDriver.FIRST_LINE).requireLayoutResult();
            var annotationLayout = layoutResult.decorationLayouts().requireAnnotation(annotation);

            var box = score.layoutRectInLine(
                score.lineComponentOf(ScoreDriver.FIRST_LINE), annotationLayout.inkRectSs());

            return box.y + box.height;
        });
        var annotationBottomViewPx = lineTopViewPx(ScoreDriver.FIRST_LINE) + annotationBottomRelativeToLineViewPx;
        var secondLineTopAfter = lineTopViewPx(ScoreDriver.SECOND_LINE);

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

    @Test
    void testOkAfterTwoLinesAreMovedAboveTheStaffSavesOnlyTheLineThatShows() {
        score.loadFixture(SongFixture.THREE_NOTES);

        var note = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        var dialog = attachments.openDialog(ANNOTATION, note);
        dialog.radioButton(AnnotationDialog.BELOW_STAFF_RADIO).click();
        dialog.textBox(AnnotationDialog.TEXT_AREA).setText(FIRST_TYPED_LINE + "\n" + SECOND_TYPED_LINE);
        dialog.radioButton(AnnotationDialog.ABOVE_STAFF_RADIO).click();
        dialog.textBox(AnnotationDialog.TEXT_AREA).requireText(FIRST_TYPED_LINE);
        dialogs.pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));

        var saved = attachments.valueAt(ANNOTATION, note);
        assertThat(saved).isInstanceOf(Annotation.class);
        assertThat(((Annotation) saved).lines()).containsExactly(FIRST_TYPED_LINE);
    }

    @Test
    void testEnterInAOneLineAnnotationAcceptsTheDialog() {
        score.loadFixture(SongFixture.THREE_NOTES);

        var note = SongFixture.THREE_NOTES.at(Place.FIRST_NOTE);
        var dialog = attachments.openDialog(ANNOTATION, note);
        dialog.radioButton(AnnotationDialog.BELOW_STAFF_RADIO).requireNotSelected();
        var textArea = dialog.textBox(AnnotationDialog.TEXT_AREA);
        dialogs.enterText(textArea, FIRST_TYPED_LINE);
        GuiActionRunner.execute(
            () -> dialogs.dispatchKey(textArea.target(), KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, 0)));
        app.robot().waitForIdle();
        app.pause();

        assertThat(AppDriver.readOnEventThread(dialog.target()::isShowing)).as("Enter accepts the dialog").isFalse();
        var saved = attachments.valueAt(ANNOTATION, note);
        assertThat(saved).isInstanceOf(Annotation.class);
        assertThat(((Annotation) saved).lines()).containsExactly(FIRST_TYPED_LINE);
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
