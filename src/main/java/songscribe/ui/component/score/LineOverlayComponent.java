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

package songscribe.ui.component.score;

import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.Point;
import java.util.Objects;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.smufl.BBox;
import songscribe.ui.component.ScoreView;
import songscribe.util.GraphicUtils;

/**
 * Base class for the overlays that belong to a line but cannot be drawn by it, because their ink
 * spans a staff-position range wider than a {@link LineComponent}'s bounds.
 * <p>
 * Each overlay is a child of its {@link ScoreView} from its construction on, sized to cover the ink
 * it draws. Construct one only when the view has its border layout and its main panel.
 *
 * <h2>No mouse listeners</h2>
 * Add no mouse or mouse-motion listener to an overlay: a listener-free component is never an AWT
 * mouse-event target, so clicks over an overlay fall through to the {@link LineComponent} beneath,
 * as note placement and selection require.
 */
public abstract class LineOverlayComponent extends JComponent {

    /**
     * Covers {@code STROKE_NORMALIZE} grid snapping and glyph hinting, which can nudge ink by up
     * to half a device pixel. Stroke width is <b>geometry, not antialiasing</b>: it is folded
     * into {@link PlacedInk#boundsSs}, and this pad must never be relied on to absorb it.
     */
    private static final int INK_PAD_VIEW_PX = 1;

    private final ScoreView host;

    /**
     * Null when it has none.
     */
    @Nullable
    private LineComponent targetLine;

    /** Null while the overlay is hidden. */
    @Nullable
    private Shown shown;

    private record Shown(
        Point lineOriginViewPx, double viewPxPerSs, PlacedInk ink, Point originInComponentViewPx) {}

    /** What an overlay shows on its target line: the size of the ink, and its drawing. */
    protected interface PlacedInk {

        /**
         * In staff spaces, from the origin of the target line. Must cover every pixel that
         * {@link #paint} touches, stroke width included.
         */
        BBox boundsSs();

        /**
         * {@code g2} is in the staff-space coordinates of the target line, with the zoom applied. Do
         * not apply the zoom factor again.
         */
        void paint(Graphics2D g2);
    }

    protected LineOverlayComponent(ScoreView host) {
        this.host = host;
        setOpaque(false);

        // Swing defaults a fresh component to visible, but an overlay has no placement until
        // updateBounds gives it one.
        setVisible(false);
        host.addOverlay(this);
    }

    /**
     * Keep this true. Showing an overlay calls {@code revalidate()}, also from inside the host's
     * validation, and this queues that request for the overlay alone, not for a new layout around
     * the host.
     * <p>
     * It does not stop {@code invalidate()} from reaching the host: AWT gates that behind the
     * {@code java.awt.smartInvalidate} system property, which this project does not set.
     */
    @Override
    public boolean isValidateRoot() {
        return true;
    }

    public final ScoreView getHost() {
        return host;
    }

    /** Null when it has none. */
    public final @Nullable LineComponent getTargetLine() {
        return targetLine;
    }

    /**
     * Call it also when only the ink changed and the line is the same.
     *
     * @param line the line to show on, or null to hide the overlay
     */
    protected final void showOn(@Nullable LineComponent line) {
        targetLine = line;
        forgetCachedGeometry();
        updateBounds();
    }

    /** Null when there is nothing to show on {@code line}, which hides the overlay. */
    protected abstract @Nullable PlacedInk placedInk(LineComponent line);

    /**
     * Call when the target line can have moved or changed scale; it is cheap enough for every
     * validation pass. It does not see any other change of the ink: call {@link #showOn} for that.
     */
    public final void updateBounds() {
        var line = targetLine;

        // A line component from a previous layout rebuild is stale — it is no longer in the
        // host's hierarchy, so its origin there is meaningless.
        if (line == null || !SwingUtilities.isDescendingFrom(line, host)) {
            hideOverlay();
            return;
        }

        var lineOriginViewPx = SwingUtilities.convertPoint(line, 0, 0, host);
        var viewPxPerSs = line.getViewScale().viewPxPerSs();

        if (shown != null
            && lineOriginViewPx.equals(shown.lineOriginViewPx())
            && viewPxPerSs == shown.viewPxPerSs()) {
            return;
        }

        var placedInk = placedInk(line);

        if (placedInk == null) {
            hideOverlay();
            return;
        }

        var inkSs = placedInk.boundsSs();

        // Round outwards to whole device pixels before padding, so the pad is a true extra
        // pixel rather than part of the rounding.
        var leftViewPx = (int) Math.floor(lineOriginViewPx.x + inkSs.leftSs() * viewPxPerSs) - INK_PAD_VIEW_PX;
        var topViewPx = (int) Math.floor(lineOriginViewPx.y + inkSs.topSs() * viewPxPerSs) - INK_PAD_VIEW_PX;
        var rightViewPx = (int) Math.ceil(lineOriginViewPx.x + inkSs.rightSs() * viewPxPerSs) + INK_PAD_VIEW_PX;
        var bottomViewPx = (int) Math.ceil(lineOriginViewPx.y + inkSs.bottomSs() * viewPxPerSs) + INK_PAD_VIEW_PX;

        // Derived from the final bounds rather than from the ink origin, so the paint translate
        // carries no rounding error relative to the bounds actually set.
        var originInComponentViewPx = new Point(lineOriginViewPx.x - leftViewPx, lineOriginViewPx.y - topViewPx);
        shown = new Shown(lineOriginViewPx, viewPxPerSs, placedInk, originInComponentViewPx);

        setBounds(leftViewPx, topViewPx, rightViewPx - leftViewPx, bottomViewPx - topViewPx);
        setVisible(true);
    }

    @Override
    protected final void paintComponent(Graphics g) {
        var placement = Objects.requireNonNull(shown);
        var g2 = (Graphics2D) g.create();

        try {
            // InsertionMarkerOverlay draws directly on these graphics and sets no hints of its own.
            GraphicUtils.setRenderingHints(g2);

            // The ink is in the line's coordinate space; this component's graphics origin is its
            // own top-left, so shift back to where the line's origin falls.
            var originViewPx = placement.originInComponentViewPx();
            g2.translate(originViewPx.x, originViewPx.y);

            var scale = placement.viewPxPerSs();
            g2.scale(scale, scale);

            placement.ink().paint(g2);
        } finally {
            g2.dispose();
        }
    }

    private void hideOverlay() {
        forgetCachedGeometry();
        setVisible(false);
    }

    private void forgetCachedGeometry() {
        shown = null;
    }
}
