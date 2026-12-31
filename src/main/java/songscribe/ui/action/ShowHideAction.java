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
 * Shows or hides one thing that the score has on the screen, as a preference. Its name says which of
 * the two it does next.
 */
public final class ShowHideAction extends UIAction {

    private record Definition(
        PrefsKey<Boolean> isShown, String actionCommand, Strings.PlainKey showName, Strings.PlainKey hideName
    ) {

        private String nameWhile(boolean shown) {
            return (shown ? hideName : showName).get();
        }
    }

    private final PrefsKey<Boolean> isShown;

    // Never disposed: the action lives for the process.
    private final Bindings bindings = new Bindings();

    public static ShowHideAction createCopyrightAction(ActionContext context) {
        return new ShowHideAction(context, new Definition(
            PrefsKey.SHOW_COPYRIGHT,
            "toggle-copyright",
            Strings.ACTION_VIEW_COPYRIGHT_SHOW,
            Strings.ACTION_VIEW_COPYRIGHT_HIDE));
    }

    public static ShowHideAction createPrintableAreaAction(ActionContext context) {
        return new ShowHideAction(context, new Definition(
            PrefsKey.SHOW_PRINTABLE_AREA,
            "toggle-printable-area",
            Strings.ACTION_VIEW_PRINTABLE_AREA_SHOW,
            Strings.ACTION_VIEW_PRINTABLE_AREA_HIDE));
    }

    private ShowHideAction(ActionContext context, Definition definition) {
        super(
            context,
            ActionPresentation.named(definition.nameWhile(Prefs.get(definition.isShown())))
                .withCommand(definition.actionCommand()),
            AvailabilityRules.VIEW_ONLY
        );

        isShown = definition.isShown();
        bindings.bind(name -> putValue(NAME, name), Prefs.property(isShown), definition::nameWhile);
    }

    @Override
    protected void performAction(ActionEvent e) {
        Prefs.put(isShown, !Prefs.get(isShown));
    }
}
