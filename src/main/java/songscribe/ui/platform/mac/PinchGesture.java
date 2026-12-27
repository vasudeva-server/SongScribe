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

import java.awt.MouseInfo;
import java.awt.Point;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import com.apple.eawt.event.GestureUtilities;
import com.apple.eawt.event.MagnificationEvent;
import com.apple.eawt.event.MagnificationListener;
import org.jspecify.annotations.Nullable;

/**
 * The trackpad pinch of macOS over a component.
 * <p>
 * {@code com.apple.eawt.event} exists only in the macOS JDK, so no other file may import it.
 */
public final class PinchGesture {

    /** Receives each step of a pinch over the component. */
    @FunctionalInterface
    public interface Listener {

        /** A null {@code componentPoint} means that the pointer is unavailable or outside the component. */
        void magnified(double magnification, @Nullable Point componentPoint);
    }

    private PinchGesture() {
    }

    public static void installOn(JComponent component, Listener listener) {
        MagnificationListener magnificationListener = event -> onMagnify(component, listener, event);
        GestureUtilities.addGestureListenerTo(component, magnificationListener);
    }

    private static void onMagnify(JComponent component, Listener listener, MagnificationEvent event) {
        listener.magnified(event.getMagnification(), cursorAnchor(component));
        event.consume();
    }

    /** {@code null} when the pointer is unavailable or outside the component. */
    @Nullable
    private static Point cursorAnchor(JComponent component) {
        // A MagnificationEvent carries no location (it is an InputEvent, not a
        // MouseEvent), so — unlike the wheel path, which reads the event's own point —
        // the cursor position must be queried globally and converted to view-local space.
        var pointerInfo = MouseInfo.getPointerInfo();

        if (pointerInfo == null) {
            return null;
        }

        var anchor = pointerInfo.getLocation();
        SwingUtilities.convertPointFromScreen(anchor, component);

        if (!component.contains(anchor)) {
            return null;
        }

        return anchor;
    }
}
