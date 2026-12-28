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

package songscribe.ui.component;

import java.util.List;
import javax.swing.event.PopupMenuEvent;

import net.engio.mbassy.listener.Handler;

import songscribe.Strings;
import songscribe.dom.TupletGrade;
import songscribe.message.MessageSubscription;
import songscribe.message.notification.DocumentDidLoadNotification;
import songscribe.message.notification.MusicSelectionDidChangeNotification;
import songscribe.message.notification.SongDidChangeNotification;
import songscribe.ui.MusicEditOperations;
import songscribe.ui.ToolTip;
import songscribe.ui.action.Actions;
import songscribe.ui.action.TupletAction;
import songscribe.ui.menu.TupletMenuItems;

public class TupletPopupButton extends PopupMenuButton {

    private final MusicEditOperations operations;

    private final List<TupletAction> tupletActions;

    public TupletPopupButton(MusicEditOperations operations, Actions actions) {
        super(
            actions.tupletActions,
            actions.tupletAction(TupletGrade.TRIPLET),
            ItemStyle.RADIO,
            ToolTip.of(new ToolTip.Section(
                Strings.get(Strings.TOOLTIP_TUPLET_TITLE), Strings.get(Strings.TOOLTIP_TUPLET)))
        );
        this.operations = operations;
        tupletActions = actions.tupletActions;
        MessageSubscription.addProcessListener(this);
    }

    @Override
    public void popupMenuWillBecomeVisible(PopupMenuEvent e) {
        TupletMenuItems.rebuild(popup(), tupletActions);
        super.popupMenuWillBecomeVisible(e);
    }

    @Handler
    public void musicSelectionDidChange(MusicSelectionDidChangeNotification message) {
        updateDefaultAction();
    }

    /**
     * Which grades are valid depends on the notes and the beat, so an edit that changes neither
     * the selection nor the caret can still change the answer; otherwise clicking a stale grade
     * would fail the validator's own precondition.
     */
    @Handler
    public void songDidChange(SongDidChangeNotification message) {
        updateDefaultAction();
    }

    @Handler
    public void documentDidLoad(DocumentDidLoadNotification message) {
        updateDefaultAction();
    }

    /**
     * When no grade applies the previous default is kept: the whole button is disabled.
     */
    private void updateDefaultAction() {
        var menuState = operations.tupletMenuState();

        for (var action : tupletActions) {
            if (menuState.validGrades().contains(action.getGrade())) {
                showOnFace(action);
                return;
            }
        }
    }
}
