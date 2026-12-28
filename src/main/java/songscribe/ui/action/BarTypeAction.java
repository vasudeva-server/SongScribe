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
import songscribe.ui.component.MainFrame;
import songscribe.undo.OpNames;

/** The entry of a barline or repeat. It also puts its bar in the place of the selected ones. */
public final class BarTypeAction extends ElementTypeAction
    implements UIAction.ElementReplaceable<StaffElement> {

    public static BarTypeAction createLeftRepeatAction(MainFrame mainFrame) {
        return new BarTypeAction(
            mainFrame,
            ElementType.REPEAT_LEFT,
            ActionPresentation.named(Strings.get(Strings.ACTION_REPEAT_LEFT))
                .withGlyphIcon("\uEF68", 24)
                .withCommand("left-repeat")
                .withTooltip(Strings.get(Strings.ACTION_REPEAT_LEFT_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_L, 0))
        );
    }

    public static BarTypeAction createRightRepeatAction(MainFrame mainFrame) {
        return new BarTypeAction(
            mainFrame,
            ElementType.REPEAT_RIGHT,
            ActionPresentation.named(Strings.get(Strings.ACTION_REPEAT_RIGHT))
                .withGlyphIcon("\uF345", 24)
                .withCommand("right-repeat")
                .withTooltip(Strings.get(Strings.ACTION_REPEAT_RIGHT_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_R, InputEvent.SHIFT_DOWN_MASK))
        );
    }

    public static BarTypeAction createLeftRightRepeatAction(MainFrame mainFrame) {
        return new BarTypeAction(
            mainFrame,
            ElementType.REPEAT_LEFT_RIGHT,
            ActionPresentation.named(Strings.get(Strings.ACTION_REPEAT_LEFT_RIGHT))
                .withGlyphIcon("\uF34B", 24)
                .withCommand("left-right-repeat")
                .withTooltip(Strings.get(Strings.ACTION_REPEAT_LEFT_RIGHT_TOOLTIP))
        );
    }

    public static BarTypeAction createDoubleBarlineAction(MainFrame mainFrame) {
        return new BarTypeAction(
            mainFrame,
            ElementType.DOUBLE_BARLINE,
            ActionPresentation.named(Strings.get(Strings.ACTION_BARLINE_DOUBLE))
                .withGlyphIcon("\uF347", 24)
                .withCommand("double-barline")
                .withTooltip(Strings.get(Strings.ACTION_BARLINE_DOUBLE_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_D, 0))
        );
    }

    public static BarTypeAction createSingleBarlineAction(MainFrame mainFrame) {
        return new BarTypeAction(
            mainFrame,
            ElementType.SINGLE_BARLINE,
            ActionPresentation.named(Strings.get(Strings.ACTION_BARLINE_SINGLE))
                .withGlyphIcon("\uF346", 24)
                .withCommand("single-barline")
                .withTooltip(Strings.get(Strings.ACTION_BARLINE_SINGLE_TOOLTIP))
        );
    }

    private BarTypeAction(MainFrame mainFrame, ElementType type, ActionPresentation presentation) {
        super(mainFrame, type, presentation, NON_DURATION_RULES);
    }

    @Override
    public @Nullable StaffElement admit(StaffElement element) {
        if (!element.getType().isBar()) {
            return null;
        }

        // The terminal accepts only the two valid terminal types, so only the two entries
        // standing for one of them apply to it.
        if (element.isSongTerminal()) {
            return type().terminalType() != null ? element : null;
        }

        return element;
    }

    @Override
    public StaffElement createReplacement(StaffElement element) {
        return StaffElement.convertedFrom(type(), element);
    }

    @Override
    public @Nullable OpName getUndoOpName() {
        var elementRange = getScoreView().getSelectionCoordinator().getSelectedElementRange();

        if (elementRange == null) {
            return null;
        }

        var admitted = admittedOf(elementRange);

        return admitted.isEmpty() ? null : OpNames.changeBarName(admitted.getFirst().element().getType());
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        SelectionActionApplier.applyToSelectionOrChoose(getScoreView(), this);
    }
}
