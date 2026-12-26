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
import java.util.List;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.ui.ZoomController;
import songscribe.ui.ZoomStop;
import songscribe.ui.component.MainFrame;
import songscribe.util.UIUtils;

/**
 * Jumps the score zoom straight to one {@link ZoomStop}.
 */
public final class ZoomStopAction extends UIAction {

    private static final List<ZoomStopShortcut> ZOOM_STOP_SHORTCUTS = List.of(
        new ZoomStopShortcut(ZoomStop.NATURAL, KeyEvent.VK_1),
        new ZoomStopShortcut(ZoomStop.PERCENT_200, KeyEvent.VK_2),
        new ZoomStopShortcut(ZoomStop.PERCENT_300, KeyEvent.VK_3),
        new ZoomStopShortcut(ZoomStop.PERCENT_400, KeyEvent.VK_4),
        new ZoomStopShortcut(ZoomStop.HIGHEST, KeyEvent.VK_8)
    );

    private final ZoomStop zoomStop;

    public static List<ZoomStopAction> createActions(MainFrame mainFrame) {
        return ZOOM_STOP_SHORTCUTS.stream()
            .map(shortcut -> new ZoomStopAction(mainFrame, shortcut))
            .toList();
    }

    private ZoomStopAction(MainFrame mainFrame, ZoomStopShortcut shortcut) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_ZOOM_LEVEL, shortcut.percentValue()))
                .withCommand("zoom-level-" + shortcut.percentValue())
                .withAccelerator(KeyStroke.getKeyStroke(shortcut.virtualKey(), UIUtils.MENU_SHORTCUT_MASK)),
            Flag.DISABLE_WHEN_EDITING_TEXT,
            // Changes the view only; a host preview it retargets keeps its place on the line.
            Flag.ENABLED_DURING_GRACE_ENTRY
        );

        zoomStop = shortcut.zoomStop();
    }

    public ZoomStop getZoomStop() {
        return zoomStop;
    }

    @Override
    protected void performAction(ActionEvent e) {
        ZoomController.setZoomPercent(getScoreView(), zoomStop.getPercent());
    }

    private record ZoomStopShortcut(ZoomStop zoomStop, int virtualKey) {

        int percentValue() {
            return zoomStop.getPercent().value();
        }
    }
}
