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

import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.ui.UIUtils;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;
import songscribe.ui.component.ScoreViewController;

/** The command that deletes what is selected. */
public final class DeleteAction extends ScoreFocusedEditAction {

    public static DeleteAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new DeleteAction(mainFrame, messageCenter);
    }

    private DeleteAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_EDIT_DELETE.get()).withCommand("edit-delete"),
            AvailabilityRules.DEFAULT.and(
                Flag.DISABLE_WHEN_PLAYING,
                // During a grace note entry a lyric is the only selectable thing, so this deletes a
                // syllable and leaves every element index in place.
                Flag.ENABLED_DURING_GRACE_ENTRY
            )
        );
        var keystrokes = new KeyStroke[] {
            KeyStroke.getKeyStroke(KeyEvent.VK_DELETE, 0),
            KeyStroke.getKeyStroke(KeyEvent.VK_BACK_SPACE, 0),
            KeyStroke.getKeyStroke(
                KeyEvent.VK_BACK_SPACE,
                UIUtils.MENU_SHORTCUT_MASK
            ),
        };

        for (var keystroke : keystrokes) {
            bindKeystroke(keystroke);
        }
    }

    @Override
    protected void performOn(ScoreViewController controller) {
        controller.delete();
    }

    @Override
    protected boolean hasOperand(ScoreView scoreView) {
        return scoreView.getSelectionCoordinator().hasSelection();
    }
}
