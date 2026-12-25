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

package songscribe.ui.renderer;

import java.awt.Color;
import java.awt.Graphics2D;
import java.awt.Shape;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.function.Consumer;

import org.jspecify.annotations.Nullable;

import songscribe.font.TextMeasurement;
import songscribe.smufl.BBox;
import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;
import songscribe.smufl.SMuFLMetadata;
import songscribe.util.GraphicUtils;
import songscribe.util.GraphicsState;

/**
 * The ink that a painter drew, kept to be painted later. It is immutable and can be replayed any
 * number of times.
 * <p>
 * Everything is in staff spaces, relative to the origin that the painter drew from. Position is not
 * part of the ink: to place it elsewhere, translate the graphics before {@link #replay} and move
 * {@link #inkBoundsSs} by the same amount.
 */
public final class DisplayList {

    private final List<Drawable> drawables;
    private final @Nullable BBox inkBoundsSs;

    DisplayList(List<Drawable> drawables) {
        this.drawables = List.copyOf(drawables);
        inkBoundsSs = this.drawables.stream()
            .map(Drawable::boundsSs)
            .reduce(BBox::union)
            .orElse(null);
    }

    /** One piece of ink, which carries no paint. */
    sealed interface Drawable permits GlyphInk, ShapeInk {

        BBox boundsSs();

        /** Paints in the current color of {@code g2}. */
        void paint(Graphics2D g2);
    }

    /** One SMuFL glyph of the music font. */
    static final class GlyphInk implements Drawable {

        /**
         * The key is total — a glyph vector depends on the glyph and the size and nothing else — so
         * nothing is ever invalidated. Do not cache composed display lists keyed by element
         * configuration: a forgotten field in that key paints a stale glyph.
         */
        private static final Map<GlyphKey, GlyphVector> GLYPH_VECTOR_CACHE = new ConcurrentHashMap<>();

        private final GlyphVector glyphVector;
        private final BBox glyphBoundsSs;
        private final AffineTransform placement;

        private GlyphInk(GlyphVector glyphVector, BBox glyphBoundsSs, AffineTransform placement) {
            this.glyphVector = glyphVector;
            this.glyphBoundsSs = glyphBoundsSs;
            this.placement = placement;
        }

        /** What a glyph vector depends on. */
        private record GlyphKey(SMuFLGlyph glyph, float fontSize) {
        }

        static GlyphInk of(SMuFLGlyph glyph, float fontSize, AffineTransform placement) {
            // Measured from the SMuFL metadata and not from the outline: the layout treats the
            // metadata as authoritative, so the visual bounds would disagree with the layout that the
            // overlay sits in.
            var glyphBoundsSs = SMuFLMetadata.bboxSs(glyph).scale(fontSize / BravuraFont.SIZE_SS);

            return new GlyphInk(
                glyphVector(new GlyphKey(glyph, fontSize)), glyphBoundsSs, new AffineTransform(placement));
        }

        /**
         * Shapes through {@link TextMeasurement}, because the recorded vector is replayed and so
         * carries its context's positioning decisions. Fractional metrics are load-bearing: with them
         * off, glyph positions round to whole font units, and the replay zoom magnifies that into
         * stair-stepping.
         */
        private static GlyphVector glyphVector(GlyphKey glyphKey) {
            return GLYPH_VECTOR_CACHE.computeIfAbsent(
                glyphKey,
                key -> TextMeasurement.glyphVector(
                    key.glyph().asString(), BravuraFont.font().deriveFont(key.fontSize())));
        }

        @Override
        public BBox boundsSs() {
            return BBox.of(placement.createTransformedShape(glyphBoundsSs.toRectangle()).getBounds2D());
        }

        @Override
        public void paint(Graphics2D g2) {
            try (var _ = GraphicsState.save(g2)) {
                g2.transform(placement);
                g2.drawGlyphVector(glyphVector, 0, 0);
            }
        }
    }

    /** Ink that is a filled shape. A stroke is held as its outline. */
    record ShapeInk(Shape shapeSs) implements Drawable {

        @Override
        public BBox boundsSs() {
            return BBox.of(shapeSs.getBounds2D());
        }

        @Override
        public void paint(Graphics2D g2) {
            g2.fill(shapeSs);
        }
    }

    /**
     * The graphics that {@code painter} receives is valid only during the call. A replay is under
     * another transform, so {@code painter} must not choose what to draw by reading the transform.
     *
     * @throws UnsupportedOperationException if {@code painter} sets a clip, or uses an operation that
     * is not ink: an image, {@code clearRect}, {@code copyArea} or attributed text
     * @invariant A replay paints every shape, stroke, string and glyph vector that {@code painter}
     * drew, on that graphics or on a copy made with {@code create()}, each with the transform and
     * stroke that were current when it was drawn.
     * @invariant The ink bounds cover everything that a replay paints, stroke widths included. A
     * string that is one {@link SMuFLGlyph}, drawn in {@link BravuraFont#font()}, counts as its SMuFL
     * metadata box, the box that layout uses, and not as its outline. The box is the published one at
     * {@link BravuraFont#SIZE_SS}, and is in proportion to the font size at any other size.
     */
    public static DisplayList record(Consumer<? super Graphics2D> painter) {
        var recorder = new RecordingGraphics2D();

        try {
            // A glyph vector is bound to the FontRenderContext that it was made with, so the recorder
            // needs the hints that replay() paints with.
            GraphicUtils.setRenderingHints(recorder);
            painter.accept(recorder);

            return recorder.displayList();
        } finally {
            recorder.dispose();
        }
    }

    /** Null if the painter drew nothing. */
    public @Nullable BBox inkBoundsSs() {
        return inkBoundsSs;
    }

    /**
     * All the ink is painted in {@code color}, whatever colors, paints or composites the painter set.
     */
    public void replay(Graphics2D g2, Color color) {
        // A copy, because GraphicsState does not restore rendering hints.
        var replayGraphics = (Graphics2D) g2.create();

        try {
            GraphicUtils.setRenderingHints(replayGraphics);
            replayGraphics.setColor(color);

            for (var drawable : drawables) {
                drawable.paint(replayGraphics);
            }
        } finally {
            replayGraphics.dispose();
        }
    }
}
