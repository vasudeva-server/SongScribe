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

import songscribe.ui.Mode;
import songscribe.ui.component.MainFrame;

/**
 * The commands that put the score view into a mode, one for each {@link Mode}. All of them are
 * always enabled or disabled together.
 */
public final class ModeActions {

    private final ModeAction selectModeAction;
    private final ModeAction editModeAction;

    public static ModeActions create(MainFrame mainFrame) {
        return new ModeActions(mainFrame);
    }

    private ModeActions(MainFrame mainFrame) {
        selectModeAction = ModeAction.createSelectModeAction(mainFrame);
        editModeAction = ModeAction.createEditModeAction(mainFrame);
    }

    public ModeAction of(Mode mode) {
        return switch (mode) {
            case SELECT -> selectModeAction;
            case EDIT -> editModeAction;
        };
    }
}
