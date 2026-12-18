/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.edit;

import songscribe.Strings;
import songscribe.dom.Line;
import songscribe.dom.OpName;
import songscribe.dom.StaffElementRun;
import songscribe.ui.component.InsertionPointOverlay;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.ScoreViewController;

/**
 * Paste's half of the "click to place" interaction: the clipboard fragment, what counts as a
 * valid paste index, and the insertion itself. Picking the index is
 * {@link InsertionPointMode}'s, and this class is one of its clients.
 */
public final class PasteModeManager implements InsertionPointMode.Client {

    private final ScoreView scoreView;
    private final InsertionPointMode insertionPointMode;

    public PasteModeManager(ScoreView scoreView, InsertionPointMode insertionPointMode) {
        this.scoreView = scoreView;
        this.insertionPointMode = insertionPointMode;
    }

    /**
     * The clipboard is non-empty. No-op when some other client's placement is already pending.
     */
    public void enter() {
        insertionPointMode.enter(this);
    }

    @Override
    public InsertionPointOverlay.Text overlayText() {
        return new InsertionPointOverlay.Text(
            Strings.get(Strings.INSERTION_MODE_PASTE_TITLE),
            Strings.get(Strings.INSERTION_MODE_PASTE_HINT));
    }

    /**
     * Paste adds nothing to the rules the mode applies for every client. Whether the fragment
     * fits, the breath-mark rule and the song-start rule are decided once a point is chosen, not
     * here, and their refusals are retryable.
     */
    @Override
    public boolean acceptsInsertionIndex(Line line, int index) {
        return true;
    }

    /**
     * A paste that the song refuses, {@code LINE_FULL}, {@code DECLINED_BY_ALERT} and
     * {@code EMPTY} decline the point: the song is as it was, so the mode stays live. A paste that
     * lands completes the placement and retains the clipboard. {@code CANCELLED} (the user chose
     * Cancel on a confirm) completes it too: declining is a decision about the paste, not about
     * this insertion point.
     */
    @Override
    public InsertionPointMode.Placement insertionPointChosen(Line line, int index) {
        var preparation = scoreView.getController()
            .preparePaste(line, new StaffElementRun.InsertionTarget.AtIndex(index));

        return switch (preparation) {
            case ScoreViewController.PastePreparation.Stopped(var reason) -> switch (reason) {
                case LINE_FULL, EMPTY, DECLINED_BY_ALERT -> InsertionPointMode.Placement.DECLINED;
                case CANCELLED -> InsertionPointMode.Placement.COMPLETED;
            };

            // Placement bypasses UIAction.actionPerformed (it is driven by a mouse click
            // or Return keypress, not a Cmd+V dispatch), so the op-name of the paste is
            // given to the edit here.
            case ScoreViewController.PastePreparation.Ready(var landing) -> switch (
                line.getSong().edit(OpName.of(Strings.ACTION_EDIT_OP_PASTE), landing)) {
                case ACCEPTED -> InsertionPointMode.Placement.COMPLETED;
                case REFUSED -> InsertionPointMode.Placement.DECLINED;
            };
        };
    }

    @Override
    public void insertionPointModeDidEnd(InsertionPointMode.Outcome outcome) {
    }
}
