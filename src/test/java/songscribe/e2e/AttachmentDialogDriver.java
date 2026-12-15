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

import java.util.Arrays;
import java.util.Comparator;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.JComboBox;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JPopupMenuFixture;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.ElementLocation;
import songscribe.dom.StaffElement;
import songscribe.dom.TempoChangeAttachment;
import songscribe.e2e.SongFixture.Place;
import songscribe.hit.HitTarget;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.ui.dialog.AnnotationDialog;
import songscribe.ui.dialog.BeatChangeDialog;
import songscribe.ui.dialog.TempoDialog;

/**
 * Drives the dialogs that edit an attachment: opens one on an element of a fixture through the
 * menu, or on the song's tempo through its mark, and moves one of its controls away from the value
 * it shows and back.
 */
final class AttachmentDialogDriver {

    static final DialogCase ANNOTATION = new DialogCase(
        "annotation",
        () -> Actions.ANNOTATION_ACTION,
        AnnotationDialog.class,
        new UndoLabelKeys(Strings.ACTION_EDIT_OP_ADD_ANNOTATION, Strings.ACTION_EDIT_OP_CHANGE_ANNOTATION),
        element -> {
            var attachment = element.findAttachment(AttachmentKind.ANNOTATION);

            return attachment != null ? attachment.getAnnotation() : null;
        },
        AttachmentDialogDriver::changeAlignment
    );

    static final DialogCase BEAT_CHANGE = new DialogCase(
        "beat change",
        () -> Actions.BEAT_CHANGE_ACTION,
        BeatChangeDialog.class,
        new UndoLabelKeys(Strings.ACTION_EDIT_OP_ADD_BEAT_CHANGE, Strings.ACTION_EDIT_OP_CHANGE_BEAT_CHANGE),
        element -> {
            return element.findAttachment(AttachmentKind.METRONOME) instanceof BeatChangeAttachment attachment
                ? attachment.getBeatChange()
                : null;
        },
        dialog -> changeCombo(dialog, BeatChangeDialog.DURATION_COMBO)
    );

    static final DialogCase TEMPO_CHANGE = new DialogCase(
        "tempo change",
        () -> Actions.TEMPO_CHANGE_ACTION,
        TempoDialog.class,
        new UndoLabelKeys(Strings.ACTION_EDIT_OP_ADD_TEMPO_CHANGE, Strings.ACTION_EDIT_OP_CHANGE_TEMPO_CHANGE),
        element -> {
            return element.findAttachment(AttachmentKind.METRONOME) instanceof TempoChangeAttachment attachment
                ? attachment.getTempo()
                : null;
        },
        dialog -> changeCombo(dialog, TempoDialog.TEMPO_TYPE_COMBO)
    );

    static final CarriedAttachment CARRIED_ANNOTATION = new CarriedAttachment(
        ANNOTATION,
        SongFixture.HAND_PLACED_ANNOTATION,
        SongFixture.HAND_PLACED_ANNOTATION.at(Place.ANNOTATED_NOTE));

    static final CarriedAttachment CARRIED_BEAT_CHANGE = new CarriedAttachment(
        BEAT_CHANGE,
        SongFixture.LENIENT_TUPLETS,
        SongFixture.LENIENT_TUPLETS.at(Place.BEAT_CHANGE_NOTE));

    static final CarriedAttachment CARRIED_TEMPO_CHANGE = new CarriedAttachment(
        TEMPO_CHANGE,
        SongFixture.LENIENT_TUPLETS,
        SongFixture.LENIENT_TUPLETS.at(Place.TEMPO_CHANGE_NOTE));

