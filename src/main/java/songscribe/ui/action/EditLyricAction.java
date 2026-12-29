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
import songscribe.ui.UIUtils;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

import static java.awt.event.KeyEvent.VK_L;

/** The command that opens the lyric editor for the selected element's syllable. */
public final class EditLyricAction extends UIAction {

    private static final AvailabilityRules RULES = AvailabilityRules.DEFAULT
        .requiring(SelectionRequirement.SINGLE)
        .onSelectedLine(LineRule.DISABLES)
        .and(
            Flag.DISABLE_WHEN_PLAYING,
            Flag.DISABLE_WHEN_EDITING_TEXT,
            Flag.DISABLE_WHEN_SONG_EMPTY
        );

    public static EditLyricAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new EditLyricAction(mainFrame, messageCenter);
    }

    private EditLyricAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_EDIT_LYRIC.get())
                .withGlyphIcon("\uEF6E", 22)
                .withCommand("edit-lyric")
                .withTooltip(Strings.ACTION_EDIT_LYRIC_TOOLTIP.get())
                .withAccelerator(KeyStroke.getKeyStroke(VK_L, UIUtils.MENU_SHORTCUT_MASK)),
            RULES
        );
    }

    @Override
    protected boolean enableFromOwnRule() {
        return getScoreView().getSelectionCoordinator().getSelectedSyllableHolder() != null;
    }

    @Override
    protected void performAction(ActionEvent e) {
        getScoreView().editLyricOnSelection();
    }
}
