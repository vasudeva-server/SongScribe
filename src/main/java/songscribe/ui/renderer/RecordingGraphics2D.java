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
import java.awt.Composite;
import java.awt.Font;
import java.awt.FontMetrics;
import java.awt.Graphics;
import java.awt.Graphics2D;
import java.awt.GraphicsConfiguration;
import java.awt.Image;
import java.awt.Paint;
import java.awt.Polygon;
import java.awt.Rectangle;
import java.awt.RenderingHints;
import java.awt.Shape;
import java.awt.Stroke;
import java.awt.font.FontRenderContext;
import java.awt.font.GlyphVector;
import java.awt.geom.AffineTransform;
import java.awt.geom.Arc2D;
import java.awt.geom.Ellipse2D;
import java.awt.geom.Line2D;
import java.awt.geom.Path2D;
import java.awt.geom.Rectangle2D;
import java.awt.geom.RoundRectangle2D;
import java.awt.image.BufferedImage;
import java.awt.image.BufferedImageOp;
import java.awt.image.ImageObserver;
import java.awt.image.RenderedImage;
import java.awt.image.renderable.RenderableImage;
import java.text.AttributedCharacterIterator;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import org.jspecify.annotations.Nullable;

import songscribe.font.TextMeasurement;
import songscribe.smufl.BravuraFont;
import songscribe.smufl.SMuFLGlyph;

/**
 * A {@link Graphics2D} that records what a renderer draws instead of painting it, producing a
 * {@link DisplayList} whose union is the renderer's exact ink bounds.
 * <p>
 * <b>State is not shadowed.</b> The state lives only in a delegate, and every drawing method reads
 * {@link #getTransform()} back from it at draw time. Caching the transform would misplace ledger lines and the insertion marker, because {@code GraphicUtils.drawRoundedLine}
 * rotates the transform around a single {@code fill} call.
 * <p>
 * <b>No drawing method may delegate.</b> A drawing method wired to the delegate would contribute
 * nothing to the display list and clip the artwork with no error. Every drawing method records
 * through {@link #record} or throws.
 * <p>
 * <b>Record and replay are only equivalent while renderers are transform-independent.</b> A
 * renderer may use the transform to position ink, but must never branch on
 * {@code getTransform()}; otherwise the recorded ink differs from the replayed ink.
 * <p>
 * <b>An operation that is not ink throws.</b> An image, an erasure, an area copy, attributed text and
 * a clip have no form in the display list, and a replay that approximates one paints a wrong picture
 * with no error.
 */
final class RecordingGraphics2D extends Graphics2D {

    /**
     * Keeping the delegate's image 1×1 makes any painting that escapes into it a no-op.
     */
    private static final int SCRATCH_SIZE = 1;

    private final Graphics2D delegate;
    private final List<DisplayList.Drawable> drawables;

    RecordingGraphics2D() {
        this(
            new BufferedImage(SCRATCH_SIZE, SCRATCH_SIZE, BufferedImage.TYPE_INT_ARGB).createGraphics(),
            new ArrayList<>());
    }

    /**
     * Shares the accumulator with its parent, so ink drawn through a {@code create()} child is not
     * discarded.
     */
    private RecordingGraphics2D(Graphics2D delegate, List<DisplayList.Drawable> drawables) {
        this.delegate = delegate;
        this.drawables = drawables;
    }

    DisplayList displayList() {
        return new DisplayList(drawables);
    }

    private static UnsupportedOperationException notRecordable(String operation) {
        return new UnsupportedOperationException(operation + " has no form in a display list");
    }

    private void record(DisplayList.Drawable drawable) {
        drawables.add(drawable);
    }

    private void recordFill(Shape shape) {
        record(new DisplayList.ShapeInk(getTransform().createTransformedShape(shape)));
    }

    private void recordDraw(Shape shape) {
        recordFill(getStroke().createStrokedShape(shape));
    }

    @Override
    public void drawString(String str, float x, float y) {
        var font = getFont();
        var fontSize = font.getSize2D();
        var glyph = SMuFLGlyph.ofString(str);

        if (glyph == null || !font.equals(BravuraFont.font().deriveFont(fontSize))) {
            drawGlyphVector(TextMeasurement.glyphVector(str, font), x, y);
            return;
        }

        var placement = getTransform();
        placement.translate(x, y);
        record(DisplayList.GlyphInk.of(glyph, fontSize, placement));
    }

    @Override
    public void drawString(String str, int x, int y) {
        drawString(str, (float) x, (float) y);
    }

    @Override
    public void drawString(AttributedCharacterIterator iterator, float x, float y) {
        throw notRecordable("drawString(AttributedCharacterIterator)");
    }

