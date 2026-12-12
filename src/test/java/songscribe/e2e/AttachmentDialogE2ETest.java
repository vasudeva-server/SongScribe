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

import java.awt.Point;
import java.awt.geom.Rectangle2D;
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
import songscribe.dom.ArticulationType;
import songscribe.dom.AttachmentKind;
import songscribe.dom.BeatChangeAttachment;
import songscribe.dom.BeatUnit;
import songscribe.dom.NoteElement;
import songscribe.dom.StaffElement;
import songscribe.dom.TempoChangeAttachment;
import songscribe.hit.HitTarget;
import songscribe.ui.action.Actions;
import songscribe.ui.action.UIAction;
import songscribe.ui.dialog.AnnotationDialog;
import songscribe.ui.dialog.BeatChangeDialog;
import songscribe.ui.dialog.TempoDialog;

/**
 * Opens an attachment dialog on an element of a fixture through the menu, and drives one of its
 * controls away from the value the element carries and back. Finds a decoration of line
 * {@value #LINE} through its hit region, and selects it with a click.
 */
abstract class AttachmentDialogE2ETest extends MessagesPanelE2ETest {

    /** One line of six eighth notes in two triplets, under a quarter-note beat. */
    protected static final String LENIENT_TUPLETS = "lenient-tuplets";

    /** Three quarter notes, the second carrying a left-aligned annotation with a user y offset. */
    protected static final String HAND_PLACED_ANNOTATION = "hand-placed-annotation";

    /**
     * The third note of a line of three, which carries no attachment. Not the first: the song's
     * first element takes no tempo change, because the song's own tempo is in force there.
     */
    protected static final int BARE_NOTE = 2;

    /** The note of {@value #HAND_PLACED_ANNOTATION} that carries the annotation. */
    protected static final int ANNOTATED_NOTE = 1;

    /** The one note that {@link #buildANoteWith} inserts. */
    protected static final int DECORATED_NOTE = 0;

    /**
     * The first note of the second triplet of {@value #LENIENT_TUPLETS}, which carries no
     * attachment. No later note of a triplet takes a new tempo change or beat change.
     */
    protected static final int BARE_TRIPLET_START = 3;

    /** The second note of the first triplet of {@value #LENIENT_TUPLETS}, which carries a beat change. */
    protected static final int BEAT_CHANGE_NOTE = 1;

    /** The second note of the second triplet of {@value #LENIENT_TUPLETS}, which carries a tempo change. */
    protected static final int TEMPO_CHANGE_NOTE = 4;

    protected static final DialogCase ANNOTATION = new DialogCase(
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
        AttachmentDialogE2ETest::changeAlignment
    );

