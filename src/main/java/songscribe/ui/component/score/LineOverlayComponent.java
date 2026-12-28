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
import java.awt.Rectangle;
import javax.swing.JComponent;
import javax.swing.SwingUtilities;

import org.jspecify.annotations.Nullable;

import songscribe.error.RuntimeError;
import songscribe.smufl.BBox;
import songscribe.ui.component.ScoreView;
import songscribe.util.GraphicUtils;

/**
 * Base class for the overlays that belong to a line but cannot be drawn by it, because their ink
 * spans a staff-position range wider than a {@link LineComponent}'s bounds.
 * <p>
 * Each overlay is a child of its {@link ScoreView} from its construction on.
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

    private final ScoreView scoreView;

    /**
     * Null when it has none.
     */
    @Nullable
    private LineComponent targetLine;

    /** Null while the overlay is hidden. */
    @Nullable
    private Shown shown;

    private record LinePosition(LineComponent line, Point originViewPx, double viewPxPerSs) {}

    private record Shown(LinePosition linePosition, PlacedInk ink, Point originInComponentViewPx) {}

    private record Placement(Shown shown, Rectangle boundsViewPx) {}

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

    protected LineOverlayComponent(ScoreView scoreView) {
        this.scoreView = scoreView;
        setOpaque(false);

        // Swing defaults a fresh component to visible, but an overlay has no placement until
        // showOn or followTargetLine gives it one.
        setVisible(false);
        scoreView.addOverlay(this);
    }

    /**
     * Keep this true. Showing an overlay calls {@code revalidate()}, also from inside the
     * validation of the score view, and this queues that request for the overlay alone, not for a
     * new layout around the score view.
     */
    @Override
    public boolean isValidateRoot() {
        return true;
    }

    public final ScoreView getScoreView() {
        return scoreView;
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
        // Before any change of state, so that an exception from placedInk leaves the overlay as it was.
        var placement = placementAt(positionOf(line));

        targetLine = line;
        changeTo(placement);
    }

    /** Null when there is nothing to show on {@code line}, which hides the overlay. */
    protected abstract @Nullable PlacedInk placedInk(LineComponent line);

    /** Called after the overlay changes from hidden to shown, or from shown to hidden. */
    @SuppressWarnings("NoopMethodInAbstractClass")
    protected void visibilityDidChange() {
    }

    /**
     * Call when the target line can have moved or changed scale; it is cheap enough for every
     * validation pass. It does not see any other change of the ink: call {@link #showOn} for that.
     */
    public final void followTargetLine() {
        var linePosition = positionOf(targetLine);

        if (shown != null && shown.linePosition().equals(linePosition)) {
            return;
        }

        changeTo(placementAt(linePosition));
    }

    /** Null when {@code line} is null or is not in the score view. */
    private @Nullable LinePosition positionOf(@Nullable LineComponent line) {
        // A line component from a previous layout rebuild is stale — it is no longer in the
        // score view's hierarchy, so its origin there is meaningless.
        if (line == null || !SwingUtilities.isDescendingFrom(line, scoreView)) {
            return null;
        }

        return new LinePosition(
            line, SwingUtilities.convertPoint(line, 0, 0, scoreView), line.getViewScale().viewPxPerSs());
    }

    /** Null when there is nothing to show. */
    private @Nullable Placement placementAt(@Nullable LinePosition linePosition) {
        if (linePosition == null) {
            return null;
        }

        var placedInk = placedInk(linePosition.line());

        if (placedInk == null) {
            return null;
        }

        var lineOriginViewPx = linePosition.originViewPx();
        var viewPxPerSs = linePosition.viewPxPerSs();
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

        return new Placement(
            new Shown(linePosition, placedInk, originInComponentViewPx),
            new Rectangle(leftViewPx, topViewPx, rightViewPx - leftViewPx, bottomViewPx - topViewPx));
    }

    private void changeTo(@Nullable Placement placement) {
        if (placement == null) {
            becomeHidden();
        } else {
            becomeShown(placement.shown(), placement.boundsViewPx());
        }
    }

    private void becomeShown(Shown newShown, Rectangle boundsViewPx) {
        var wasHidden = shown == null;
        shown = newShown;
        setBounds(boundsViewPx);
        setVisible(true);

        if (wasHidden) {
            visibilityDidChange();
        }
    }

    private void becomeHidden() {
        if (shown == null) {
            return;
        }

        shown = null;
        setVisible(false);
        visibilityDidChange();
    }

    @Override
    protected final void paintComponent(Graphics g) {
        var placement = shown;

        if (placement == null) {
            throw RuntimeError.exit("a hidden overlay is painted: " + this);
        }

        var g2 = (Graphics2D) g.create();

        try {
            // InsertionMarkerOverlay draws directly on these graphics and sets no hints of its own.
            GraphicUtils.setRenderingHints(g2);

            // The ink is in the line's coordinate space; this component's graphics origin is its
            // own top-left, so shift back to where the line's origin falls.
            var originViewPx = placement.originInComponentViewPx();
            g2.translate(originViewPx.x, originViewPx.y);

            var scale = placement.linePosition().viewPxPerSs();
            g2.scale(scale, scale);

            placement.ink().paint(g2);
        } finally {
            g2.dispose();
        }
    }
}