    @Override
    public void drawString(AttributedCharacterIterator iterator, int x, int y) {
        throw notRecordable("drawString(AttributedCharacterIterator)");
    }

    @Override
    public void drawGlyphVector(GlyphVector glyphVector, float x, float y) {
        recordFill(glyphVector.getOutline(x, y));
    }

    @Override
    public void fill(Shape shape) {
        recordFill(shape);
    }

    @Override
    public void draw(Shape shape) {
        recordDraw(shape);
    }

    @Override
    public void drawLine(int x1, int y1, int x2, int y2) {
        recordDraw(new Line2D.Double(x1, y1, x2, y2));
    }

    @Override
    public void drawRect(int x, int y, int width, int height) {
        recordDraw(new Rectangle2D.Double(x, y, width, height));
    }

    @Override
    public void fillRect(int x, int y, int width, int height) {
        recordFill(new Rectangle2D.Double(x, y, width, height));
    }

    @Override
    public void clearRect(int x, int y, int width, int height) {
        throw notRecordable("clearRect");
    }

    @Override
    public void drawRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {
        recordDraw(new RoundRectangle2D.Double(x, y, width, height, arcWidth, arcHeight));
    }

    @Override
    public void fillRoundRect(int x, int y, int width, int height, int arcWidth, int arcHeight) {
        recordFill(new RoundRectangle2D.Double(x, y, width, height, arcWidth, arcHeight));
    }

    @Override
    public void drawOval(int x, int y, int width, int height) {
        recordDraw(new Ellipse2D.Double(x, y, width, height));
    }

    @Override
    public void fillOval(int x, int y, int width, int height) {
        recordFill(new Ellipse2D.Double(x, y, width, height));
    }

    @Override
    public void drawArc(int x, int y, int width, int height, int startAngle, int arcAngle) {
        recordDraw(new Arc2D.Double(x, y, width, height, startAngle, arcAngle, Arc2D.OPEN));
    }

    @Override
    public void fillArc(int x, int y, int width, int height, int startAngle, int arcAngle) {
        recordFill(new Arc2D.Double(x, y, width, height, startAngle, arcAngle, Arc2D.PIE));
    }

    @Override
    public void drawPolyline(int[] xPoints, int[] yPoints, int pointCount) {
        var path = new Path2D.Double();

        for (var i = 0; i < pointCount; i++) {
            if (i == 0) {
                path.moveTo(xPoints[0], yPoints[0]);
            } else {
                path.lineTo(xPoints[i], yPoints[i]);
            }
        }

        recordDraw(path);
    }

    @Override
    public void drawPolygon(int[] xPoints, int[] yPoints, int pointCount) {
        recordDraw(new Polygon(xPoints, yPoints, pointCount));
    }

    @Override
    public void fillPolygon(int[] xPoints, int[] yPoints, int pointCount) {
        recordFill(new Polygon(xPoints, yPoints, pointCount));
    }

    @Override
    public boolean drawImage(@Nullable Image image, int x, int y, @Nullable ImageObserver observer) {
        throw notRecordable("drawImage");
    }

    @Override
    public boolean drawImage(
        @Nullable Image image, int x, int y, @Nullable Color background, @Nullable ImageObserver observer
    ) {
        throw notRecordable("drawImage");
    }

    @Override
    public boolean drawImage(
        @Nullable Image image, int x, int y, int width, int height, @Nullable ImageObserver observer
    ) {
        throw notRecordable("drawImage");
    }

    @Override
    public boolean drawImage(
        @Nullable Image image,
        int x,
        int y,
        int width,
        int height,
        @Nullable Color background,
        @Nullable ImageObserver observer
    ) {
        throw notRecordable("drawImage");
    }

    @Override
    public boolean drawImage(
        @Nullable Image image,
        int dx1,
        int dy1,
        int dx2,
        int dy2,
        int sx1,
        int sy1,
        int sx2,
        int sy2,
        @Nullable ImageObserver observer
    ) {
        throw notRecordable("drawImage");
    }

    @Override
    public boolean drawImage(
        @Nullable Image image,
        int dx1,
        int dy1,
        int dx2,
        int dy2,
        int sx1,
        int sy1,
        int sx2,
        int sy2,
        @Nullable Color background,
        @Nullable ImageObserver observer
    ) {
        throw notRecordable("drawImage");
    }

    @Override
    public boolean drawImage(
        @Nullable Image image, @Nullable AffineTransform transform, @Nullable ImageObserver observer
    ) {
        throw notRecordable("drawImage");
    }

