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
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
import songscribe.ui.component.MainFrame;

/** The entry of a note duration. It also gives its duration to the selected notes and rests. */
public final class DurationTypeAction extends ElementTypeAction
    implements UIAction.ElementReplaceable<StaffElement> {

    // The six plain durations stay live during a grace note entry: with no staff selection possible there
    // they change no element and only choose what the next click enters, which is how the user
    // chooses the duration of the host note.
    private static final AvailabilityRules PLAIN_DURATION_RULES =
        DURATION_RULES.and(Flag.ENABLED_DURING_GRACE_ENTRY);

    public static DurationTypeAction createThirtySecondNoteAction(MainFrame mainFrame) {
        return new DurationTypeAction(
            mainFrame,
            ElementType.DEMI_SEMIQUAVER,
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_THIRTY_SECOND))
                .withGlyphIcon("\uF36B", 18)
                .withCommand("duration-thirty-second")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_THIRTY_SECOND_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_1, 0))
        );
    }

    public static DurationTypeAction createSixteenthNoteAction(MainFrame mainFrame) {
        return new DurationTypeAction(
            mainFrame,
            ElementType.SEMIQUAVER,
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_SIXTEENTH))
                .withGlyphIcon("\uF36A", 18)
                .withCommand("duration-sixteenth")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_SIXTEENTH_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_2, 0))
        );
    }

    public static DurationTypeAction createEighthNoteAction(MainFrame mainFrame) {
        return new DurationTypeAction(
            mainFrame,
            ElementType.QUAVER,
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_EIGHTH))
                .withGlyphIcon("\uF369", 18)
                .withCommand("duration-eighth")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_EIGHTH_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_3, 0))
        );
    }

    public static DurationTypeAction createQuarterNoteAction(MainFrame mainFrame) {
        return new DurationTypeAction(
            mainFrame,
            ElementType.CROTCHET,
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_QUARTER))
                .withGlyphIcon("\uF368", 18)
                .withCommand("duration-quarter")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_QUARTER_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_4, 0))
        );
    }

    public static DurationTypeAction createHalfNoteAction(MainFrame mainFrame) {
        return new DurationTypeAction(
            mainFrame,
            ElementType.MINIM,
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_HALF))
                .withGlyphIcon("\uF367", 18)
                .withCommand("duration-half")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_HALF_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_5, 0))
        );
    }

    public static DurationTypeAction createWholeNoteAction(MainFrame mainFrame) {
        return new DurationTypeAction(
            mainFrame,
            ElementType.SEMIBREVE,
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_WHOLE))
                .withGlyphIcon("\uF366", 18)
                .withCommand("duration-whole")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_WHOLE_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_6, 0))
        );
    }

    private DurationTypeAction(MainFrame mainFrame, ElementType type, ActionPresentation presentation) {
        super(mainFrame, type, presentation, PLAIN_DURATION_RULES);
    }

    @Override
    public @Nullable StaffElement admit(StaffElement element) {
        return element.asDurationElement();
    }

    @Override
    public StaffElement createReplacement(StaffElement element) {
        var targetType = element.getType().isRest() ? type().toRest() : type().toNote();
        return StaffElement.convertedFrom(targetType, element);
    }

    @Override
    public OpName getUndoOpName() {
        return OpName.of(Strings.ACTION_EDIT_OP_CHANGE_DURATION);
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        SelectionActionApplier.applyToSelectionOrChoose(getScoreView(), this);
    }
}
