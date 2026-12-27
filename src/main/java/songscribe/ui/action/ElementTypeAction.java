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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
import songscribe.message.MessageCenter;
import songscribe.message.notification.BarWasSelectedNotification;
import songscribe.message.notification.DurationWasSelectedNotification;
import songscribe.ui.component.MainFrame;

public class ElementTypeAction extends StickyUIAction implements UIAction.ElementReplaceable<StaffElement> {

    public enum Role {DURATION, NON_DURATION}

    // Shared by every duration entry, the grace quaver included.
    private static final AvailabilityRules DURATION_RULES = AvailabilityRules.DEFAULT
        .onSelectedLine(LineRule.DISABLES)
        .and(Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT);

    // The six plain durations stay live during a grace note entry: with no staff selection possible there
    // they reach neither replaceTerminalIfSelected nor applyToSelection and only re-arm
    // the preview duration, which is how the host note's duration is chosen — enterGraceNote
    // itself selects one through DURATION_ACTION_GROUP, which runs perform.
    private static final AvailabilityRules PLAIN_DURATION_RULES =
        DURATION_RULES.and(Flag.ENABLED_DURING_GRACE_ENTRY);

    static final AvailabilityRules NON_DURATION_RULES = AvailabilityRules.DEFAULT
        .onSelectedLine(LineRule.DISABLES)
        .and(Flag.DISABLE_IN_REST_MODE, Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT);

    private final ElementType type;
    private final Role role;
    private final @Nullable OpName undoOpName;

