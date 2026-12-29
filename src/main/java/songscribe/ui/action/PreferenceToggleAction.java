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

import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * A toggle whose checked state is a boolean preference: it starts from the stored value, and each
 * change of the state stores the new one, by whatever route the state changes.
 */
public final class PreferenceToggleAction extends ToggleUIAction {

    /**
     * A preference toggle is a toolbar button, so it always has a name, an icon and a tooltip.
     */
    public record Definition(
        String name,
        ActionPresentation.Icon icon,
        String actionCommand,
        PrefsKey<Boolean> prefsKey,
        String tooltip
    ) {

        ActionPresentation presentation() {
            return new ActionPresentation(name, icon, actionCommand, null, tooltip);
        }
    }

    public PreferenceToggleAction(
        MainFrame mainFrame, MessageCenter messageCenter, Definition definition, AvailabilityRules rules
    ) {
        super(mainFrame, messageCenter, definition.presentation(), rules);
        var prefsKey = definition.prefsKey();
        setSelected(Prefs.get(prefsKey));

        // Do not move this into an override of setSelected: a click on the button changes the
        // state through putValue(SELECTED_KEY) (Swing's AbstractButton.Handler.itemStateChanged),
        // never through setSelected.
        addPropertyChangeListener(event -> {
            if (SELECTED_KEY.equals(event.getPropertyName())) {
                Prefs.put(prefsKey, isSelected());
            }
        });
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
    }
}
