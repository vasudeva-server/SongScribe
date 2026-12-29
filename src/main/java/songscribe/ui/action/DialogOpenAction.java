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
import java.util.function.Function;

import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.dialog.BaseDialog;

/**
 * An action that builds a dialog for each opening, because a dialog serves one.
 */
public abstract class DialogOpenAction<T extends BaseDialog> extends UIAction {

    private final Function<? super MainFrame, ? extends T> dialogFactory;

    /**
     * @param dialogFactory must build a new dialog on each call
     */
    protected DialogOpenAction(
        MainFrame mainFrame, MessageCenter messageCenter,
        ActionPresentation presentation,
        Function<? super MainFrame, ? extends T> dialogFactory,
        AvailabilityRules rules
    ) {
        super(mainFrame, messageCenter, presentation, rules.and(Flag.OPENS_DIALOG));
        this.dialogFactory = dialogFactory;
    }

    @Override
    protected void performAction(ActionEvent e) {
        open(BaseDialog::show);
    }

    /**
     * {@code show} receives a dialog that has never been shown and must put it on screen; it
     * must not retain it, since a dialog serves one opening and is disposed on close.
     */
    protected void open(Consumer<? super T> show) {
        show.accept(dialogFactory.apply(getMainFrame()));
    }
}
