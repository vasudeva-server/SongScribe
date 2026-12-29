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
import java.util.function.Function;
import javax.swing.KeyStroke;

import org.jspecify.annotations.Nullable;

import songscribe.Strings;
import songscribe.binding.Bindings;
import songscribe.error.RuntimeError;
import songscribe.ui.UIUtils;
import songscribe.ui.ViewScale.ZoomPercent;
import songscribe.ui.ZoomStop;
import songscribe.message.MessageCenter;
import songscribe.ui.component.MainFrame;

/**
 * Zoom In or Zoom Out: takes the score to the nearest {@link ZoomStop} in its direction.
 */
public final class ZoomAction extends UIAction {

    // Changes the view only, so a host preview and a pending placement keep their place on the line.
    static final AvailabilityRules ZOOM_RULES =
        AvailabilityRules.DEFAULT.and(Flag.ENABLED_DURING_GRACE_ENTRY, Flag.ENABLED_DURING_PLACEMENT);

    private static final int ZOOM_ICON_SIZE = 18;

    /** Null at a percent with no stop further in this action's direction. */
    private final Function<ZoomPercent, @Nullable ZoomStop> nextStop;

    // Never disposed: the action lives for the process.
    private final Bindings bindings = new Bindings();

    public static ZoomAction createZoomInAction(MainFrame mainFrame, MessageCenter messageCenter) {
        var action = new ZoomAction(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_ZOOM_IN.get())
                .withGlyphIcon("\uEF18", ZOOM_ICON_SIZE)
                .withCommand("zoom-in")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_EQUALS, UIUtils.MENU_SHORTCUT_MASK)),
            ZoomStop::above
        );

        // Cmd+Shift+= is a secondary accelerator for zoom-in (alongside Cmd+=), matching
        // the common "=" / "+" key ambiguity across keyboard layouts.
        action.bindKeystroke(KeyStroke.getKeyStroke(
            KeyEvent.VK_EQUALS, UIUtils.MENU_SHORTCUT_MASK | InputEvent.SHIFT_DOWN_MASK));

        return action;
    }

    public static ZoomAction createZoomOutAction(MainFrame mainFrame, MessageCenter messageCenter) {
        return new ZoomAction(
            mainFrame, messageCenter,
            ActionPresentation.named(Strings.ACTION_ZOOM_OUT.get())
                .withGlyphIcon("\uEF16", ZOOM_ICON_SIZE)
                .withCommand("zoom-out")
                .withAccelerator(KeyStroke.getKeyStroke(KeyEvent.VK_MINUS, UIUtils.MENU_SHORTCUT_MASK)),
            ZoomStop::below
        );
    }

    private ZoomAction(
        MainFrame mainFrame, MessageCenter messageCenter,
        ActionPresentation presentation,
        Function<ZoomPercent, @Nullable ZoomStop> nextStop
    ) {
        super(mainFrame, messageCenter, presentation, ZOOM_RULES);

        this.nextStop = nextStop;
        bindings.onNotify(getScoreView().zoomPercent(), this::updateEnabledState);
    }

    @Override
    protected void performAction(ActionEvent e) {
        var stop = stopFromPresentPercent();
        var scoreView = getScoreView();

        if (stop == null) {
            throw RuntimeError.exit(
                "No zoom stop for " + getValue(NAME) + " at " + scoreView.zoomPercent().get().value() + " percent"
            );
        }

        scoreView.zoomTo(stop.getPercent());
    }

    @Override
    protected boolean enableFromOwnRule() {
        return stopFromPresentPercent() != null;
    }

    private @Nullable ZoomStop stopFromPresentPercent() {
        return nextStop.apply(getScoreView().zoomPercent().get());
    }
}
