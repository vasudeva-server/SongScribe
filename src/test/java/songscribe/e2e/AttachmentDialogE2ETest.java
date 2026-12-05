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
import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.JComboBox;

import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.AnnotationAttachment;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.StaffElement;
import songscribe.dom.TempoChangeAttachment;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.ui.dialog.AnnotationDialog;
import songscribe.ui.dialog.BeatChangeDialog;
import songscribe.ui.dialog.TempoChangeDialog;

/**
 * Opens an attachment dialog on an element of a fixture through the menu, and drives one of its
 * controls away from the value the element carries and back.
 */
abstract class AttachmentDialogE2ETest extends MessagesPanelE2ETest {

    /** One line of six eighth notes in two triplets, under a quarter-note beat. */
    protected static final String LENIENT_TUPLETS = "lenient-tuplets";

    /** Three quarter notes, the second carrying a left-aligned annotation with a user y offset. */
    protected static final String HAND_PLACED_ANNOTATION = "hand-placed-annotation";

    /**
     * The third note of each fixture, which carries no attachment. Not the first: the song's
     * first element takes no tempo change, because Song Settings edits the song's own tempo.
     */
    protected static final int BARE_NOTE = 2;

    /** The note of {@value #HAND_PLACED_ANNOTATION} that carries the annotation. */
    protected static final int ANNOTATED_NOTE = 1;

    /** The second note of the first triplet of {@value #LENIENT_TUPLETS}, which carries a beat change. */
    private static final int BEAT_CHANGE_NOTE = 1;

    /** The second note of the second triplet of {@value #LENIENT_TUPLETS}, which carries a tempo change. */
    private static final int TEMPO_CHANGE_NOTE = 4;

    protected static final AttachmentKind ANNOTATION = new AttachmentKind(
        "annotation",
        () -> Actions.ANNOTATION_ACTION,
        AnnotationDialog.class,
        HAND_PLACED_ANNOTATION,
        ANNOTATED_NOTE,
        Strings.ACTION_EDIT_OP_ADD_ANNOTATION,
        Strings.ACTION_EDIT_OP_CHANGE_ANNOTATION,
        element -> {
            var attachment = element.findAttachment(AnnotationAttachment.class);

            return attachment != null ? attachment.getAnnotation() : null;
        },
        AttachmentDialogE2ETest::changeAlignment
    );

    protected static final AttachmentKind BEAT_CHANGE = new AttachmentKind(
        "beat change",
        () -> Actions.BEAT_CHANGE_ACTION,
        BeatChangeDialog.class,
        LENIENT_TUPLETS,
        BEAT_CHANGE_NOTE,
        Strings.ACTION_EDIT_OP_ADD_BEAT_CHANGE,
        Strings.ACTION_EDIT_OP_CHANGE_BEAT_CHANGE,
        element -> {
            var attachment = element.findAttachment(BeatChangeAttachment.class);

            return attachment != null ? attachment.getBeatChange() : null;
        },
        dialog -> changeCombo(dialog, BeatChangeDialog.DURATION_COMBO)
    );

    protected static final AttachmentKind TEMPO_CHANGE = new AttachmentKind(
        "tempo change",
        () -> Actions.TEMPO_CHANGE_ACTION,
        TempoChangeDialog.class,
        LENIENT_TUPLETS,
        TEMPO_CHANGE_NOTE,
        Strings.ACTION_EDIT_OP_ADD_TEMPO_CHANGE,
        Strings.ACTION_EDIT_OP_CHANGE_TEMPO_CHANGE,
        element -> {
            var attachment = element.findAttachment(TempoChangeAttachment.class);

            return attachment != null ? attachment.getTempo() : null;
        },
        dialog -> changeCombo(dialog, TempoChangeDialog.TEMPO_TYPE_COMBO)
    );

    /**
     * One kind of attachment, the dialog that edits it, and where a fixture carries one.
     *
     * @param description  names the parameterized case
     * @param action       opens the dialog on the selected element. A supplier, because the
     *                     actions exist only once the main window is built
     * @param dialogClass  the dialog the action opens
     * @param fixture      the fixture whose line {@value #LINE} carries one on {@code carrierIndex}
     * @param carrierIndex the element that carries one
     * @param addOpKey     the string key of the operation an Add records
     * @param changeOpKey  the string key of the operation a changed OK records
     * @param valueOf      the value an element carries, or {@code null} when it carries none
     * @param change       moves one control of an open dialog to a value other than the one it
     *                     shows, and answers the gesture that moves it back
     */
    protected record AttachmentKind(
        String description,
        Supplier<UIAction> action,
        Class<?> dialogClass,
        String fixture,
        int carrierIndex,
        String addOpKey,
        String changeOpKey,
        Function<StaffElement, @Nullable Object> valueOf,
        Function<DialogFixture, Runnable> change
    ) {

        @Override
        public String toString() {
            return description;
        }
    }

    /** Selects an element of line {@value #LINE} and opens the kind's dialog on it from the menu. */
    protected DialogFixture openDialog(AttachmentKind kind, int elementIndex) {
        selectNote(LINE, elementIndex);
        var action = kind.action().get();

        return awaitDialog(
            () -> Objects.requireNonNull(findMenuItemForAction(null, action)).doClick(),
            kind.dialogClass());
    }

    protected @Nullable Object valueAt(AttachmentKind kind, int elementIndex) {
        return GuiActionRunner.execute(() -> kind.valueOf().apply(song().getLine(LINE).getElement(elementIndex)));
    }

    protected static String modifyLabel() {
        return Strings.get(Strings.LABEL_BUTTON_MODIFY);
    }

    /** Moves the annotation's alignment from left, the fixture's, to right. */
    private static Runnable changeAlignment(DialogFixture dialog) {
        dialog.radioButton(AnnotationDialog.ALIGN_RIGHT_RADIO).click();

        return () -> dialog.radioButton(AnnotationDialog.ALIGN_LEFT_RADIO).click();
    }

    /** Selects the item after the one the combo shows, wrapping at the end. */
    private static Runnable changeCombo(DialogFixture dialog, String comboName) {
        var combo = dialog.comboBox(comboName);
        JComboBox<?> target = combo.target();
        var shown = Objects.requireNonNull(GuiActionRunner.execute(target::getSelectedIndex));
        var count = Objects.requireNonNull(GuiActionRunner.execute(target::getItemCount));

        combo.selectItem((shown + 1) % count);

        return () -> combo.selectItem(shown);
    }
}
