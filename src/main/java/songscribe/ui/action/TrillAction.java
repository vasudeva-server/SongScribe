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

import songscribe.Strings;
import songscribe.dom.Trill;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/** The command that toggles a {@link Trill} on the selection. */
public final class TrillAction extends SelectionMirroredUIAction {

    public static TrillAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new TrillAction(mainFrame, messageCenter);
    }

    private TrillAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_TRILL.get())
                .withCommand("trill")
                .withTooltip(Strings.ACTION_TRILL_TOOLTIP.get()),
            AvailabilityRules.DEFAULT
                .requiring(SelectionRequirement.AT_LEAST_ONE)
                .onSelectedLine(LineRule.DISABLES)
                .and(Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT)
        );
    }

    @Override
    protected boolean enableFromOwnRule() {
        return getMusicEditOperations().canToggleTrill();
    }

    @Override
    protected boolean mirroredState() {
        return getMusicEditOperations().selectionHasTrill();
    }

    @Override
    protected void performEdit() {
        getMusicEditOperations().toggleTrill();
    }
}
