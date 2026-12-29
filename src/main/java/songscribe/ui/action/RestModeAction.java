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
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.dom.StaffElement;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.edit.EntryChoices;

/** The toggle that makes the next click enter a rest. It changes no selected element. */
public final class RestModeAction extends ToggleUIAction implements UIAction.EntryChooser<StaffElement> {

    public static RestModeAction createAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new RestModeAction(mainFrame, messageCenter);
    }

    private RestModeAction(MainFrame mainFrame, MessageCenter messageCenter) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_REST_MODE.get())
                .withGlyphIcon("\uF371", 22)
                .withCommand("rest-mode")
                .withTooltip(Strings.ACTION_REST_MODE_TOOLTIP.get())
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_R, 0)),
            AvailabilityRules.DEFAULT
                .requiring(SelectionRequirement.EMPTY)
                .onSelectedLine(LineRule.DISABLES)
                .and(
                    Flag.DISABLE_WHEN_PLAYING,
                    Flag.DISABLE_WHEN_BAR_SELECTED,
                    Flag.DISABLE_WHEN_EDITING_TEXT,
                    Flag.DISABLE_WHEN_GRACE_DURATION_SELECTED
                )
        );
    }

    @Override
    public @Nullable StaffElement admit(StaffElement element) {
        return element.asDurationElement();
    }

    @Override
    public boolean matchesElement(StaffElement element) {
        return element.getType().isRest();
    }

    @Override
    public boolean isChosenIn(EntryChoices choices) {
        return choices.restMode();
    }

    @Override
    public EntryChoices chosenIn(EntryChoices choices, Toggle toggle) {
        return choices.withRestMode(toggle == Toggle.APPLY);
    }

    @Override
    protected void applySelectedState(ActionEvent e) {
        choose();
    }
}