    protected static final DialogCase BEAT_CHANGE = new DialogCase(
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

    protected static final DialogCase TEMPO_CHANGE = new DialogCase(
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
     * @param fixture      the fixture whose line {@value #LINE} carries one on {@code carrierIndex}
     * @param carrierIndex the element that carries one
     * @param bareIndex    an element of that line that carries none and takes one
     * @param addOpKey     the string key of the operation an Add records
     * @param changeOpKey  the string key of the operation a changed OK records
     * @param valueOf      the value an element carries, or {@code null} when it carries none
     * @param change       moves one control of an open dialog to a value other than the one it
     *                     shows, and answers the gesture that moves it back
     */
    protected record DialogCase(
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

    /** Selects an element of line {@value #LINE} and opens the case's dialog on it from the menu. */
    protected DialogFixture openDialog(DialogCase dialogCase, int elementIndex) {
        selectNote(LINE, elementIndex);
        var action = dialogCase.action().get();

        return awaitDialog(
            () -> Objects.requireNonNull(findMenuItemForAction(null, action)).doClick(),
            dialogCase.dialogClass());
    }

    /** Sets the beat and the speed that an open tempo dialog shows. */
    protected static void fillTempo(DialogFixture dialog, BeatUnit beat, int bpm) {
        dialog.comboBox(TempoDialog.TEMPO_TYPE_COMBO).selectItem(beat.ordinal());
        dialog.spinner(TempoDialog.TEMPO_SPINNER).select(bpm);
    }

    /** Adds a tempo change, which must not be redundant, to an element of line {@value #LINE}. */
    protected void addTempoChange(int elementIndex, BeatUnit beat, int bpm) {
        var dialog = openDialog(TEMPO_CHANGE, elementIndex);
        fillTempo(dialog, beat, bpm);
        pressButton(dialog, Strings.get(Strings.LABEL_BUTTON_ADD));
    }

    /** Opens the tempo dialog on the song's own tempo with a double-click on its mark. */
    protected DialogFixture openSongTempo() {
        performLayout(LINE);
        enterSelectMode();
        robot.click(screenPointOf(new HitTarget.SongTempo()), MouseButton.LEFT_BUTTON, DOUBLE_CLICK);

        return awaitDialog(TempoDialog.class);
    }

    protected @Nullable Object valueAt(DialogCase dialogCase, int elementIndex) {
        return GuiActionRunner.execute(() -> dialogCase.valueOf().apply(song().getLine(LINE).getElement(elementIndex)));
    }

    protected static String modifyLabel() {
        return Strings.get(Strings.LABEL_BUTTON_MODIFY);
    }

    /**
     * Chooses the longest item of the annotation dialog's presets menu, and answers the text the
     * text area then shows.
     */
    protected static String selectLongestText(DialogFixture dialog) {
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

    /**
     * Builds line {@value #LINE} as one quarter note, selects it, and applies {@code decoration}
     * to it.
     */
    protected void buildANoteWith(UIAction decoration) {
        resetSong();
        buildNotes(Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE);
        selectNote(LINE, DECORATED_NOTE);
        clickAction(decoration);
    }

    /** Builds line {@value #LINE} as three quarter notes, so {@link #BARE_NOTE} is the last. */
    protected void buildThreeNotes() {
        resetSong();
        buildNotes(Actions.QUARTER_NOTE_ACTION, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE, MIDDLE_STAFF_LINE);
    }

    protected HitTarget.Attachment attachmentTarget(int elementIndex, AttachmentKind<?> kind) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> new HitTarget.Attachment(song().getLine(LINE).getElement(elementIndex), kind)));
    }

    protected HitTarget.Articulation articulationTarget(int noteIndex, ArticulationType type) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> new HitTarget.Articulation((NoteElement) song().getLine(LINE).getElement(noteIndex), type)));
    }

    protected HitTarget.Slide slideTarget(int noteIndex) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> new HitTarget.Slide((NoteElement) song().getLine(LINE).getElement(noteIndex))));
    }

    /** Lays out line {@value #LINE} and selects {@code target} with a click on its region. */
    protected <T extends HitTarget.Selectable> T selectDecoration(T target) {
        performLayout(LINE);
        enterSelectMode();
        clickAt(screenPointOf(target));

        return target;
    }

    /** The screen point at the center of {@code target}'s region on line {@value #LINE}. */
    protected Point screenPointOf(HitTarget target) {
        return Objects.requireNonNull(GuiActionRunner.execute(
            () -> layoutCenterOnScreen(lineComponentOf(LINE), regionBoundsSsOnEventThread(target))));
    }

    /**
     * The bounds of {@code target}'s region on line {@value #LINE}, in the layout's line-local,
     * midline-relative staff spaces.
     */
    protected Rectangle2D regionBoundsSs(HitTarget target) {
        return Objects.requireNonNull(GuiActionRunner.execute(() -> regionBoundsSsOnEventThread(target)));
    }

    protected HitTarget.@Nullable Selectable selectedTarget() {
        return GuiActionRunner.execute(() -> scoreView().getSelectionCoordinator().getSelectedTarget());
    }

    /** Call it on the event thread. */
    private Rectangle2D regionBoundsSsOnEventThread(HitTarget target) {
        var layoutResult = Objects.requireNonNull(lineComponentOf(LINE).getLayoutResult());

        return layoutResult.getHitRegistry().regions().stream()
            .filter(candidate -> candidate.target().equals(target))
            .findFirst()
            .orElseThrow(() -> new AssertionError("the layout holds no region for " + target))
            .shapeSs()
            .getBounds2D();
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
