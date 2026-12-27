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

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementWrite;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
import songscribe.ui.component.MainFrame;

public final class FermataAction extends NoteOnlyAction {

    public static FermataAction createAction(MainFrame mainFrame) {
        return new FermataAction(mainFrame);
    }

    private FermataAction(MainFrame mainFrame) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_FERMATA))
                .withCommand("fermata")
                .withTooltip(Strings.get(Strings.ACTION_FERMATA_TOOLTIP)),
            NoteOnlyAction.RULES.requiring(SelectionRequirement.SINGLE)
        );
    }

    @Override
    public OpName getUndoOpName() {
        return OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_FERMATA);
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        SelectionActionApplier.applyToSelection(getScoreView(), this);
    }

    @Override
    public boolean matchesElement(NoteElement element) {
        return element.findAttachment(AttachmentKind.FERMATA) != null;
    }

    @Override
    public ElementWrite<StaffElement> writeFor(Line line, int index, NoteElement element, Toggle toggle) {
        return toggle == Toggle.APPLY
            ? new ElementWrite.PutAttachment(new FermataAttachment())
            : new ElementWrite.RemoveAttachment(AttachmentKind.FERMATA);
    }
}
