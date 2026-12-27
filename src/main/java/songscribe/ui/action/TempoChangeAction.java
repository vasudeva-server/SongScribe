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
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.AttachmentDialogController;

public final class TempoChangeAction extends UIAction {

    public static TempoChangeAction createAction(MainFrame mainFrame) {
        return new TempoChangeAction(mainFrame);
    }

    private TempoChangeAction(MainFrame mainFrame) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_TEMPO_CHANGE))
                .withCommand("tempo-change")
                .withTooltip(Strings.get(Strings.ACTION_TEMPO_CHANGE_TOOLTIP)),
            AvailabilityRules.DEFAULT
                .requiring(SelectionRequirement.SINGLE)
                .onSelectedLine(LineRule.DISABLES)
                .and(
                    Flag.DISABLE_WHEN_BAR_SELECTED,
                    Flag.DISABLE_WHEN_PLAYING,
                    Flag.DISABLE_WHEN_EDITING_TEXT,
                    Flag.OPENS_DIALOG
                )
        );
    }

    @Override
    protected boolean enableFromOwnRule() {
        return getMusicEditOperations().canChangeTempo();
    }

    @Override
    protected void performAction(ActionEvent e) {
        AttachmentDialogController.editTempoChangeOnSelection(getMainFrame());
    }
}
