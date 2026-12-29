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

import songscribe.Strings;
import songscribe.dom.AttachmentKind;
import songscribe.dom.ElementWrite;
import songscribe.dom.FermataAttachment;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * The toggle of the fermata on a note. It is off while the selected element is inside a tuplet, a grace note and
 * both ends of the tuplet included, because a fermata there makes the timing of the tuplet impossible to determine.
 */
public final class FermataAction extends NoteOnlyAction {

    public static FermataAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new FermataAction(mainFrame, messageCenter);
    }

    private FermataAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_FERMATA.get())
                .withCommand("fermata")
                .withTooltip(Strings.ACTION_FERMATA_TOOLTIP.get()),
            NoteOnlyAction.RULES.requiring(SelectionRequirement.SINGLE),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_FERMATA)
        );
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

    @Override
    protected boolean enableFromOwnRule() {
        var selection = getScoreView().getSelectionCoordinator().requireRange();
        return selection.line().spanRegistry().findTupletAt(selection.range().begin()) == null;
    }
}
