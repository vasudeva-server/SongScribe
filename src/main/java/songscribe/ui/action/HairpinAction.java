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
import songscribe.ui.component.MainFrame;
import songscribe.ui.selection.RangeQueries.HairpinResolution;

public final class HairpinAction extends UIAction {

    private final Hairpin.Kind kind;

    public static HairpinAction createCrescendoAction(MainFrame mainFrame) {
        return new HairpinAction(mainFrame, Hairpin.Kind.CRESCENDO);
    }

    public static HairpinAction createDiminuendoAction(MainFrame mainFrame) {
        return new HairpinAction(mainFrame, Hairpin.Kind.DIMINUENDO);
    }

    private HairpinAction(MainFrame mainFrame, Hairpin.Kind kind) {
        // DISABLE_IN_REST_MODE is deliberately absent. With it, a selection that contains a
        // rest would disable both hairpins, and a selection with a rest between two notes
        // must keep them enabled. The resolution in enableFromOwnRule() could not recover from
        // it, because that runs only when every flag already allows the action.
        // resolveHairpinAction() answers for rests through Hairpin.spanning: rests inside
        // the selection are fine, and a rest at either end makes the selection INELIGIBLE.
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(new HairpinResolution.Ineligible(kind).nameKey()))
                .withCommand(kind == Hairpin.Kind.CRESCENDO ? "add-crescendo" : "add-diminuendo")
                .withTooltip(Strings.get(new HairpinResolution.Ineligible(kind).tooltipKey())),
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
            // Nothing else resets the label.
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
        putValue(Action.NAME, Strings.get(resolution.nameKey()));
        putValue(Action.SHORT_DESCRIPTION, Strings.get(resolution.tooltipKey()));
    }

    @Override
    protected void performAction(ActionEvent e) {
        getMusicEditOperations().addHairpinToSelection(kind);
    }
}
