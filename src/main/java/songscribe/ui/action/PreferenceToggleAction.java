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

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.prefs.Prefs;
import songscribe.prefs.PrefsKey;

/**
 * A toggle whose checked state is a boolean preference: it is always that of the stored value, and
 * each change of the state stores the new one, by whatever route the state changes.
 */
public final class PreferenceToggleAction extends ToggleUIAction {

    // Never disposed: the action lives for the process.
    private final Bindings bindings = new Bindings();

    public static PreferenceToggleAction createAlwaysShowPageNumbersAction(ActionContext context) {
        return new PreferenceToggleAction(
            context,
            ActionPresentation.named(Strings.ACTION_VIEW_PAGE_NUMBERS_ALWAYS.get())
                .withCommand("always-show-page-numbers"),
            PrefsKey.ALWAYS_SHOW_PAGE_NUMBERS,
            AvailabilityRules.VIEW_ONLY);
    }

    public PreferenceToggleAction(
        ActionContext context,
        ActionPresentation presentation,
        PrefsKey<Boolean> prefsKey,
        AvailabilityRules rules
    ) {
        super(context, presentation, rules);
        bindings.bind(this::setSelected, Prefs.property(prefsKey));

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
