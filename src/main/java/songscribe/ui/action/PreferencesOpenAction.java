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

import songscribe.Strings;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.PreferencesDialog;

public class PreferencesOpenAction
    extends DialogOpenAction<PreferencesDialog>
    implements UIAction.AppMenuAction {

    private static final String NATIVE_MENU_TITLE = "Settings";

    public PreferencesOpenAction(MainFrame mainFrame) {
        // Modeless, and a preference change re-lays the score out without moving an element
        // to another index, so the mouse interaction grace mode is in keeps going underneath it.
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_SETTINGS)).withCommand("settings"),
            PreferencesDialog::new,
            Flag.ENABLED_IN_GRACE_MODE
        );
    }

    @Override
    public String getNativeMenuTitle() {
        return NATIVE_MENU_TITLE;
    }
}
