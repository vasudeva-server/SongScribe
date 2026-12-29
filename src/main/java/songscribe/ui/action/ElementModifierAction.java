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

import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * An action that changes the selected elements. One that is a {@link UIAction.EntryChooser} changes
 * what the next click enters while no element is selected.
 */
public abstract class ElementModifierAction<E extends StaffElement> extends ToggleUIAction
    implements UIAction.ElementModifiable<E> {

    private final OpName undoOpName;

    protected ElementModifierAction(
        MainFrame mainFrame, MessageCenter messageCenter,
        ActionPresentation presentation,
        AvailabilityRules rules,
        OpName undoOpName
    ) {
        super(mainFrame, messageCenter, presentation, rules);
        this.undoOpName = undoOpName;
    }

    @Override
    public final OpName getUndoOpName() {
        return undoOpName;
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        SelectionActionApplier.applyToSelectionOrChoose(getScoreView(), this);
    }
}
