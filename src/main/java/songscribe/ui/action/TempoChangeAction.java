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
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.AttachmentDialogController;

/**
 * Adds or edits the tempo change of the selected element.
 */
public final class TempoChangeAction extends MarkDialogOpenAction {

    public static TempoChangeAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new TempoChangeAction(mainFrame, messageCenter);
    }

    private TempoChangeAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_TEMPO_CHANGE.get())
                .withCommand("tempo-change")
                .withTooltip(Strings.ACTION_TEMPO_CHANGE_TOOLTIP.get()),
            frame -> AttachmentDialogController.editTempoChangeOnSelection(frame, messageCenter),
            Flag.DISABLE_WHEN_BAR_SELECTED
        );
    }

    @Override
    protected boolean enableFromOwnRule() {
        return getMusicEditOperations().canChangeTempo();
    }
}
