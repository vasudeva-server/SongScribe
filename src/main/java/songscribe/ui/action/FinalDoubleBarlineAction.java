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

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.ElementType;
import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
import songscribe.dom.TerminalType;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.undo.OpNames;

/**
 * The final double barline entry. Unlike every other barline entry it applies to the song's
 * auto-maintained terminal alone, and chooses nothing for the next click to enter.
 */
public final class FinalDoubleBarlineAction extends StickyUIAction
    implements UIAction.Reflectable<StaffElement> {

    public static FinalDoubleBarlineAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new FinalDoubleBarlineAction(mainFrame, messageCenter);
    }

    private FinalDoubleBarlineAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_BARLINE_FINAL_DOUBLE.get())
                .withSvgIcon("final-barline.svg", 30)
                .withCommand("final-double-barline")
                .withTooltip(Strings.ACTION_BARLINE_FINAL_DOUBLE_TOOLTIP.get()),
            // The single-element requirement is what disables the entry when nothing is selected;
            // admit() below rules out every selection that is not the terminal.
            ElementTypeAction.NON_DURATION_RULES.requiring(SelectionRequirement.SINGLE)
        );
    }

    @Override
    public @Nullable StaffElement admit(StaffElement element) {
        return element.isSongTerminal() ? element : null;
    }

    @Override
    public boolean matchesElement(StaffElement element) {
        return element.getType() == ElementType.FINAL_DOUBLE_BARLINE;
    }

    @Override
    public @Nullable OpName getUndoOpName() {
        var element = getScoreView().getSelectionCoordinator().getSingleSelectedElement();

        return element == null ? null : OpNames.changeBarName(element.getType());
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        getSong().replaceTerminal(TerminalType.FINAL_DOUBLE_BARLINE);
    }
}
