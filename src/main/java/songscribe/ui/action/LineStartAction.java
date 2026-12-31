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

package songscribe.ui.action;

import java.awt.event.ActionEvent;
import javax.swing.KeyStroke;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.LyricPosition;
import songscribe.dom.RestElement;
import songscribe.dom.StaffElement;
import songscribe.error.RuntimeError;
import songscribe.hit.HitTarget;
import songscribe.ui.EditResult;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.UIUtils;

/**
 * The command that starts a line of the lyrics at the selected syllable, note or rest, or stops
 * starting one.
 *
 * <p>It acts on one selected note, rest or lyric, and is off for every other selection. For the host of
 * a grace note, it acts on the grace note.
 *
 * <p>It beeps one time when no line can start or stop there, and does not beep when an alert has
 * explained the refusal.
 */
public final class LineStartAction extends UIAction {

    /** The key of the command. In the open lyric editor, it makes the same request for the edited lyric. */
    public static final char KEY = '/';

    private static final AvailabilityRules RULES = AvailabilityRules.DEFAULT
        .onSelectedLine(LineRule.DISABLES)
        .and(
            Flag.DISABLE_WHEN_PLAYING,
            Flag.DISABLE_WHEN_EDITING_TEXT,
            Flag.DISABLE_WHEN_SONG_EMPTY
        );

    public static LineStartAction createAction(ActionContext context) {
        return new LineStartAction(context);
    }

    private LineStartAction(ActionContext context) {
        super(
            context,
            ActionPresentation.named(Strings.ACTION_TOGGLE_LINE_START.get())
                .withCommand("toggle-line-start")
                .withTooltip(Strings.ACTION_TOGGLE_LINE_START_TOOLTIP.get())
                .withAccelerator(KeyStroke.getKeyStroke(KEY)),
            RULES
        );
    }

    @Override
    protected boolean enableFromOwnRule() {
        return selectedElement() != null;
    }

    /**
     * @return {@code null} unless a lyric, one rest, or one note that can hold a syllable, is selected.
     *     The lyric of the host of a grace note is on the grace note, so for the host it is the grace note
     */
    private @Nullable StaffElement selectedElement() {
        var selectionCoordinator = getScoreView().getSelectionCoordinator();

        if (selectionCoordinator.getSelectedTarget() instanceof HitTarget.Lyric(var element, var _)) {
            return element;
        }

        return selectionCoordinator.getSingleSelectedElement() instanceof RestElement rest
            ? rest
            : selectionCoordinator.getSelectedSyllableHolder();
    }

    @Override
    protected void performAction(ActionEvent e) {
        var score = getScoreView();
        var element = selectedElement();

        if (element == null) {
            throw RuntimeError.exit("no lyric, no note and no rest is selected");
        }

        var position = new LyricPosition<>(element.requireParentLine(), element);

        if (MusicEditOperations.toggleLineStart(position, score.getLyricMeasurement()) == EditResult.REFUSED) {
            UIUtils.beep();
        }
    }
}
