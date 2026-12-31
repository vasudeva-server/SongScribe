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
 * Shows or hides the copyright line of the score on the screen. Its name says which of the two it
 * does next.
 */
public final class ToggleCopyrightAction extends UIAction {

    // Never disposed: the action lives for the process.
    private final Bindings bindings = new Bindings();

    public static ToggleCopyrightAction createAction(ActionContext context) {
        return new ToggleCopyrightAction(context);
    }

    private ToggleCopyrightAction(ActionContext context) {
        super(
            context,
            ActionPresentation.named(nameWhile(Prefs.get(PrefsKey.SHOW_COPYRIGHT)))
                .withCommand("toggle-copyright"),
            AvailabilityRules.VIEW_ONLY
        );

        bindings.bind(
            name -> putValue(NAME, name),
            Prefs.property(PrefsKey.SHOW_COPYRIGHT),
            ToggleCopyrightAction::nameWhile);
    }

    private static String nameWhile(boolean shown) {
        return (shown ? Strings.ACTION_VIEW_COPYRIGHT_HIDE : Strings.ACTION_VIEW_COPYRIGHT_SHOW).get();
    }

    @Override
    protected void performAction(ActionEvent e) {
        Prefs.put(PrefsKey.SHOW_COPYRIGHT, !Prefs.get(PrefsKey.SHOW_COPYRIGHT));
    }
}
