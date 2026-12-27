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

import net.engio.mbassy.listener.Handler;

import songscribe.Strings;
import songscribe.dom.ElementRangeInLine;
import songscribe.dom.OpName;
import songscribe.dom.Trill;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;

/**
 * Checkable action that toggles a {@link Trill} over the current selection; unchecking removes
 * every trill overlapping the selection.
 */
public final class TrillAction extends ToggleUIAction {

    public static TrillAction createAction(MainFrame mainFrame) {
        return new TrillAction(mainFrame);
    }

    private TrillAction(MainFrame mainFrame) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_TRILL))
                .withCommand("trill")
                .withTooltip(Strings.get(Strings.ACTION_TRILL_TOOLTIP)),
            AvailabilityRules.DEFAULT
                .requiring(SelectionRequirement.AT_LEAST_ONE)
                .onSelectedLine(LineRule.DISABLES)
                .and(Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT)
        );
    }

    @Override
    public OpName getUndoOpName() {
        return OpName.of(Strings.ACTION_EDIT_OP_TOGGLE_TRILL);
    }

    @Override
    protected boolean enableFromSelection(ElementRangeInLine elementRange, ScoreView scoreView) {
        return super.enableFromSelection(elementRange, scoreView)
            && getMusicEditOperations().canToggleTrill();
    }

    @Handler
    public void musicSelectionDidChange(
        MusicSelectionDidChangeNotification message
    ) {
        refreshSelectedState();
    }

    /**
     * A trill that undo or redo adds or removes leaves the selection range intact, so no
     * {@link MusicSelectionDidChangeNotification} comes, and without this handler the checked
     * state stays stale.
     */
    @Handler
    public void songDidChange(SongDidChangeNotification message) {
        refreshSelectedState();
    }

    private void refreshSelectedState() {
        setSelected(getMusicEditOperations().selectionHasTrill());
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        getMusicEditOperations().toggleTrill();
    }
}