    /**
     * One kind of attachment and the dialog that edits it.
     *
     * @param description   names the parameterized case
     * @param action        opens the dialog on the selected element. A supplier, because the
     *                      actions exist only once the main window is built
     * @param dialogClass   the dialog the action opens
     * @param undoLabelKeys the string keys of the operations that the dialog records
     * @param valueOf       the value an element carries, or {@code null} when it carries none
     * @param change        moves one control of an open dialog to a value other than the one it
     *                      shows, and answers the gesture that moves it back
     */
    record DialogCase(
        String description,
        Supplier<UIAction> action,
        Class<?> dialogClass,
        UndoLabelKeys undoLabelKeys,
        Function<StaffElement, @Nullable Object> valueOf,
        Function<DialogFixture, Runnable> change
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /**
     * The string keys that name a dialog's operations in the Undo command.
     *
     * @param add    the operation an Add records
     * @param change the operation a changed OK records
     */
    record UndoLabelKeys(String add, String change) {
    }

    /**
     * An attachment of one kind that a fixture carries when it is loaded.
     *
     * @param fixture a song that has a {@link Place#BARE_NOTE}
     * @param carrier the element of {@code fixture} that carries the attachment
     */
    record CarriedAttachment(DialogCase dialogCase, SongFixture fixture, ElementLocation carrier) {

        ElementLocation bare() {
            return fixture.at(Place.BARE_NOTE);
        }

        @Override
        public String toString() {
            return dialogCase.description();
        }
    }

    private final AppDriver app;
    private final ScoreDriver score;
    private final DialogDriver dialogs;
    private final HitRegionDriver hitRegions;

    AttachmentDialogDriver(ScoreDriver score, DialogDriver dialogs, HitRegionDriver hitRegions) {
        app = score.app();
        this.score = score;
        this.dialogs = dialogs;
        this.hitRegions = hitRegions;
    }

    DialogFixture openDialog(DialogCase dialogCase, ElementLocation location) {
        score.selectNote(location);

        return dialogs.awaitDialogFromMenu(dialogCase.action().get(), dialogCase.dialogClass());
    }

    DialogFixture openSongTempo() {
        score.enterSelectMode();
        app.doubleClickAt(hitRegions.screenPointOf(ScoreDriver.FIRST_LINE, new HitTarget.SongTempo()));

        return dialogs.awaitDialog(TempoDialog.class);
    }

    @Nullable Object valueAt(DialogCase dialogCase, ElementLocation location) {
        return GuiActionRunner.execute(() -> dialogCase.valueOf().apply(score.song().elementAt(location)));
    }

    static String modifyLabel() {
        return Strings.get(Strings.LABEL_BUTTON_MODIFY);
    }

    static String selectLongestText(DialogFixture dialog) {
        dialog.button(AnnotationDialog.PRESETS_BUTTON).click();

        var activePopup = dialog.robot().findActivePopupMenu();

        if (activePopup == null) {
            throw new IllegalStateException("The presets button showed no popup menu");
        }

        var popup = new JPopupMenuFixture(dialog.robot(), activePopup);
        var longest = Arrays.stream(popup.menuLabels())
            .max(Comparator.comparingInt(String::length))
            .orElseThrow();
        popup.menuItemWithPath(longest).click();

        var text = dialog.textBox(AnnotationDialog.TEXT_AREA).text();

        if (text == null) {
            throw new IllegalStateException("The annotation text area has no text");
        }

        return text;
    }

    /** Moves the annotation's alignment from left, the fixture's, to right. */
    private static Runnable changeAlignment(DialogFixture dialog) {
        dialog.radioButton(AnnotationDialog.ALIGN_RIGHT_RADIO).click();

        return () -> dialog.radioButton(AnnotationDialog.ALIGN_LEFT_RADIO).click();
    }

    private static Runnable changeCombo(DialogFixture dialog, String comboName) {
        var combo = dialog.comboBox(comboName);
        JComboBox<?> target = combo.target();
        var shown = AppDriver.readOnEventThread(target::getSelectedIndex);
        var count = AppDriver.readOnEventThread(target::getItemCount);

        combo.selectItem((shown + 1) % count);

        return () -> combo.selectItem(shown);
    }
}
