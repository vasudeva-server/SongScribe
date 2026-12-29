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
import java.util.function.Consumer;

import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * An action that opens the dialog of a mark on the one selected element.
 */
abstract class MarkDialogOpenAction extends UIAction {

    private final Consumer<? super MainFrame> opener;

    /**
     * @param opener     may rely on exactly one element being selected
     * @param extraFlags the availability flags that this command adds to those of every such command
     */
    protected MarkDialogOpenAction(
        MainFrame mainFrame, MessageCenter messageCenter,
        ActionPresentation presentation,
        Consumer<? super MainFrame> opener,
        UIAction.Flag... extraFlags
    ) {
        super(
            mainFrame, messageCenter,
            presentation,
            AvailabilityRules.DEFAULT
                .requiring(SelectionRequirement.SINGLE)
                .onSelectedLine(LineRule.DISABLES)
                .and(Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT, Flag.OPENS_DIALOG)
                .and(extraFlags)
        );
        this.opener = opener;
    }

    /** Must answer false where the opener cannot take the selected element. */
    @Override
    protected abstract boolean enableFromOwnRule();

    @Override
    protected final void performAction(ActionEvent e) {
        opener.accept(getMainFrame());
    }
}
