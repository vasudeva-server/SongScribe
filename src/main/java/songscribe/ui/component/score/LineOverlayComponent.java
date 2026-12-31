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
import java.awt.geom.Rectangle2D;
import javax.swing.JComponent;

import org.jspecify.annotations.Nullable;

import songscribe.error.RuntimeError;
import songscribe.smufl.BBox;
import songscribe.ui.component.ScoreView;
import songscribe.util.RenderingQuality;

/**
 * Base class for the overlays that belong to a line but cannot be drawn by it, because their ink
 * spans a staff-position range wider than a {@link LineComponent}'s bounds.
 * <p>
 * Each overlay is a child of its {@link ScoreView} from its construction on, and shows only on the page
 * of its line.
 *
 * <h2>No mouse listeners</h2>
 * Add no mouse or mouse-motion listener to an overlay: a listener-free component is never an AWT
 * mouse-event target, so clicks over an overlay fall through to the {@link LineComponent} beneath,
 * as note placement and selection require.
 */
public abstract class LineOverlayComponent extends JComponent {

    private final ScoreView scoreView;

    /**
     * Null when it has none.
     */
    @Nullable
    private LineComponent targetLine;

    /** Null while the overlay is hidden. */
    @Nullable
    private Shown shown;

    private record Shown(LinePosition linePosition, PlacedInk ink, PaddedBounds paddedBounds) {}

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
        var placement = placementAt(LinePosition.of(line, scoreView));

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
        var linePosition = LinePosition.of(targetLine, scoreView);

        if (shown != null && shown.linePosition().equals(linePosition)) {
            return;
        }

        changeTo(placementAt(linePosition));
    }

    /** Null when there is nothing to show. */
    private @Nullable Shown placementAt(@Nullable LinePosition linePosition) {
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
        var inkViewPx = new Rectangle2D.Double(
            lineOriginViewPx.x + inkSs.leftSs() * viewPxPerSs,
            lineOriginViewPx.y + inkSs.topSs() * viewPxPerSs,
            inkSs.widthSs() * viewPxPerSs,
            inkSs.heightSs() * viewPxPerSs);

        // An overlay is a child of the score view, not of a page, so nothing else keeps its ink out of
        // the gap and off the next page.
        var paddedBounds = PaddedBounds.of(lineOriginViewPx, inkViewPx);
        var pageStack = scoreView.getMainPanel().shownPageStack();
        var cutBoundsViewPx =
            pageStack.cutToPage(paddedBounds.boundsViewPx(), pageStack.pageNearestTo(lineOriginViewPx.y));

        return cutBoundsViewPx.isEmpty()
            ? null
            : new Shown(linePosition, placedInk, paddedBounds.cutTo(cutBoundsViewPx));
    }

    private void changeTo(@Nullable Shown placement) {
        if (placement == null) {
            becomeHidden();
        } else {
            becomeShown(placement);
        }
    }

    private void becomeShown(Shown newShown) {
        var wasHidden = shown == null;
        shown = newShown;
        setBounds(newShown.paddedBounds().boundsViewPx());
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
            RenderingQuality.apply(g2);

            // The ink is in the line's coordinate space; this component's graphics origin is its
            // own top-left, so shift back to where the line's origin falls.
            var originViewPx = placement.paddedBounds().originInBoundsViewPx();
            g2.translate(originViewPx.x, originViewPx.y);

            var scale = placement.linePosition().viewPxPerSs();
            g2.scale(scale, scale);

            placement.ink().paint(g2);
        } finally {
            g2.dispose();
        }
    }
}
