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

/**
 * Opens the Settings dialog.
 */
public final class PreferencesOpenAction
    extends DialogOpenAction<PreferencesDialog>
    implements UIAction.AppMenuAction {

    private static final String NATIVE_MENU_TITLE = "Settings";

    public static PreferencesOpenAction createAction(MainFrame mainFrame) {
        return new PreferencesOpenAction(mainFrame);
    }

    private PreferencesOpenAction(MainFrame mainFrame) {
        // A preference change re-lays the score out without moving an element to another index,
        // so a grace note entry keeps going underneath the dialog.
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_SETTINGS)).withCommand("settings"),
            PreferencesDialog::new,
            AvailabilityRules.DEFAULT.and(Flag.ENABLED_DURING_GRACE_ENTRY)
        );
    }

    @Override
    public String getNativeMenuTitle() {
        return NATIVE_MENU_TITLE;
    }
}