    @Override
    public void drawImage(@Nullable BufferedImage image, @Nullable BufferedImageOp op, int x, int y) {
        throw notRecordable("drawImage");
    }

    @Override
    public void drawRenderedImage(@Nullable RenderedImage image, @Nullable AffineTransform transform) {
        throw notRecordable("drawRenderedImage");
    }

    @Override
    public void drawRenderableImage(@Nullable RenderableImage image, @Nullable AffineTransform transform) {
        throw notRecordable("drawRenderableImage");
    }

    /**
     * The child shares this instance's accumulator; a bare delegate would discard every draw.
     */
    @Override
    public Graphics create() {
        return new RecordingGraphics2D((Graphics2D) delegate.create(), drawables);
    }

    @Override
    public void copyArea(int x, int y, int width, int height, int dx, int dy) {
        throw notRecordable("copyArea");
    }

    @Override
    public void translate(int x, int y) {
        delegate.translate(x, y);
    }

    @Override
    public void translate(double tx, double ty) {
        delegate.translate(tx, ty);
    }

    @Override
    public void rotate(double theta) {
        delegate.rotate(theta);
    }

    @Override
    public void rotate(double theta, double x, double y) {
        delegate.rotate(theta, x, y);
    }

    @Override
    public void scale(double sx, double sy) {
        delegate.scale(sx, sy);
    }

    @Override
    public void shear(double shx, double shy) {
        delegate.shear(shx, shy);
    }

    @Override
    public void transform(AffineTransform transform) {
        delegate.transform(transform);
    }

    @Override
    public void setTransform(AffineTransform transform) {
        delegate.setTransform(transform);
    }

    @Override
    public AffineTransform getTransform() {
        return delegate.getTransform();
    }

    @Override
    public Color getColor() {
        return delegate.getColor();
    }

    @Override
    public void setColor(Color color) {
        delegate.setColor(color);
    }

    @Override
    public void setPaintMode() {
        delegate.setPaintMode();
    }

    @Override
    public void setXORMode(Color color) {
        delegate.setXORMode(color);
    }

    @Override
    public Paint getPaint() {
        return delegate.getPaint();
    }

    @Override
    public void setPaint(Paint paint) {
        delegate.setPaint(paint);
    }

    @Override
    public Composite getComposite() {
        return delegate.getComposite();
    }

    @Override
    public void setComposite(Composite composite) {
        delegate.setComposite(composite);
    }

    @Override
    public Color getBackground() {
        return delegate.getBackground();
    }

    @Override
    public void setBackground(Color color) {
        delegate.setBackground(color);
    }

    @Override
    public Stroke getStroke() {
        return delegate.getStroke();
    }

    @Override
    public void setStroke(Stroke stroke) {
        delegate.setStroke(stroke);
    }

    @Override
    public Font getFont() {
        return delegate.getFont();
    }

    @Override
    public void setFont(Font font) {
        delegate.setFont(font);
    }

    @Override
    public FontMetrics getFontMetrics(Font font) {
        return delegate.getFontMetrics(font);
    }

    @Override
    public FontRenderContext getFontRenderContext() {
        return delegate.getFontRenderContext();
    }

    @Override
    public @Nullable Shape getClip() {
        return null;
    }

    @Override
    public void setClip(@Nullable Shape clip) {
        throw notRecordable("setClip");
    }

    @Override
    public void setClip(int x, int y, int width, int height) {
        throw notRecordable("setClip");
    }

    @Override
    public void clipRect(int x, int y, int width, int height) {
        throw notRecordable("clipRect");
    }

    @Override
    public void clip(@Nullable Shape shape) {
        throw notRecordable("clip");
    }

    @Override
    public @Nullable Rectangle getClipBounds() {
        return null;
    }

    @Override
    public Object getRenderingHint(RenderingHints.Key key) {
        return delegate.getRenderingHint(key);
    }

    @Override
    public void setRenderingHint(RenderingHints.Key key, Object value) {
        delegate.setRenderingHint(key, value);
    }

    @Override
    public RenderingHints getRenderingHints() {
        return delegate.getRenderingHints();
    }

    @Override
    public void setRenderingHints(Map<?, ?> hints) {
        delegate.setRenderingHints(hints);
    }

    @Override
    public void addRenderingHints(Map<?, ?> hints) {
        delegate.addRenderingHints(hints);
    }

    @Override
    public boolean hit(Rectangle rect, Shape shape, boolean onStroke) {
        return delegate.hit(rect, shape, onStroke);
    }

    @Override
    public GraphicsConfiguration getDeviceConfiguration() {
        return delegate.getDeviceConfiguration();
    }

    @Override
    public void dispose() {
        delegate.dispose();
    }
}
