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

package songscribe.ui.component.toolbar;

import songscribe.ui.action.Actions;
import songscribe.ui.component.ScoreViewController;
import songscribe.ui.component.ToolbarButton;
import songscribe.ui.component.TupletPopupButton;

public class ModifyNoteToolbar extends Toolbar {

    public ModifyNoteToolbar(ScoreViewController controller, Actions actions) {
        add(new ToolbarButton(actions.glissandoAction));
        add(new ToolbarButton(actions.fallAction));
        add(new ToolbarButton(actions.toggleBeamAction));
        add(new ToolbarButton(actions.toggleTieAction));
        add(new TupletPopupButton(controller, actions));
        add(new ToolbarButton(actions.flipStemDirectionAction));
        add(new ToolbarButton(actions.editLyricAction));
    }
}
