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

package songscribe.ui.action;

import java.awt.event.ActionEvent;
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.dom.Accidental;
import songscribe.dom.ChainedAccidental;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.OpName;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.ui.component.MainFrame;
import songscribe.ui.playback.MidiController;
import songscribe.ui.playback.NotePreview;

/**
 * The toolbar control for one accidental. The song's chain walk, not this action, decides what is
 * written.
 *
 * <p>Selected and enabled state follow the note's {@link ChainedAccidental}, with {@code a} this
 * action's accidental, {@code s} the note's sounding alteration and {@code k} the key's alteration
 * for the note's pitch class at the note:
 *
 * <table>
 *   <tr><th>state</th><th>selected ({@link #matchesElement})</th><th>enabled ({@link #canToggle})</th></tr>
 *   <tr><td>{@code IN_KEY}</td><td>{@code false}</td><td>{@code a != k}</td></tr>
 *   <tr><td>{@code ANCHOR}</td><td>{@code a == s}</td><td>{@code a != k}</td></tr>
 *   <tr><td>{@code REPETITION}</td><td>{@code a == s}</td><td>{@code a != s}</td></tr>
 *   <tr><td>{@code IMPLICIT}</td><td>{@code a == s}</td><td>{@code a != s}</td></tr>
 *   <tr><td>{@code CANCEL}</td><td>{@code a == s}</td><td>{@code a != s}</td></tr>
 * </table>
 */
// Widens: the accidental glyph is drawn to the left of the notehead, inside the note's column.
public final class AccidentalAction extends NoteOnlyAction implements UIAction.WidensColumn<NoteElement> {

    /**
     * Live during a grace note entry, where no staff selection is possible, so the toggle only decorates
     * the preview.
     */
    static final Flag[] ACCIDENTAL_FLAGS = withFlags(
        NoteOnlyAction.FLAGS,
        Flag.REQUIRES_OPTIONAL_SINGLE_SELECTION,
        Flag.ENABLED_DURING_GRACE_ENTRY
    );

    public static final int ICON_SIZE_PT = 18;

    private final Accidental accidental;

