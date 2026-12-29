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
package songscribe.ui.dialog;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.ui.component.MainFrame;
import songscribe.util.Copyable;

/**
 * Base dialog for adding, changing or removing one mark on the score: an attachment on a staff
 * element, or the song's own tempo, which is only ever changed.
 *
 * <p>A {@code null} existing value means that there is no mark yet, and the dialog is open to add
 * one.
 *
 * <p>When {@link #populate} was given a mark, {@link #gather} on the untouched dialog must answer a
 * value equal to it. Any other answer counts as a change, so an OK that the user meant to do nothing
 * adds an undo step.
 *
 * @param <C> the mark's value type, never a node of the document graph
 */
public abstract class MarkDialog<C extends Copyable<C>> extends StandardDialog<@Nullable C, C> {

    protected MarkDialog(MainFrame mainFrame, String title, DialogOps<? extends @Nullable C, C> ops) {
        super(mainFrame, title, ops);
    }

    @Override
    protected final String okButtonLabel(@Nullable C existingChange) {
        var adding = existingChange == null;

        var key = adding ? Strings.LABEL_BUTTON_ADD : Strings.LABEL_BUTTON_MODIFY;

        return key.get();
    }
}
