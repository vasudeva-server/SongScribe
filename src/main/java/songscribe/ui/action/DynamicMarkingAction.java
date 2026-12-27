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
import songscribe.ui.component.MainFrame;

public final class DynamicMarkingAction extends NoteOnlyAction {

    private final DynamicType dynamicType;
    private final OpName undoOpName;

    public static DynamicMarkingAction createPianissimoAction(MainFrame mainFrame) {
        return new DynamicMarkingAction(
            mainFrame,
            DynamicType.PIANISSIMO,
            ActionPresentation.named(Strings.get(Strings.ACTION_DYNAMIC_PP)).withCommand("dynamic-pp"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_PP)
        );
    }

    public static DynamicMarkingAction createPianoAction(MainFrame mainFrame) {
        return new DynamicMarkingAction(
            mainFrame,
            DynamicType.PIANO,
            ActionPresentation.named(Strings.get(Strings.ACTION_DYNAMIC_P)).withCommand("dynamic-p"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_P)
        );
    }

    public static DynamicMarkingAction createMezzoPianoAction(MainFrame mainFrame) {
        return new DynamicMarkingAction(
            mainFrame,
            DynamicType.MEZZO_PIANO,
            ActionPresentation.named(Strings.get(Strings.ACTION_DYNAMIC_MP)).withCommand("dynamic-mp"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_MP)
        );
    }

    public static DynamicMarkingAction createMezzoForteAction(MainFrame mainFrame) {
        return new DynamicMarkingAction(
            mainFrame,
            DynamicType.MEZZO_FORTE,
            ActionPresentation.named(Strings.get(Strings.ACTION_DYNAMIC_MF)).withCommand("dynamic-mf"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_MF)
        );
    }

    public static DynamicMarkingAction createForteAction(MainFrame mainFrame) {
        return new DynamicMarkingAction(
            mainFrame,
            DynamicType.FORTE,
            ActionPresentation.named(Strings.get(Strings.ACTION_DYNAMIC_F)).withCommand("dynamic-f"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_F)
        );
    }

    public static DynamicMarkingAction createFortissimoAction(MainFrame mainFrame) {
        return new DynamicMarkingAction(
            mainFrame,
            DynamicType.FORTISSIMO,
            ActionPresentation.named(Strings.get(Strings.ACTION_DYNAMIC_FF)).withCommand("dynamic-ff"),
            OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_FF)
        );
    }

    private DynamicMarkingAction(
        MainFrame mainFrame,
        DynamicType dynamicType,
        ActionPresentation presentation,
        OpName undoOpName
    ) {
        super(
            mainFrame,
            presentation,
            NoteOnlyAction.RULES.requiring(SelectionRequirement.SINGLE)
        );
        this.dynamicType = dynamicType;
        this.undoOpName = undoOpName;
    }

    @Override
    public OpName getUndoOpName() {
        return undoOpName;
    }

    public DynamicType getDynamicType() {
        return dynamicType;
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