    public static AccidentalAction createFlatAction(MainFrame mainFrame) {
        return new AccidentalAction(
            mainFrame,
            Accidental.FLAT,
            presentation(Accidental.FLAT).withCommand("flat").withTooltip(Strings.get(Strings.ACTION_ACCIDENTAL_FLAT_TOOLTIP)),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_FLAT)
        );
    }

    public static AccidentalAction createDoubleFlatAction(MainFrame mainFrame) {
        return new AccidentalAction(
            mainFrame,
            Accidental.DOUBLE_FLAT,
            presentation(Accidental.DOUBLE_FLAT)
                .withCommand("double-flat")
                .withTooltip(Strings.get(Strings.ACTION_ACCIDENTAL_DOUBLE_FLAT_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.SHIFT_DOWN_MASK)),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_DOUBLE_FLAT)
        );
    }

    public static AccidentalAction createNaturalAction(MainFrame mainFrame) {
        return new AccidentalAction(
            mainFrame,
            Accidental.NATURAL,
            presentation(Accidental.NATURAL)
                .withCommand("natural")
                .withTooltip(Strings.get(Strings.ACTION_ACCIDENTAL_NATURAL_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_N, 0)),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_NATURAL)
        );
    }

    public static AccidentalAction createSharpAction(MainFrame mainFrame) {
        return new AccidentalAction(
            mainFrame,
            Accidental.SHARP,
            presentation(Accidental.SHARP).withCommand("sharp").withTooltip(Strings.get(Strings.ACTION_ACCIDENTAL_SHARP_TOOLTIP)),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_SHARP)
        );
    }

    public static AccidentalAction createDoubleSharpAction(MainFrame mainFrame) {
        return new AccidentalAction(
            mainFrame,
            Accidental.DOUBLE_SHARP,
            presentation(Accidental.DOUBLE_SHARP).withCommand("double-sharp").withTooltip(Strings.get(Strings.ACTION_ACCIDENTAL_DOUBLE_SHARP_TOOLTIP)),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_DOUBLE_SHARP)
        );
    }

    /**
     * Shared with every control that shows an accidental, so none draws a sign differently.
     */
    public static String iconText(Accidental accidental) {
        return switch (accidental) {
            case FLAT -> "@\uF388";
            case DOUBLE_FLAT -> "@\uF389";
            case NATURAL -> "@\uF387";
            case SHARP -> "@\uF386";
            case DOUBLE_SHARP -> "@\uF38A";
        };
    }

    public static String nameKey(Accidental accidental) {
        return switch (accidental) {
            case FLAT -> Strings.ACTION_ACCIDENTAL_FLAT;
            case DOUBLE_FLAT -> Strings.ACTION_ACCIDENTAL_DOUBLE_FLAT;
            case NATURAL -> Strings.ACTION_ACCIDENTAL_NATURAL;
            case SHARP -> Strings.ACTION_ACCIDENTAL_SHARP;
            case DOUBLE_SHARP -> Strings.ACTION_ACCIDENTAL_DOUBLE_SHARP;
        };
    }

    private static ActionPresentation presentation(Accidental accidental) {
        return ActionPresentation.named(Strings.get(nameKey(accidental))).withIcon(iconText(accidental), ICON_SIZE_PT);
    }

    private AccidentalAction(
        MainFrame mainFrame,
        Accidental accidental,
        ActionPresentation presentation,
        OpName undoOpName
    ) {
        super(mainFrame, presentation, ACCIDENTAL_FLAGS);
        this.accidental = accidental;
        setUndoOpName(undoOpName);
    }

    public Accidental getAccidental() {
        return accidental;
    }

    /**
     * Whether this action's accidental is the one {@code element} sounds, by the table in the
     * class Javadoc: never for an {@code IN_KEY} note, whose sounding is its key's.
     *
     * @param element a stamped note
     * @return {@code true} when this action shows as selected for the note
     * @throws IllegalStateException unless the walk has decided the note
     */
    @Override
    public boolean matchesElement(NoteElement element) {
        var chained = element.chainedAccidental();

        return switch (chained.type()) {
            case IN_KEY -> false;
            case ANCHOR, REPETITION, IMPLICIT, CANCEL -> accidental == chained.sounding();
        };
    }

    /**
     * Whether pressing this action on the note at {@code index} would change what it sounds, by
     * the table in the class Javadoc: an {@code IN_KEY} or {@code ANCHOR} note admits every
     * accidental but its key's, and any other note admits every accidental but its own.
     *
     * @param line    the line holding the note
     * @param index   the note's index in {@code line}
     * @param element the note at {@code index}, a stamped note
     * @return {@code true} when the toggle is allowed
     * @throws IllegalStateException unless the walk has decided the note
     */
    @Override
    public boolean canToggle(Line line, int index, NoteElement element) {
        var chained = element.chainedAccidental();

        return switch (chained.type()) {
            case IN_KEY, ANCHOR -> accidental != keyAlterationAt(line, index, element);
            case REPETITION, IMPLICIT, CANCEL -> accidental != chained.sounding();
        };
    }

    /**
     * Removal reaches here only on an {@code ANCHOR}, the one state {@link #canToggle} allows it
     * on.
     */
    @Override
    public ElementWrite<NoteElement> writeFor(Line line, int index, NoteElement element, Toggle toggle) {
        return new ElementWrite.Choose(
            toggle == Toggle.APPLY ? accidental : keyAlterationAt(line, index, element));
    }

    private static Accidental keyAlterationAt(Line line, int index, NoteElement note) {
        return line.keyBefore(index).alterationAt(note.getStaffPosition());
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        switch (applyToSelectionIfActive()) {
            case NO_ELEMENTS_SELECTED -> getScoreViewController().updatePreviewDecorations();
            case CHANGED -> playSelectedNote();
            case NOTHING_TO_CHANGE, REFUSED -> {
            }
        }
    }

    private void playSelectedNote() {
        // The modification bracket has closed and the song's chain walk has stamped the note,
        // so its pitch is the one it now sounds.
        if (Prefs.get(PrefsKey.PLAY_SELECTED_NOTE)) {
            if (getScoreView().getSingleSelectedElement() instanceof NoteElement note) {
                new NotePreview(note.getPitch(), MidiController.chosenProgram()).start();
            }
        }
    }
}
