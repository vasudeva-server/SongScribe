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
import java.awt.event.InputEvent;
import java.awt.event.KeyEvent;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.dom.OpName;
import songscribe.ui.UIUtils;
import songscribe.ui.component.LinePlacement;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/** A command that adds an empty line at one {@link LinePlacement}. */
public final class InsertLineAction extends UIAction {

    private final LinePlacement placement;

    public static InsertLineAction createAddLineAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new InsertLineAction(mainFrame, messageCenter, LinePlacement.ADD_AT_END);
    }

    public static InsertLineAction createInsertLineBeforeAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new InsertLineAction(mainFrame, messageCenter, LinePlacement.INSERT_BEFORE);
    }

    public static InsertLineAction createInsertLineAfterAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new InsertLineAction(mainFrame, messageCenter, LinePlacement.INSERT_AFTER);
    }

    private InsertLineAction(MainFrame mainFrame, MessageCenter messageCenter, LinePlacement placement) {
        super(
            mainFrame, messageCenter,
            ActionPresentation.named(getName(placement))
                .withCommand(getActionCommand(placement))
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_ENTER, getAcceleratorModifiers(placement))),
            AvailabilityRules.DEFAULT.and(Flag.DISABLE_WHEN_PLAYING, Flag.DISABLE_WHEN_EDITING_TEXT)
        );
        this.placement = placement;
    }

    @Override
    public OpName getUndoOpName() {
        return OpName.of(Strings.ACTION_EDIT_OP_INSERT_LINE);
    }

    private static String getName(LinePlacement placement) {
        var key = switch (placement) {
            case ADD_AT_END -> Strings.MENU_EDIT_INSERT_LINE_AT_END;
            case INSERT_BEFORE -> Strings.MENU_EDIT_INSERT_LINE_BEFORE;
            case INSERT_AFTER -> Strings.MENU_EDIT_INSERT_LINE_AFTER;
        };

        return key.get();
    }

    private static String getActionCommand(LinePlacement placement) {
        return switch (placement) {
            case ADD_AT_END -> "add-line";
            case INSERT_BEFORE -> "insert-line-before";
            case INSERT_AFTER -> "insert-line-after";
        };
    }

    private static int getAcceleratorModifiers(LinePlacement placement) {
        return switch (placement) {
            case ADD_AT_END -> UIUtils.MENU_SHORTCUT_MASK;
            case INSERT_BEFORE -> UIUtils.MENU_SHORTCUT_MASK | InputEvent.SHIFT_DOWN_MASK;
            case INSERT_AFTER -> UIUtils.MENU_SHORTCUT_MASK | InputEvent.ALT_DOWN_MASK;
        };
    }

    @Override
    protected void performAction(ActionEvent e) {
        getScoreViewController().insertLine(placement);
    }

    @Override
    protected boolean enableFromOwnRule() {
        return !placement.requiresLineSelection() ||
            getScoreView().getSelectionCoordinator().isLineSelected();
    }
}
