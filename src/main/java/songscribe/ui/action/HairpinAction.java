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
import javax.swing.Action;

import songscribe.Strings;
import songscribe.dom.Hairpin;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;
import songscribe.ui.selection.RangeQueries.HairpinResolution;

/** The command that puts a hairpin of one {@link Hairpin.Kind} on the selection. */
public final class HairpinAction extends UIAction {

    private final Hairpin.Kind kind;

    public static HairpinAction createCrescendoAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new HairpinAction(mainFrame, messageCenter, Hairpin.Kind.CRESCENDO);
    }

    public static HairpinAction createDiminuendoAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new HairpinAction(mainFrame, messageCenter, Hairpin.Kind.DIMINUENDO);
    }

    private HairpinAction(MainFrame mainFrame, MessageCenter messageCenter, Hairpin.Kind kind) {
        // No DISABLE_IN_REST_MODE: with a selection, that flag turns an action off for any rest in
        // it, and a hairpin must stay enabled for a selection with a rest between two notes.
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(new HairpinResolution.Ineligible(kind).nameKey().get())
                .withCommand(kind == Hairpin.Kind.CRESCENDO ? "add-crescendo" : "add-diminuendo")
                .withTooltip(new HairpinResolution.Ineligible(kind).tooltipKey().get()),
            AvailabilityRules.DEFAULT
                .requiring(SelectionRequirement.AT_LEAST_ONE)
                .onSelectedLine(LineRule.DISABLES)
                .and(
                    Flag.DISABLE_WHEN_BAR_SELECTED,
                    Flag.DISABLE_WHEN_PLAYING,
                    Flag.DISABLE_WHEN_EDITING_TEXT
                )
        );
        this.kind = kind;
    }

    @Override
    public boolean updateEnabledState() {
        if (!super.updateEnabledState()) {
            applyLabel(new HairpinResolution.Ineligible(kind));
            return false;
        }

        applyLabel(getMusicEditOperations().resolveHairpinAction(kind));
        return true;
    }

    @Override
    protected boolean enableFromOwnRule() {
        return getMusicEditOperations().resolveHairpinAction(kind) instanceof HairpinResolution.Applicable;
    }

    private void applyLabel(HairpinResolution resolution) {
        putValue(Action.NAME, resolution.nameKey().get());
        putValue(Action.SHORT_DESCRIPTION, resolution.tooltipKey().get());
    }

    @Override
    protected void performAction(ActionEvent e) {
        getMusicEditOperations().addHairpinToSelection(kind);
    }
}
