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
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.ZoomController;
import songscribe.ui.component.MainFrame;
import songscribe.util.UIUtils;

/**
 * Jumps the score zoom straight to one {@link ZoomController} stop.
 */
public final class ZoomLevelAction extends UIAction {

    /**
     * Every percent listed here is a {@link ZoomController#ZOOM_LEVEL_PERCENTS} stop.
     */
    private static final List<ZoomLevelShortcut> ZOOM_LEVEL_SHORTCUTS = List.of(
        new ZoomLevelShortcut(new ZoomPercent(100), KeyEvent.VK_1),
        new ZoomLevelShortcut(new ZoomPercent(200), KeyEvent.VK_2),
        new ZoomLevelShortcut(new ZoomPercent(300), KeyEvent.VK_3),
        new ZoomLevelShortcut(new ZoomPercent(400), KeyEvent.VK_4),
        new ZoomLevelShortcut(new ZoomPercent(800), KeyEvent.VK_8)
    );

    static {
        var strandedPercents = ZOOM_LEVEL_SHORTCUTS.stream()
            .map(ZoomLevelShortcut::zoomPercent)
            .filter(percent -> !ZoomController.ZOOM_LEVEL_PERCENTS.contains(percent))
            .toList();

        if (!strandedPercents.isEmpty()) {
            throw new IllegalStateException(
                "Zoom shortcut percents with no ZoomController zoom stop: " + strandedPercents
            );
        }
    }

    private final ZoomPercent zoomPercent;

    public static List<ZoomLevelAction> createActions(MainFrame mainFrame) {
        return ZOOM_LEVEL_SHORTCUTS.stream()
            .map(shortcut -> new ZoomLevelAction(mainFrame, shortcut))
            .toList();
    }

    private ZoomLevelAction(MainFrame mainFrame, ZoomLevelShortcut shortcut) {
        super(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_ZOOM_LEVEL, shortcut.zoomPercent().value()))
                .withCommand("zoom-level-" + shortcut.zoomPercent().value())
                .withAccelerator(KeyStroke.getKeyStroke(shortcut.virtualKey(), UIUtils.MENU_SHORTCUT_MASK)),
            Flag.DISABLE_WHEN_EDITING_TEXT,
            // Changes the view only; the preview it retargets keeps grace mode's locked x.
            Flag.ENABLED_IN_GRACE_MODE
        );

        zoomPercent = shortcut.zoomPercent();
    }

    public ZoomPercent getZoomPercent() {
        return zoomPercent;
    }

    @Override
    protected void performAction(ActionEvent e) {
        ZoomController.setZoomPercent(getScoreView(), zoomPercent);
    }

    private record ZoomLevelShortcut(ZoomPercent zoomPercent, int virtualKey) {}
}
