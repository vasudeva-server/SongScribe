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

import songscribe.dom.ElementType;
import songscribe.dom.StaffElement;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.edit.EntryChoices;

/** An entry that stands for one element type, which it chooses for the next click to enter. */
public abstract sealed class ElementTypeAction extends StickyUIAction
    implements UIAction.EntryChooser<StaffElement>
    permits DurationTypeAction, GraceNoteAction, BarTypeAction, BreathMarkAction {

    static final AvailabilityRules DURATION_RULES = AvailabilityRules.DEFAULT
        .onSelectedLine(LineRule.DISABLES)
        .and(Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT);

    static final AvailabilityRules NON_DURATION_RULES = AvailabilityRules.DEFAULT
        .onSelectedLine(LineRule.DISABLES)
        .and(Flag.DISABLE_IN_REST_MODE, Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT);

    private final ElementType type;

    ElementTypeAction(
        MainFrame mainFrame, MessageCenter messageCenter,
        ElementType type,
        ActionPresentation presentation,
        AvailabilityRules rules
    ) {
        super(mainFrame, messageCenter, presentation, rules);
        this.type = type;
    }

    final ElementType type() {
        return type;
    }

    @Override
    public boolean matchesElement(StaffElement element) {
        return element.getType().toNote() == type;
    }

    @Override
    public boolean isChosenIn(EntryChoices choices) {
        return choices.type() == type;
    }

    @Override
    public EntryChoices chosenIn(EntryChoices choices, Toggle toggle) {
        // A sticky action cannot be unchecked, so there is no type to take away.
        return choices.withType(type);
    }
}
