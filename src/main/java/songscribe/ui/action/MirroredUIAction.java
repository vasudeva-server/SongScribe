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

/**
 * An action whose checked state mirrors state that lives elsewhere, such as focus or the
 * visibility of a panel. The checked state is right after every click and every keyboard
 * shortcut, also when they change nothing.
 */
public abstract non-sealed class MirroredUIAction extends SelectableUIAction {

    protected MirroredUIAction(
        ActionContext context, ActionPresentation presentation, AvailabilityRules rules
    ) {
        super(context, presentation, rules);
    }

    /** Read also while the action is disabled. */
    protected abstract boolean mirroredState();

    protected abstract void changeMirroredState();

    /** Must be called whenever the mirrored state changes other than through this action. */
    public final void mirror() {
        setSelected(mirroredState());
    }

    @Override
    protected final void performAction(ActionEvent e) {
        changeMirroredState();

        // A Swing button or menu item flips the check mark before it performs the action, and a change to
        // the state that the song or the view has already notifies nothing.
        mirror();
    }
}
