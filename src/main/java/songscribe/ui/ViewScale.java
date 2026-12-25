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

package songscribe.ui;

import java.awt.Font;

import songscribe.dom.DocPx;
import songscribe.dom.DocumentScale;
import songscribe.dom.Ss;
import songscribe.dom.ViewPx;
import songscribe.util.GraphicUtils;

/**
 * A zoom level and the typed conversions across the view boundary it defines.
 * <p>
 * Immutable: a zoom change produces a new instance through {@link #withZoomPercent}, so a
 * stored reference is a snapshot — code that must follow a view's zoom fetches the view's
 * current instance at use.
 * <p>
 * EDT-only by contract; no locking.
 */
public final class ViewScale {

    private static final int NATURAL_ZOOM_PERCENT = 100;

    private static final double DISPLAY_FACTOR = displayFactor();

    /**
     * The scale of a consumer that has no view, such as a dialog preview: it renders at natural
     * size whatever zoom any live view shows.
     */
    public static final ViewScale NATURAL = new ViewScale(new ZoomPercent(NATURAL_ZOOM_PERCENT));

    private final ZoomPercent zoomPercent;

    /** A zoom that a view can show, from {@link #MIN} to {@link #MAX}. */
    public record ZoomPercent(int value) {

        private static final int MIN_VALUE = 50;

        private static final int MAX_VALUE = 800;

        public static final ZoomPercent MIN = new ZoomPercent(MIN_VALUE);

        public static final ZoomPercent MAX = new ZoomPercent(MAX_VALUE);

        public ZoomPercent {
            if (value < MIN_VALUE || value > MAX_VALUE) {
                throw new IllegalArgumentException("Zoom percent out of range: " + value);
            }
        }

        public static ZoomPercent nearest(int percent) {
            return new ZoomPercent(Math.clamp(percent, MIN_VALUE, MAX_VALUE));
        }
    }

    private ViewScale(ZoomPercent zoomPercent) {
        this.zoomPercent = zoomPercent;
    }

    public ZoomPercent getZoomPercent() {
        return zoomPercent;
    }

    /**
     * Returns the scale that converts at {@code zoomPercent}, leaving this one
     * unchanged.
     *
     * @return a scale at {@code zoomPercent}; never this instance
     */
    public ViewScale withZoomPercent(ZoomPercent zoomPercent) {
        return new ViewScale(zoomPercent);
    }

    /**
     * @return view pixels per document pixel. At 100% zoom a document is life-size on the main
     *     display; with no display, a view pixel is a document pixel.
     */
    private double factor() {
        return zoomPercent.value() / (double) NATURAL_ZOOM_PERCENT * DISPLAY_FACTOR;
    }

    /** The factor of a paint transform under which a renderer draws in staff spaces. */
    public double viewPxPerSs() {
        return DocumentScale.PIXELS_PER_STAFF_SPACE * factor();
    }

    private static double displayFactor() {
        var physicalDpi = GraphicUtils.physicalDpi();
        return physicalDpi.isPresent() ? physicalDpi.getAsInt() / DocumentScale.PIXELS_PER_INCH : 1;
    }

    /** Converts a staff-space distance to view pixels at the current zoom. */
    public ViewPx toViewPx(Ss ss) {
        return new ViewPx(ss.value() * viewPxPerSs());
    }

    /** Converts a view-pixel distance back to staff spaces at the current zoom. */
    public Ss toSs(ViewPx viewPx) {
        return new Ss(viewPx.value() / viewPxPerSs());
    }

    /** Converts a document-pixel distance to view pixels at the current zoom. */
    public ViewPx toViewPx(DocPx docPx) {
        return new ViewPx(docPx.value() * factor());
    }

    /** Converts a view-pixel distance back to document pixels at the current zoom. */
    public DocPx toDocPx(ViewPx viewPx) {
        return new DocPx(viewPx.value() / factor());
    }

    public Font toViewFont(Font documentFont) {
        return documentFont.deriveFont((float) (documentFont.getSize2D() * factor()));
    }
}
