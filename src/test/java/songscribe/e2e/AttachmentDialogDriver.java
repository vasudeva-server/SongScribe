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
import java.util.Objects;
import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.JComboBox;

import org.assertj.swing.core.MouseButton;
import org.assertj.swing.edt.GuiActionRunner;
import org.assertj.swing.fixture.DialogFixture;
import org.assertj.swing.fixture.JPopupMenuFixture;
import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.StaffElement;
import songscribe.dom.TempoChangeAttachment;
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

    /** One line of six eighth notes in two triplets, under a quarter-note beat. */
    static final String LENIENT_TUPLETS = "lenient-tuplets";

    /** Three quarter notes, the second carrying a left-aligned annotation with a user y offset. */
    static final String HAND_PLACED_ANNOTATION = "hand-placed-annotation";

    /** Four notes: 0 has a fermata, 1 an accent, 2 a fall, and 3 the dynamic mf. */
    static final String DECORATED_NOTES = "decorated-notes";

    /**
     * The third note of a line of three, which carries no attachment. Not the first: the song's
     * first element takes no tempo change, because the song's own tempo is in force there.
     */
    static final int BARE_NOTE = 2;

    /** The note of {@value #HAND_PLACED_ANNOTATION} that carries the annotation. */
    static final int ANNOTATED_NOTE = 1;

    /**
     * The first note of the second triplet of {@value #LENIENT_TUPLETS}, which carries no
     * attachment. No later note of a triplet takes a new tempo change or beat change.
     */
    static final int BARE_TRIPLET_START = 3;

    /** The second note of the first triplet of {@value #LENIENT_TUPLETS}, which carries a beat change. */
    static final int BEAT_CHANGE_NOTE = 1;

    /** The second note of the second triplet of {@value #LENIENT_TUPLETS}, which carries a tempo change. */
    static final int TEMPO_CHANGE_NOTE = 4;

    static final DialogCase ANNOTATION = new DialogCase(
        "annotation",
        () -> Actions.ANNOTATION_ACTION,
        AnnotationDialog.class,
        HAND_PLACED_ANNOTATION,
        ANNOTATED_NOTE,
        BARE_NOTE,
        Strings.ACTION_EDIT_OP_ADD_ANNOTATION,
        Strings.ACTION_EDIT_OP_CHANGE_ANNOTATION,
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
        LENIENT_TUPLETS,
        BEAT_CHANGE_NOTE,
        BARE_TRIPLET_START,
        Strings.ACTION_EDIT_OP_ADD_BEAT_CHANGE,
        Strings.ACTION_EDIT_OP_CHANGE_BEAT_CHANGE,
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
        LENIENT_TUPLETS,
        TEMPO_CHANGE_NOTE,
        BARE_TRIPLET_START,
        Strings.ACTION_EDIT_OP_ADD_TEMPO_CHANGE,
        Strings.ACTION_EDIT_OP_CHANGE_TEMPO_CHANGE,
        element -> {
            return element.findAttachment(AttachmentKind.METRONOME) instanceof TempoChangeAttachment attachment
                ? attachment.getTempo()
                : null;
        },
        dialog -> changeCombo(dialog, TempoDialog.TEMPO_TYPE_COMBO)
    );

    /**
     * One kind of attachment, the dialog that edits it, and where a fixture carries one.
     *
     * @param description  names the parameterized case
     * @param action       opens the dialog on the selected element. A supplier, because the
     *                     actions exist only once the main window is built
     * @param dialogClass  the dialog the action opens
     * @param fixture      the fixture whose first line carries one on {@code carrierIndex}
     * @param carrierIndex the element that carries one
     * @param bareIndex    an element of that line that carries none and takes one
     * @param addOpKey     the string key of the operation an Add records
     * @param changeOpKey  the string key of the operation a changed OK records
     * @param valueOf      the value an element carries, or {@code null} when it carries none
     * @param change       moves one control of an open dialog to a value other than the one it
     *                     shows, and answers the gesture that moves it back
     */
    record DialogCase(
        String description,
        Supplier<UIAction> action,
        Class<?> dialogClass,
        String fixture,
        int carrierIndex,
        int bareIndex,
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

    /** Selects an element of the first line and opens the case's dialog on it from the menu. */
    DialogFixture openDialog(DialogCase dialogCase, int elementIndex) {
        score.selectNote(ScoreDriver.FIRST_LINE, elementIndex);
        var action = dialogCase.action().get();

        return dialogs.awaitDialog(
            () -> Objects.requireNonNull(app.findMenuItemForAction(null, action)).doClick(),
            dialogCase.dialogClass());
    }

    /** Opens the tempo dialog on the song's own tempo with a double-click on its mark. */
    DialogFixture openSongTempo() {
        score.performLayout(ScoreDriver.FIRST_LINE);
        score.enterSelectMode();
        app.robot().click(hitRegions.screenPointOf(new HitTarget.SongTempo()), MouseButton.LEFT_BUTTON, AppDriver.DOUBLE_CLICK);

        return dialogs.awaitDialog(TempoDialog.class);
    }

    @Nullable Object valueAt(DialogCase dialogCase, int elementIndex) {
        return GuiActionRunner.execute(
            () -> dialogCase.valueOf().apply(score.song().getLine(ScoreDriver.FIRST_LINE).getElement(elementIndex)));
    }

    static String modifyLabel() {
        return Strings.get(Strings.LABEL_BUTTON_MODIFY);
    }

    /**
     * Chooses the longest item of the annotation dialog's presets menu, and answers the text the
     * text area then shows.
     */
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
