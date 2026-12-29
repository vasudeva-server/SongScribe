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
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.edit.EntryChoices;
import songscribe.ui.playback.NoteFeedback;

/**
 * The toolbar control for one accidental.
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
public final class AccidentalAction extends NoteOnlyAction
    implements UIAction.WidensColumn<NoteElement>, UIAction.EntryChooser<NoteElement> {

    /**
     * Live during a grace note entry, where no staff selection is possible, so the toggle only decorates
     * the preview.
     */
    private static final AvailabilityRules ACCIDENTAL_RULES = NoteOnlyAction.RULES
        .requiring(SelectionRequirement.AT_MOST_ONE)
        .and(Flag.ENABLED_DURING_GRACE_ENTRY);

    private static final int ICON_SIZE_PT = 18;

    private final Accidental accidental;

    public static AccidentalAction createFlatAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new AccidentalAction(
            mainFrame, messageCenter,
            Accidental.FLAT,
            presentation(Accidental.FLAT).withCommand("flat").withTooltip(Strings.ACTION_ACCIDENTAL_FLAT_TOOLTIP.get()),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_FLAT)
        );
    }

    public static AccidentalAction createDoubleFlatAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new AccidentalAction(
            mainFrame, messageCenter,
            Accidental.DOUBLE_FLAT,
            presentation(Accidental.DOUBLE_FLAT)
                .withCommand("double-flat")
                .withTooltip(Strings.ACTION_ACCIDENTAL_DOUBLE_FLAT_TOOLTIP.get())
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_F, InputEvent.SHIFT_DOWN_MASK)),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_DOUBLE_FLAT)
        );
    }

    public static AccidentalAction createNaturalAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new AccidentalAction(
            mainFrame, messageCenter,
            Accidental.NATURAL,
            presentation(Accidental.NATURAL)
                .withCommand("natural")
                .withTooltip(Strings.ACTION_ACCIDENTAL_NATURAL_TOOLTIP.get())
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_N, 0)),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_NATURAL)
        );
    }

    public static AccidentalAction createSharpAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new AccidentalAction(
            mainFrame, messageCenter,
            Accidental.SHARP,
            presentation(Accidental.SHARP).withCommand("sharp").withTooltip(Strings.ACTION_ACCIDENTAL_SHARP_TOOLTIP.get()),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_SHARP)
        );
    }

    public static AccidentalAction createDoubleSharpAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new AccidentalAction(
            mainFrame, messageCenter,
            Accidental.DOUBLE_SHARP,
            presentation(Accidental.DOUBLE_SHARP).withCommand("double-sharp").withTooltip(Strings.ACTION_ACCIDENTAL_DOUBLE_SHARP_TOOLTIP.get()),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_DOUBLE_SHARP)
        );
    }

    private static String iconText(Accidental accidental) {
        return switch (accidental) {
            case FLAT -> "\uF388";
            case DOUBLE_FLAT -> "\uF389";
            case NATURAL -> "\uF387";
            case SHARP -> "\uF386";
            case DOUBLE_SHARP -> "\uF38A";
        };
    }

    private static Strings.PlainKey nameKey(Accidental accidental) {
        return switch (accidental) {
            case FLAT -> Strings.ACTION_ACCIDENTAL_FLAT;
            case DOUBLE_FLAT -> Strings.ACTION_ACCIDENTAL_DOUBLE_FLAT;
            case NATURAL -> Strings.ACTION_ACCIDENTAL_NATURAL;
            case SHARP -> Strings.ACTION_ACCIDENTAL_SHARP;
            case DOUBLE_SHARP -> Strings.ACTION_ACCIDENTAL_DOUBLE_SHARP;
        };
    }

    private static ActionPresentation presentation(Accidental accidental) {
        return ActionPresentation.named(nameKey(accidental).get()).withGlyphIcon(iconText(accidental), ICON_SIZE_PT);
    }

    private AccidentalAction(
        MainFrame mainFrame, MessageCenter messageCenter,
        Accidental accidental,
        ActionPresentation presentation,
        OpName undoOpName
    ) {
        super(mainFrame, messageCenter, presentation, ACCIDENTAL_RULES, undoOpName);
        this.accidental = accidental;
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

    @Override
    public boolean isChosenIn(EntryChoices choices) {
        return choices.accidental() == accidental;
    }

    @Override
    public EntryChoices chosenIn(EntryChoices choices, Toggle toggle) {
        return choices.withAccidental(toggle == Toggle.APPLY ? accidental : null);
    }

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
        switch (SelectionActionApplier.applyToSelectionOrChoose(getScoreView(), this)) {
            case CHANGED -> playSelectedNote();
            case NO_ELEMENTS_SELECTED, NOTHING_TO_CHANGE, REFUSED -> {
            }
        }
    }

    private void playSelectedNote() {
        // The modification bracket has closed and the song's chain walk has stamped the note,
        // so its pitch is the one it now sounds.
        NoteFeedback.SELECTED.play(getScoreView().getSelectionCoordinator().requireSingleSelectedElement());
    }
}
