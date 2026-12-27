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
import java.util.function.Consumer;
import java.util.function.Predicate;
import javax.swing.KeyStroke;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.ui.UIUtils;
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.ZoomController;
import songscribe.ui.ZoomStop;
import songscribe.ui.component.MainFrame;
import songscribe.ui.component.ScoreView;

public final class ZoomAction extends UIAction {

    public static final int ZOOM_ICON_SIZE = 18;

    private final Consumer<ScoreView> zoomOperation;
    private final Predicate<ZoomPercent> enabledAtPercent;

    // Never disposed: the action lives for the process.
    private final Bindings bindings = new Bindings();

    public static ZoomAction createZoomInAction(MainFrame mainFrame) {
        return new ZoomAction(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_ZOOM_IN))
                .withGlyphIcon("\uEF18", ZOOM_ICON_SIZE)
                .withCommand("zoom-in")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, UIUtils.MENU_SHORTCUT_MASK)),
            ZoomController::zoomIn,
            percent -> ZoomStop.above(percent) != null
        );
    }

    public static ZoomAction createZoomOutAction(MainFrame mainFrame) {
        return new ZoomAction(
            mainFrame,
            ActionPresentation.named(Strings.get(Strings.ACTION_ZOOM_OUT))
                .withGlyphIcon("\uEF16", ZOOM_ICON_SIZE)
                .withCommand("zoom-out")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, UIUtils.MENU_SHORTCUT_MASK)),
            ZoomController::zoomOut,
            percent -> ZoomStop.below(percent) != null
        );
    }

    private ZoomAction(
        MainFrame mainFrame,
        ActionPresentation presentation,
        Consumer<ScoreView> zoomOperation,
        Predicate<ZoomPercent> enabledAtPercent
    ) {
        super(
            mainFrame,
            presentation,
            Flag.DISABLE_WHEN_EDITING_TEXT,
            // Changes the view only; a host preview it retargets keeps its place on the line.
            Flag.ENABLED_DURING_GRACE_ENTRY
        );

        this.zoomOperation = zoomOperation;
        this.enabledAtPercent = enabledAtPercent;
        var zoomPercent = getScoreView().zoomPercent();
        setEnabled(enabledAtPercent.test(zoomPercent.get()));
        bindings.onNotify(zoomPercent, this::updateEnabledState);
    }

    @Override
    protected void performAction(ActionEvent e) {
        zoomOperation.accept(getScoreView());
    }

    @Override
    protected boolean enableFromOwnRule() {
        return enabledAtPercent.test(getScoreView().zoomPercent().get());
    }
}
