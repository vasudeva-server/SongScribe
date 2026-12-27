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
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.dom.ElementRangeInLine;
import songscribe.ui.component.LyricEditor;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;

import static java.awt.event.KeyEvent.META_DOWN_MASK;
import static java.awt.event.KeyEvent.VK_L;

public final class EditLyricAction extends UIAction {

    public static final AvailabilityRules RULES = AvailabilityRules.DEFAULT
        .requiring(SelectionRequirement.SINGLE)
        .onSelectedLine(LineRule.DISABLES)
        .and(
            Flag.DISABLE_WHEN_PLAYING,
            Flag.DISABLE_WHEN_EDITING_TEXT,
            Flag.DISABLE_WHEN_BAR_SELECTED,
            Flag.DISABLE_WHEN_SONG_EMPTY
        );

    public static EditLyricAction createAction(MainFrame mainFrame) {
        return new EditLyricAction(mainFrame);
    }

    private EditLyricAction(MainFrame mainFrame) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_EDIT_LYRIC))
                .withGlyphIcon("\uEF6E", 22)
                .withCommand("edit-lyric")
                .withTooltip(Strings.get(Strings.ACTION_EDIT_LYRIC_TOOLTIP))
                .withAccelerator(KeyStroke.getKeyStroke(VK_L, META_DOWN_MASK)),
            RULES
        );
    }

    @Override
    protected boolean enableFromSelection(ElementRangeInLine elementRange, ScoreView scoreView) {
        return scoreView.getSelectionCoordinator().getSelectedSyllableHolder() != null;
    }

    @Override
    protected void performAction(ActionEvent e) {
        var scoreView = getScoreView();
        var holder = scoreView.getSelectionCoordinator().getSelectedSyllableHolder();

        if (holder == null) {
            throw new IllegalStateException(
                "EditLyricAction fired with no lyric to edit — enableFromSelection should have prevented this");
        }

        var line = holder.requireParentLine();
        LyricEditor.deselectAndOpenOn(scoreView, line, line.getElementIndex(holder));
    }
}