    public static ElementTypeAction createGraceEighthNoteAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.DURATION, ElementType.GRACE_QUAVER, null),
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_GRACE))
                .withSvgIcon("grace.svg", 26)
                .withCommand("duration-grace-eighth")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_GRACE_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_G, 0)),
            DURATION_RULES.and(Flag.DISABLE_IN_REST_MODE, Flag.DISABLE_IN_SELECT_MODE)
        );
    }

    public static ElementTypeAction createThirtySecondNoteAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.DURATION, ElementType.DEMI_SEMIQUAVER, OpName.of(Strings.ACTION_EDIT_OP_CHANGE_DURATION)),
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_THIRTY_SECOND))
                .withGlyphIcon("\uF36B", 18)
                .withCommand("duration-thirty-second")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_THIRTY_SECOND_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_1, 0)),
            PLAIN_DURATION_RULES
        );
    }

    public static ElementTypeAction createSixteenthNoteAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.DURATION, ElementType.SEMIQUAVER, OpName.of(Strings.ACTION_EDIT_OP_CHANGE_DURATION)),
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_SIXTEENTH))
                .withGlyphIcon("\uF36A", 18)
                .withCommand("duration-sixteenth")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_SIXTEENTH_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_2, 0)),
            PLAIN_DURATION_RULES
        );
    }

    public static ElementTypeAction createEighthNoteAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.DURATION, ElementType.QUAVER, OpName.of(Strings.ACTION_EDIT_OP_CHANGE_DURATION)),
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_EIGHTH))
                .withGlyphIcon("\uF369", 18)
                .withCommand("duration-eighth")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_EIGHTH_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_3, 0)),
            PLAIN_DURATION_RULES
        );
    }

    public static ElementTypeAction createQuarterNoteAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.DURATION, ElementType.CROTCHET, OpName.of(Strings.ACTION_EDIT_OP_CHANGE_DURATION)),
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_QUARTER))
                .withGlyphIcon("\uF368", 18)
                .withCommand("duration-quarter")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_QUARTER_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_4, 0)),
            PLAIN_DURATION_RULES
        );
    }

    public static ElementTypeAction createHalfNoteAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.DURATION, ElementType.MINIM, OpName.of(Strings.ACTION_EDIT_OP_CHANGE_DURATION)),
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_HALF))
                .withGlyphIcon("\uF367", 18)
                .withCommand("duration-half")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_HALF_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_5, 0)),
            PLAIN_DURATION_RULES
        );
    }

    public static ElementTypeAction createWholeNoteAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.DURATION, ElementType.SEMIBREVE, OpName.of(Strings.ACTION_EDIT_OP_CHANGE_DURATION)),
            ActionPresentation.named(Strings.get(Strings.ACTION_DURATION_WHOLE))
                .withGlyphIcon("\uF366", 18)
                .withCommand("duration-whole")
                .withTooltip(Strings.get(Strings.ACTION_DURATION_WHOLE_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_6, 0)),
            PLAIN_DURATION_RULES
        );
    }

    public static ElementTypeAction createLeftRepeatAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.NON_DURATION, ElementType.REPEAT_LEFT, null),
            ActionPresentation.named(Strings.get(Strings.ACTION_REPEAT_LEFT))
                .withGlyphIcon("\uEF68", 24)
                .withCommand("left-repeat")
                .withTooltip(Strings.get(Strings.ACTION_REPEAT_LEFT_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_L, 0)),
            NON_DURATION_RULES
        );
    }

    public static ElementTypeAction createRightRepeatAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.NON_DURATION, ElementType.REPEAT_RIGHT, null),
            ActionPresentation.named(Strings.get(Strings.ACTION_REPEAT_RIGHT))
                .withGlyphIcon("\uF345", 24)
                .withCommand("right-repeat")
                .withTooltip(Strings.get(Strings.ACTION_REPEAT_RIGHT_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_R, InputEvent.SHIFT_DOWN_MASK)),
            NON_DURATION_RULES
        );
    }

    public static ElementTypeAction createLeftRightRepeatAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.NON_DURATION, ElementType.REPEAT_LEFT_RIGHT, null),
            ActionPresentation.named(Strings.get(Strings.ACTION_REPEAT_LEFT_RIGHT))
                .withGlyphIcon("\uF34B", 24)
                .withCommand("left-right-repeat")
                .withTooltip(Strings.get(Strings.ACTION_REPEAT_LEFT_RIGHT_TOOLTIP)),
            NON_DURATION_RULES
        );
    }

    public static ElementTypeAction createDoubleBarlineAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.NON_DURATION, ElementType.DOUBLE_BARLINE, null),
            ActionPresentation.named(Strings.get(Strings.ACTION_BARLINE_DOUBLE))
                .withGlyphIcon("\uF347", 24)
                .withCommand("double-barline")
                .withTooltip(Strings.get(Strings.ACTION_BARLINE_DOUBLE_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_D, 0)),
            NON_DURATION_RULES
        );
    }

    public static ElementTypeAction createSingleBarlineAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.NON_DURATION, ElementType.SINGLE_BARLINE, null),
            ActionPresentation.named(Strings.get(Strings.ACTION_BARLINE_SINGLE))
                .withGlyphIcon("\uF346", 24)
                .withCommand("single-barline")
                .withTooltip(Strings.get(Strings.ACTION_BARLINE_SINGLE_TOOLTIP)),
            NON_DURATION_RULES
        );
    }

    public static ElementTypeAction createBreathMarkAction(MainFrame mainFrame) {
        return new ElementTypeAction(
            mainFrame,
            new Entry(Role.NON_DURATION, ElementType.BREATH_MARK, OpName.of(Strings.ACTION_EDIT_OP_ADD_BREATH_MARK)),
            ActionPresentation.named(Strings.get(Strings.ACTION_BREATH_MARK))
                .withCommand("breath-mark")
                .withTooltip(Strings.get(Strings.ACTION_BREATH_MARK_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_COMMA, 0)),
            NON_DURATION_RULES
        );
    }

    /**
     * @param undoOpName {@code null} if the action declares no static undo name
     */
    protected record Entry(Role role, ElementType type, @Nullable OpName undoOpName) {}

    protected ElementTypeAction(
        MainFrame mainFrame,
        Entry entry,
        ActionPresentation presentation,
        AvailabilityRules rules
    ) {
        super(mainFrame, presentation, rules);
        role = entry.role();
        type = entry.type();
        undoOpName = entry.undoOpName();
    }

    public ElementType getType() {
        return type;
    }

    @Override
    public @Nullable StaffElement admit(StaffElement element) {
        if (role == Role.DURATION) {
            return element.getType().isDuration() ? element : null;
        }

        if (type == ElementType.BREATH_MARK) {
            return element.getType() == ElementType.BREATH_MARK ? element : null;
        }

        if (!element.getType().isBar()) {
            return null;
        }

        // The terminal accepts only the two valid terminal types, so only the two entries
        // standing for one of them apply to it.
        if (element.isSongTerminal()) {
            return type.terminalType() != null ? element : null;
        }

        return element;
    }

    // The terminal needs no case of its own: an entry stands only for its own type, so
    // comparing against that type answers the terminal too. It is admit() that keeps the
    // entries standing for no terminal type from ever being asked.
    @Override
    public boolean matchesElement(StaffElement element) {
        return element.getType().toNote() == type;
    }

    @Override
    public StaffElement createReplacement(StaffElement element) {
        var targetType = element.getType().isRest() ? type.toRest() : type.toNote();
        return StaffElement.convertedFrom(targetType, element);
    }

    private boolean isBarLineOrRepeatReplace() {
        return role == Role.NON_DURATION && type.isBar();
    }

    @Override
    public @Nullable OpName getUndoOpName() {
        if (!isBarLineOrRepeatReplace()) {
            return undoOpName;
        }

        var selectedElements = getScoreView().getSelectionCoordinator().getSelectedElements();

        if (selectedElements.isEmpty()) {
            return undoOpName;
        }

        var selectedType = selectedElements.getFirst().getType();

        if (selectedType.isRepeat()) {
            return OpName.of(Strings.ACTION_EDIT_OP_CHANGE_REPEAT);
        }

        if (selectedType.isBarLine()) {
            return OpName.of(Strings.ACTION_EDIT_OP_CHANGE_BARLINE);
        }

        return undoOpName;
    }

    /**
     * Must intercept ahead of {@link SelectionActionApplier#applyToSelection}, whose replacement
     * {@code Line.setElement} refuses for the terminal slot.
     */
    private boolean replaceTerminalIfSelected() {
        var terminalType = type.terminalType();

        if (terminalType == null
                || !getScoreView().getSelectionCoordinator().isTerminalSelected()) {
            return false;
        }

        getSong().replaceTerminal(terminalType);
        return true;
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        if (replaceTerminalIfSelected()) {
            return;
        }

        if (SelectionActionApplier.applyToSelection(getScoreView(), this)
                != SelectionActionApplier.Outcome.NO_ELEMENTS_SELECTED) {
            return;
        }

        if (role == Role.DURATION) {
            MessageCenter.post(new DurationWasSelectedNotification(type));
        } else {
            MessageCenter.post(new BarWasSelectedNotification(type));
        }
    }
}
