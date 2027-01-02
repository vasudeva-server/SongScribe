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

import java.awt.event.KeyEvent;
import java.util.Map;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.ui.UIUtils;
import songscribe.ui.ZoomStop;

/**
 * Jumps the score zoom straight to one {@link ZoomStop}. The action is checked while the score is at
 * that zoom.
 */
public final class ZoomStopAction extends MirroredUIAction {

    private static final Map<ZoomStop, Integer> VIRTUAL_KEYS = Map.of(
        ZoomStop.NATURAL, KeyEvent.VK_1,
        ZoomStop.PERCENT_200, KeyEvent.VK_2,
        ZoomStop.PERCENT_300, KeyEvent.VK_3,
        ZoomStop.PERCENT_400, KeyEvent.VK_4,
        ZoomStop.HIGHEST, KeyEvent.VK_8
    );

    private final ZoomStop zoomStop;

    // Never disposed: the action lives for the process.
    private final Bindings bindings = new Bindings();

    public static ZoomStopAction createAction(ActionContext context, ZoomStop zoomStop) {
        var percentValue = zoomStop.getPercent().value();
        var presentation = ActionPresentation.named(Strings.STATUS_ZOOM_PERCENT.format(percentValue))
            .withCommand("zoom-level-" + percentValue);
        var virtualKey = VIRTUAL_KEYS.get(zoomStop);

        if (virtualKey != null) {
            presentation = presentation.withAccelerator(
                KeyStroke.getKeyStroke(virtualKey, UIUtils.MENU_SHORTCUT_MASK));
        }

        return new ZoomStopAction(context, presentation, zoomStop);
    }

    private ZoomStopAction(
        ActionContext context, ActionPresentation presentation, ZoomStop zoomStop
    ) {
        super(context, presentation, AvailabilityRules.VIEW_ONLY);

        this.zoomStop = zoomStop;
        bindings.onNotify(getScoreView().zoomPercent(), this::mirror);
        mirror();
    }

    @Override
    protected boolean mirroredState() {
        return getScoreView().zoomPercent().get().equals(zoomStop.getPercent());
    }

    @Override
    protected void changeMirroredState() {
        getScoreView().zoomTo(zoomStop.getPercent());
    }
}
