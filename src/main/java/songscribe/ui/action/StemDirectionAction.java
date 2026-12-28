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

import songscribe.Strings;
import songscribe.dom.OpName;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.component.MainFrame;

/** A command that sets which way the stems of the selected notes point. */
public final class StemDirectionAction extends UIAction {

    private static final int FLIP_ICON_SIZE = 18;

    private final Consumer<? super MusicEditOperations> operation;
    private final OpName undoOpName;

    public static StemDirectionAction createFlipAction(MainFrame mainFrame) {
        return new StemDirectionAction(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_STEM_FLIP))
                .withGlyphIcon("\uF374", FLIP_ICON_SIZE)
                .withCommand("flip-stem-direction")
                .withTooltip(Strings.get(Strings.ACTION_STEM_FLIP_TOOLTIP)),
            MusicEditOperations::flipStemDirection,
            OpName.of(Strings.ACTION_EDIT_OP_FLIP_STEM)
        );
    }

    public static StemDirectionAction createAutoAction(MainFrame mainFrame) {
        return new StemDirectionAction(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_STEM_AUTO))
                .withCommand("auto-stem-direction")
                .withTooltip(Strings.get(Strings.ACTION_STEM_AUTO_TOOLTIP)),
            MusicEditOperations::autoStemDirection,
            OpName.of(Strings.ACTION_EDIT_OP_AUTO_STEM)
        );
    }

    private StemDirectionAction(
        MainFrame mainFrame,
        ActionPresentation presentation,
        Consumer<? super MusicEditOperations> operation,
        OpName undoOpName
    ) {
        super(
            mainFrame,
            presentation,
            AvailabilityRules.DEFAULT
                .requiring(SelectionRequirement.AT_LEAST_ONE)
                .onSelectedLine(LineRule.DISABLES)
                .and(
                    Flag.DISABLE_WHEN_BAR_SELECTED,
                    Flag.DISABLE_WHEN_PLAYING,
                    Flag.DISABLE_WHEN_EDITING_TEXT
                )
        );
        this.operation = operation;
        this.undoOpName = undoOpName;
    }

    @Override
    public OpName getUndoOpName() {
        return undoOpName;
    }

    @Override
    protected boolean enableFromOwnRule() {
        return getMusicEditOperations().canModifyStemDirection();
    }

    @Override
    protected void performAction(ActionEvent e) {
        operation.accept(getMusicEditOperations());
    }
}
