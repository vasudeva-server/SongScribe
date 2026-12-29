/*
    SongScribe song notation program
    Copyright (C) Sri Chinmoy Centres International

    This file is part of SongScribe.

    SongScribe is free software; you can redistribute it and/or modify
    it under the terms of the GNU General Public License as published by
    the Free Software Foundation; either version 3 of the License, or
    (at your option) any later version.

    SongScribe is distributed in the hope that it will be useful,
    but WITHOUT ANY WARRANTY; without even the implied warranty of
    MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
    GNU General Public License for more details.

    You should have received a copy of the GNU General Public License
    along with this program.  If not, see <http://www.gnu.org/licenses/>.
*/

package songscribe.ui.platform.mac;

import com.formdev.flatlaf.util.SystemInfo;
import org.jspecify.annotations.Nullable;

/**
 * Where macOS puts the window controls — the close, minimize and zoom buttons in the top-left
 * corner of every standard window — and the title beside them. Both change between macOS
 * releases, so the answers come from the running system.
 * <p>
 * <b>FlatLaf cannot supply the edge of the controls.</b>
 * {@code FlatClientProperties.FULL_WINDOW_CONTENT_BUTTONS_BOUNDS} reports the strip the
 * controls sit in, padded by a trailing inset, with {@code x} as 0 so the inset cannot be
 * subtracted back out. Do not replace this class with that property.
 */
public final class MacWindowControls {

    private static final int MACOS_TAHOE_VERSION = 26;

    private static final long NS_WINDOW_ZOOM_BUTTON = 2;

    private static final long NS_WINDOW_STYLE_MASK_TITLED = 1;

    /**
     * macOS draws a utility window's controls smaller than a document window's, so such a
     * window must not be measured.
     */
    private static final long NS_WINDOW_STYLE_MASK_UTILITY = 1L << 4;

    /** The measured edge, or {@code null} until a measurement succeeds. */
    private static @Nullable Double measuredZoomControlRightEdge = null;

    private MacWindowControls() {
    }

    /**
     * From macOS Tahoe on, macOS aligns the title of a window after the window controls instead of
     * in the center, and makes the title bar taller.
     *
     * @return {@code false} on a system other than macOS
     */
    public static boolean alignsTitleAfterControls() {
        return SystemInfo.isMacOS &&
            SystemInfo.osVersion >= SystemInfo.toVersion(MACOS_TAHOE_VERSION, 0, 0, 0);
    }

    /**
     * The app must own a visible titled window other than a utility window.
     *
     * <p>A system metric, not a property of any one window, so it never changes while the app
     * runs. It does not say whether a given window shows the controls: full screen hides them.
     *
     * <p>Call on the event dispatch thread.
     *
     * @return the right edge in points
     */
    public static double zoomControlRightEdge() {
        var edge = measuredZoomControlRightEdge;

        if (edge == null) {
            edge = measureZoomControlRightEdge();
            measuredZoomControlRightEdge = edge;
        }

        return edge;
    }

    private static double measureZoomControlRightEdge() {
        return ObjC.onMainThread(() -> {
            var application = ObjC.msgSend(
                ObjC.objcClass("NSApplication"),
                ObjC.selector("sharedApplication")
            );

            // Not -mainWindow, which answers nil until the app comes to the front.
            var windows = ObjC.msgSend(application, ObjC.selector("windows"));
            var count = ObjC.msgSendLong(windows, ObjC.selector("count"));

            var objectAtIndex = ObjC.selector("objectAtIndex:");
            var styleMask = ObjC.selector("styleMask");
            var standardWindowButton = ObjC.selector("standardWindowButton:");
            var frame = ObjC.selector("frame");

            for (long i = 0; i < count; i++) {
                var window = ObjC.msgSend(windows, objectAtIndex, i);
                var mask = ObjC.msgSendLong(window, styleMask);

                if ((mask & NS_WINDOW_STYLE_MASK_TITLED) == 0 ||
                    (mask & NS_WINDOW_STYLE_MASK_UTILITY) != 0) {
                    continue;
                }

                var control = ObjC.msgSend(window, standardWindowButton, NS_WINDOW_ZOOM_BUTTON);

                var controlFrame = ObjC.msgSendRect(control, frame);

                if (controlFrame != null) {
                    // -frame is in the superview's space, whose origin is the
                    // window's corner, so the x it reports needs no conversion.
                    return controlFrame.maxX();
                }
            }

            throw new IllegalStateException("The app owns no window whose controls can be measured");
        });
    }
}
