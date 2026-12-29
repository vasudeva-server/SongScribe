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
import songscribe.dom.DynamicAttachment;
import songscribe.dom.DynamicAttachment.DynamicType;
import songscribe.dom.ElementWrite;
import songscribe.dom.Line;
import songscribe.dom.NoteElement;
import songscribe.dom.OpName;
import songscribe.dom.StaffElement;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/** The toggle of one dynamic marking on a note. */
public final class DynamicMarkingAction extends NoteOnlyAction {

    private final DynamicType dynamicType;

    public static DynamicMarkingAction createPianissimoAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new DynamicMarkingAction(
            mainFrame, messageCenter,
            DynamicType.PIANISSIMO,
            ActionPresentation.named(Strings.ACTION_DYNAMIC_PP.get()).withCommand("dynamic-pp"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_PP)
        );
    }

    public static DynamicMarkingAction createPianoAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new DynamicMarkingAction(
            mainFrame, messageCenter,
            DynamicType.PIANO,
            ActionPresentation.named(Strings.ACTION_DYNAMIC_P.get()).withCommand("dynamic-p"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_P)
        );
    }

    public static DynamicMarkingAction createMezzoPianoAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new DynamicMarkingAction(
            mainFrame, messageCenter,
            DynamicType.MEZZO_PIANO,
            ActionPresentation.named(Strings.ACTION_DYNAMIC_MP.get()).withCommand("dynamic-mp"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_MP)
        );
    }

    public static DynamicMarkingAction createMezzoForteAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new DynamicMarkingAction(
            mainFrame, messageCenter,
            DynamicType.MEZZO_FORTE,
            ActionPresentation.named(Strings.ACTION_DYNAMIC_MF.get()).withCommand("dynamic-mf"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_MF)
        );
    }

    public static DynamicMarkingAction createForteAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new DynamicMarkingAction(
            mainFrame, messageCenter,
            DynamicType.FORTE,
            ActionPresentation.named(Strings.ACTION_DYNAMIC_F.get()).withCommand("dynamic-f"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_F)
        );
    }

    public static DynamicMarkingAction createFortissimoAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new DynamicMarkingAction(
            mainFrame, messageCenter,
            DynamicType.FORTISSIMO,
            ActionPresentation.named(Strings.ACTION_DYNAMIC_FF.get()).withCommand("dynamic-ff"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_FF)
        );
    }

    private DynamicMarkingAction(
        MainFrame mainFrame, MessageCenter messageCenter,
        DynamicType dynamicType,
        ActionPresentation presentation,
        OpName undoOpName
    ) {
        super(
            mainFrame, messageCenter,
            presentation,
            NoteOnlyAction.RULES.requiring(SelectionRequirement.SINGLE),
            undoOpName
        );
        this.dynamicType = dynamicType;
    }

    @Override
    public boolean matchesElement(NoteElement element) {
        var existing = element.findAttachment(AttachmentKind.DYNAMIC);
        return existing != null && existing.getType() == dynamicType;
    }

    @Override
    public ElementWrite<StaffElement> writeFor(Line line, int index, NoteElement element, Toggle toggle) {
        return toggle == Toggle.REMOVE
            ? new ElementWrite.RemoveAttachment(AttachmentKind.DYNAMIC)
            : new ElementWrite.PutAttachment(new DynamicAttachment(dynamicType));
    }

    @Override
    protected boolean enableFromOwnRule() {
        var selection = getScoreView().getSelectionCoordinator().requireRange();
        return !selection.line().spanRegistry().isInsideHairpin(selection.range().begin());
    }
}
