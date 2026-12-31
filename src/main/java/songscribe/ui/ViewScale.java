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
import songscribe.ui.platform.MainDisplay;

/**
 * The scale at which a document is drawn on the screen at one zoom, with the typed conversions
 * to and from view pixels.
 * <p>
 * At 100 percent zoom the document is life-size on the main display, so every conversion holds the
 * dpi of that display as well as the zoom. With no display, a view pixel at 100 percent is a
 * document pixel.
 * <p>
 * Immutable: a stored reference keeps its zoom, so code that must follow a view's zoom fetches
 * the view's current instance at use.
 */
public final class ViewScale implements OutputScale {

    private static final double DISPLAY_FACTOR = displayFactor();

    /**
     * The scale of what is drawn on the screen outside a view, such as a dialog preview: natural
     * size, whatever zoom any view shows.
     */
    public static final ViewScale NATURAL = at(ZoomPercent.NATURAL);

    private final ZoomPercent zoomPercent;

    /**
     * A zoom that a view can show: any whole percent of natural size from {@link #MIN} to
     * {@link #MAX}, not only a discrete zoom stop.
     */
    public record ZoomPercent(int value) implements Comparable<ZoomPercent> {

        private static final int MIN_VALUE = 50;

        private static final int NATURAL_VALUE = 100;

        private static final int MAX_VALUE = 800;

        public static final double WHEEL_ZOOM_FACTOR_PER_NOTCH = 0.05;

        public static final ZoomPercent MIN = new ZoomPercent(MIN_VALUE);

        public static final ZoomPercent NATURAL = new ZoomPercent(NATURAL_VALUE);

        public static final ZoomPercent MAX = new ZoomPercent(MAX_VALUE);

        public ZoomPercent {
            if (value < MIN_VALUE || value > MAX_VALUE) {
                throw new IllegalArgumentException("Zoom percent out of range: " + value);
            }
        }

        /** A {@code percent} past a limit gives the limit: {@link #MIN} or {@link #MAX}. */
        public static ZoomPercent nearestTo(double percent) {
            return new ZoomPercent(Math.clamp(Math.round(percent), MIN_VALUE, MAX_VALUE));
        }

        /**
         * @param preciseWheelRotation the turn of the mouse wheel in notches, which can be a
         *     fraction of one. A negative rotation zooms in, and a positive one zooms out.
         * @invariant The result is the whole percent nearest to this percent × (1 − the rotation ×
         *     {@value #WHEEL_ZOOM_FACTOR_PER_NOTCH}), so the notches of one turn do not compound.
         *     Where that product is exactly halfway between two whole percents, the result is
         *     either of them. A product past {@link #MIN} or {@link #MAX} gives that limit. The
         *     exception is a rotation other than zero that would leave the percent unchanged.
         * @invariant Where a rotation other than zero would leave the percent unchanged in that
         *     way, the result is one percent further in the direction of the rotation, except at
         *     the limit in that direction, where the percent does not change.
         */
        public ZoomPercent scaledByWheel(double preciseWheelRotation) {
            var scaled = nearestTo(value * (1 - preciseWheelRotation * WHEEL_ZOOM_FACTOR_PER_NOTCH));

            if (scaled.equals(this)) {
                return nearestTo(value - Math.signum(preciseWheelRotation));
            }

            return scaled;
        }

        public double ratioTo(ZoomPercent other) {
            return value / (double) other.value;
        }

        @Override
        public int compareTo(ZoomPercent other) {
            return Integer.compare(value, other.value);
        }
    }

    private ViewScale(ZoomPercent zoomPercent) {
        this.zoomPercent = zoomPercent;
    }

    public static ViewScale at(ZoomPercent zoomPercent) {
        return new ViewScale(zoomPercent);
    }

    public ZoomPercent getZoomPercent() {
        return zoomPercent;
    }

    private double viewPxPerDocPx() {
        return zoomPercent.ratioTo(ZoomPercent.NATURAL) * DISPLAY_FACTOR;
    }

    @Override
    public double pxPerSs() {
        return DocumentScale.PIXELS_PER_STAFF_SPACE * viewPxPerDocPx();
    }

    private static double displayFactor() {
        var physicalDpi = MainDisplay.physicalDpi();
        return physicalDpi.isPresent() ? physicalDpi.getAsInt() / DocumentScale.PIXELS_PER_INCH : 1;
    }

    public ViewPx toViewPx(Ss ss) {
        return new ViewPx(ss.value() * pxPerSs());
    }

    public Ss toSs(ViewPx viewPx) {
        return new Ss(viewPx.value() / pxPerSs());
    }

    public ViewPx toViewPx(DocPx docPx) {
        return new ViewPx(docPx.value() * viewPxPerDocPx());
    }

    public DocPx toDocPx(ViewPx viewPx) {
        return new DocPx(viewPx.value() / viewPxPerDocPx());
    }

    @Override
    public Font toOutputFont(Font documentFont) {
        return documentFont.deriveFont((float) (documentFont.getSize2D() * viewPxPerDocPx()));
    }

    /**
     * @return a whole view pixel, the nearest one, because a Swing text field places its text on
     *     whole pixels and text drawn where a field shows it must not move when the field closes
     */
    @Override
    public double textPosition(Ss ss) {
        return toViewPx(ss).positionPx();
    }
}
